package com.pitchcraft.coach;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/* Live verification for the curated study-match list (Lane A, 3 Dec 2026).
   The list is re-verified on open: each entry is checked against YouTube's oEmbed
   endpoint (https://www.youtube.com/oembed?url=<watch-url>&format=json) — no API
   key, nothing downloaded or hosted, official YouTube embed only. The video id is
   the identity; titles get edited, so a title is only required to be non-empty and
   title drift alone never fails a check. Results are cached under CACHE_KEY so they
   survive restarts and the list stays usable offline (cached copy, never presented
   as fresh). Pure logic lives in evaluate()/parse()/serialize() so it is covered by
   a plain JUnit test with no Robolectric; only fetch() touches the network, on a
   background thread, mirroring ThumbnailLoader (HttpURLConnection, 8s timeouts,
   follow redirects, fail soft, never throws to the caller). */

final class StudyMatchVerification {
    /** KeyValueStore key for the verification cache (see CACHE_KEY javadoc). */
    static final String CACHE_KEY = "study.matches.verification.v1";

    private static final int TIMEOUT_MS = 8000;
    private static final String OEMBED_BASE = "https://www.youtube.com/oembed?url=";

    enum Status { VERIFIED, MISMATCH, BLOCKED, DEAD, UNKNOWN }

    static final class Result {
        final Status status;
        final String author;
        final String title;
        final long checkedAtMs;

        Result(Status status, String author, String title, long checkedAtMs) {
            this.status = status;
            this.author = author == null ? "" : author;
            this.title = title == null ? "" : title;
            this.checkedAtMs = checkedAtMs;
        }
    }

    private StudyMatchVerification() {
    }

    /** oEmbed URL for a video id, or null when the id is not valid. */
    static String oembedUrlFor(String youtubeId) {
        String watchUrl = YouTubeUrl.watchUrl(youtubeId);
        if (watchUrl == null) return null;
        try {
            return OEMBED_BASE + URLEncoder.encode(watchUrl, "UTF-8") + "&format=json";
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Pure check of one oEmbed answer.
     * VERIFIED: HTTP 200 + non-empty title + author_name equals the stored channel
     *   (case-insensitive) when a channel is stored; no stored channel needs only a title.
     * MISMATCH: HTTP 200 but author_name differs from the stored channel — flagged, NOT hidden.
     * BLOCKED: HTTP 401 or any other 4xx — flagged "can't be checked/played here", kept
     *   visible, may still open in YouTube.
     * DEAD: HTTP 404 — confirmed dead.
     * UNKNOWN: network error/timeout (null body with no HTTP status), any 5xx or other
     *   status, a 200 with an empty title, or a 200 with a stored channel but no author
     *   to compare against — offline, fail soft, never presented as a verdict.
     */
    static Result evaluate(String oembedJsonOrNull, int httpStatus, String expectedChannel) {
        long now = System.currentTimeMillis();
        if (httpStatus == HttpURLConnection.HTTP_NOT_FOUND) {
            return new Result(Status.DEAD, "", "", now);
        }
        if (httpStatus == HttpURLConnection.HTTP_UNAUTHORIZED
                || (httpStatus >= 400 && httpStatus < 500)) {
            return new Result(Status.BLOCKED, "", "", now);
        }
        if (httpStatus != HttpURLConnection.HTTP_OK || oembedJsonOrNull == null) {
            return new Result(Status.UNKNOWN, "", "", now);
        }
        String title = optField(oembedJsonOrNull, "title");
        String author = optField(oembedJsonOrNull, "author_name");
        if (title.isEmpty()) return new Result(Status.UNKNOWN, author, "", now);
        String expected = expectedChannel == null ? "" : expectedChannel.trim();
        if (!expected.isEmpty()) {
            if (author.isEmpty()) return new Result(Status.UNKNOWN, "", title, now);
            if (!author.equalsIgnoreCase(expected)) {
                return new Result(Status.MISMATCH, author, title, now);
            }
        }
        return new Result(Status.VERIFIED, author, title, now);
    }

    private static String optField(String json, String field) {
        try {
            return new JSONObject(json).optString(field, "");
        } catch (Exception e) {
            return "";
        }
    }

    /** Short per-card warning line for a result, or "" when the card stays clean. */
    static String warningLine(Result result) {
        if (result == null) return "";
        switch (result.status) {
            case MISMATCH:
                return "Channel differs from the listed channel — check before trusting it.";
            case BLOCKED:
                return "Can't be checked or played here — may still open in YouTube.";
            default:
                return "";
        }
    }

    /** Newest checkedAtMs in a cache map, or 0 when there is none. */
    static long lastCheckedMs(Map<String, Result> cache) {
        long latest = 0;
        if (cache == null) return 0;
        for (Result r : cache.values()) {
            if (r != null && r.checkedAtMs > latest) latest = r.checkedAtMs;
        }
        return latest;
    }

    /** "3 Dec 2026" for a checkedAtMs, or "" when there is none. */
    static String formatCheckedDate(long checkedAtMs) {
        if (checkedAtMs <= 0) return "";
        return new SimpleDateFormat("d MMM yyyy", Locale.UK).format(new Date(checkedAtMs));
    }

    /** Read the cache from the store. Corrupt or missing cache reads as empty — never throws. */
    static Map<String, Result> load(KeyValueStore store) {
        if (store == null) return new LinkedHashMap<>();
        return parse(store.get(CACHE_KEY, ""));
    }

    /** Persist the cache to the store. Never throws. */
    static void save(KeyValueStore store, Map<String, Result> cache) {
        if (store == null) return;
        try {
            store.put(CACHE_KEY, serialize(cache));
        } catch (Exception e) {
            // Cache is best-effort; a failed write must never break the list.
        }
    }

    /** {matchId: {status, checkedAtMs, author, title}}. Null/empty map serializes to "{}". */
    static String serialize(Map<String, Result> cache) {
        JSONObject out = new JSONObject();
        if (cache == null) return out.toString();
        try {
            for (Map.Entry<String, Result> e : cache.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                JSONObject r = new JSONObject();
                r.put("status", e.getValue().status.name());
                r.put("checkedAtMs", e.getValue().checkedAtMs);
                r.put("author", e.getValue().author);
                r.put("title", e.getValue().title);
                out.put(e.getKey(), r);
            }
        } catch (Exception ignored) {
            // JSONObject.put on plain strings/longs does not throw in practice; keep it safe anyway.
        }
        return out.toString();
    }

    /** Tolerant parse: corrupt JSON reads as empty, a bad entry is skipped, good ones kept. */
    static Map<String, Result> parse(String json) {
        Map<String, Result> out = new LinkedHashMap<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json);
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                JSONObject o = root.optJSONObject(id);
                if (o == null) continue;
                Status status;
                try {
                    status = Status.valueOf(o.optString("status", ""));
                } catch (Exception e) {
                    continue;
                }
                out.put(id, new Result(status, o.optString("author", ""),
                        o.optString("title", ""), o.optLong("checkedAtMs", 0)));
            }
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
        return out;
    }

    /**
     * Check one match against oEmbed. Background-thread only (network). Never throws:
     * any failure — no network, timeout, bad response — is an UNKNOWN result.
     */
    static Result fetch(StudyMatches.Match match) {
        long now = System.currentTimeMillis();
        if (match == null) return new Result(Status.UNKNOWN, "", "", now);
        String url = oembedUrlFor(match.youtubeId);
        if (url == null) return new Result(Status.UNKNOWN, "", "", now);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            // Audit C-07: oEmbed answers directly; a redirect is not followed
            // and the body is capped below (hostile/broken body cannot OOM).
            c.setInstanceFollowRedirects(false);
            int status = c.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                return evaluate(null, status, match.channel);
            }
            InputStream in = c.getInputStream();
            String body;
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > 256 * 1024) {
                        return new Result(Status.UNKNOWN, "", "", System.currentTimeMillis());
                    }
                }
                body = out.toString("UTF-8");
            } finally {
                in.close();
            }
            return evaluate(body, status, match.channel);
        } catch (Exception e) {
            return new Result(Status.UNKNOWN, "", "", System.currentTimeMillis());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Check every match in order (the list is 6 entries; sequential keeps it simple). Never throws. */
    static Map<String, Result> verifyAll(List<StudyMatches.Match> matches) {
        Map<String, Result> out = new LinkedHashMap<>();
        if (matches == null) return out;
        for (StudyMatches.Match m : matches) {
            if (m == null || m.id == null) continue;
            out.put(m.id, fetch(m));
        }
        return out;
    }
}
