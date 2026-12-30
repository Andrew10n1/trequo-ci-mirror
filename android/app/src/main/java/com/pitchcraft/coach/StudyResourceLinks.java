package com.pitchcraft.coach;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/* Live liveness check for the curated study-resource links (Lane D, 3 Dec 2026).
   Study resources are links to outside material, so "live" means each link is re-checked
   the same way Lane A re-checks the match list: a lightweight availability check when the
   resources panel opens. Confirmed-dead links (HTTP 404/410) are hidden from the panel;
   a link that cannot be checked is flagged, never hidden, and still opens so the user can
   judge it themselves. The bundled study-resources.json stays the offline copy, and a
   failed check never deletes the user's notes or log steps for a resource — the log lives
   under study.resources.log.v1 and this class never touches it. Pure logic lives in evaluate() /
   parse() / serialize() so it is covered by a plain JUnit test with no Robolectric; only
   fetch() touches the network, on a background thread, mirroring StudyMatchVerification
   (HttpURLConnection, 8s timeouts, follow redirects, fail soft, never throws). */

final class StudyResourceLinks {
    /** KeyValueStore key for the link-check cache (see CACHE_KEY javadoc). */
    static final String CACHE_KEY = "study.resources.links.v1";

    private static final int TIMEOUT_MS = 8000;

    enum Status { ALIVE, DEAD, UNKNOWN }

    static final class Result {
        final Status status;
        final long checkedAtMs;

        Result(Status status, long checkedAtMs) {
            this.status = status;
            this.checkedAtMs = checkedAtMs;
        }
    }

    private StudyResourceLinks() {
    }

    /**
     * Pure check of one HTTP answer.
     * DEAD: HTTP 404 or 410 — the resource is confirmed gone. Only a decisive 404/410
     *   hides a link; nothing else does.
     * ALIVE: any 2xx — the link answered.
     * UNKNOWN: everything else — no answer at all (no network, timeout), any 5xx, any
     *   other 4xx (a 401/403 paywall or bot-block is not proof the resource is gone),
     *   or a 3xx that survived redirect-following. UNKNOWN never hides a link and never
     *   overwrites a decisive cached verdict (see merge() in StudyResourcesPanel).
     */
    static Result evaluate(int httpStatus) {
        long now = System.currentTimeMillis();
        if (httpStatus == HttpURLConnection.HTTP_NOT_FOUND || httpStatus == HttpURLConnection.HTTP_GONE) {
            return new Result(Status.DEAD, now);
        }
        if (httpStatus >= 200 && httpStatus < 300) {
            return new Result(Status.ALIVE, now);
        }
        return new Result(Status.UNKNOWN, now);
    }

    /**
     * Check one link. Background-thread only (network). Never throws: any failure — no
     * network, timeout, bad URL — is an UNKNOWN result. HEAD first (cheap, no body);
     * servers that refuse HEAD (405/501) get one GET retry, since a refused HEAD says
     * nothing about whether the resource exists.
     */
    static Result fetch(String url) {
        long now = System.currentTimeMillis();
        if (url == null || !url.startsWith("https://")) return new Result(Status.UNKNOWN, now);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setInstanceFollowRedirects(true);
            c.setRequestMethod("HEAD");
            c.setRequestProperty("User-Agent", "Trequo Android study resources/1.0");
            int status = c.getResponseCode();
            if (status == HttpURLConnection.HTTP_BAD_METHOD || status == HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                c.disconnect();
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(TIMEOUT_MS);
                c.setReadTimeout(TIMEOUT_MS);
                c.setInstanceFollowRedirects(true);
                c.setRequestMethod("GET");
                c.setRequestProperty("User-Agent", "Trequo Android study resources/1.0");
                status = c.getResponseCode();
            }
            return evaluate(status);
        } catch (Exception e) {
            return new Result(Status.UNKNOWN, System.currentTimeMillis());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Check every URL in order (the list is small; sequential keeps it simple). Never throws. */
    static Map<String, Result> verifyAll(List<String> urls) {
        Map<String, Result> out = new LinkedHashMap<>();
        if (urls == null) return out;
        for (String url : urls) {
            if (url == null || url.isEmpty()) continue;
            out.put(url, fetch(url));
        }
        return out;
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

    /** "3 Dec 2026" for a checkedAtMs, or "" when there is none. Same format Lane A uses. */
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
            // Cache is best-effort; a failed write must never break the panel.
        }
    }

    /** {url: {status, checkedAtMs}}. Null/empty map serializes to "{}". */
    static String serialize(Map<String, Result> cache) {
        JSONObject out = new JSONObject();
        if (cache == null) return out.toString();
        try {
            for (Map.Entry<String, Result> e : cache.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                JSONObject r = new JSONObject();
                r.put("status", e.getValue().status.name());
                r.put("checkedAtMs", e.getValue().checkedAtMs);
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
                String url = keys.next();
                JSONObject o = root.optJSONObject(url);
                if (o == null) continue;
                Status status;
                try {
                    status = Status.valueOf(o.optString("status", ""));
                } catch (Exception e) {
                    continue;
                }
                out.put(url, new Result(status, o.optLong("checkedAtMs", 0)));
            }
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
        return out;
    }
}
