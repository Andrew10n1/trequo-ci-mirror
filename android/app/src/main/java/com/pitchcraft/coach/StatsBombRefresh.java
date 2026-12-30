package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Refreshes stored StatsBomb matches from the StatsBomb open-data repo (Lane B, 3 Dec 2026).
 *
 * <p>User rule (3 Dec 2026): everything in the app should always be updating and fetching — no
 * stale bundled content. A stored match is re-fetched from
 * {@code https://raw.githubusercontent.com/statsbomb/open-data/master/data/events/<matchId>.json}
 * — the same events URL {@code tools/statsbomb-import.js} uses, and the only id the download
 * needs is the numeric match id. The bundled France–Croatia 2018 sample stays the offline
 * fallback: it is only replaced when a refresh actually succeeds, and a refresh upgrades a
 * trimmed sample to the full match (same id, same meta), which is intended.
 *
 * <p>Fail-soft, like the rest of this lane: the stored copy is never overwritten on failure.
 * {@code save()} is called only after the fetched payload parses as a JSON array, contains at
 * least one event, and — for any event that carries one — its {@code match_id} agrees with the
 * stored id. (Raw event files in the current open-data shape carry no per-event
 * {@code match_id}; the URL itself is id-addressed, so a 200 for that URL is the id match, and
 * the scan is a defensive check for payloads that do carry one.) A fetch failure is
 * {@link Result#NO_NETWORK}; a fetched payload that does not parse, is empty, or is for the
 * wrong match is {@link Result#FAILED}; either way the stored data is untouched.
 *
 * <p>Throttle: at most one refresh attempt per stored match per hour, so opening the study
 * screen repeatedly does not hammer the repo. The throttle lives on {@link #refresh}, the
 * async entry point the screen calls; the synchronous {@link #refreshSync} underneath does
 * not consult it, so tests stay deterministic. No new dependencies, no API key, StatsBomb
 * open data only — the stored attribution is untouched.
 */
final class StatsBombRefresh {
    /** Events URL, mirroring {@code eventsUrl()} in tools/statsbomb-import.js. */
    static String eventsUrl(long matchId) {
        return "https://raw.githubusercontent.com/statsbomb/open-data/master/data/events/" + matchId + ".json";
    }

    /** A full match is ~2.5 MB; 10 s to connect, 20 s to read. The 30 s values were
     * long for mobile (FP-10, 8 Dec 2026); 20 s still leaves room for a full match on
     * a slow connection, and the fail-soft rule means a timeout never loses data. */
    static final int CONNECT_TIMEOUT_MS = 10_000;
    static final int READ_TIMEOUT_MS = 20_000;
    /** Refuse absurd payloads: nothing legitimate here is anywhere near 10 MB. */
    static final int MAX_BYTES = 10 * 1024 * 1024;
    /** At most one refresh attempt per stored match per hour. */
    static final long THROTTLE_MS = 60L * 60L * 1000L;

    enum Result {
        /** Saved; the callback's event count is the parsed event count now stored. */
        REFRESHED,
        /** Any fetch failure (no network, non-200, too large, fetcher threw). Stored data untouched. */
        NO_NETWORK,
        /** Fetched payload did not parse, had zero events, or was for the wrong match. Stored data untouched. */
        FAILED,
        /** Stored match has id 0 or no id, so there is no events URL to fetch. */
        NOT_SUPPORTED
    }

    /** Called when a background refresh finishes. {@code eventCount} is meaningful for REFRESHED only. */
    interface Callback {
        void onResult(long matchId, Result result, int eventCount);
    }

    /** Fetches a URL body as text. Implementations never throw to the refresh caller: a failure
     * is a null return or a thrown exception, both read as NO_NETWORK. Injectable so tests can fake it. */
    interface Fetcher {
        String fetch(String url) throws Exception;
    }

    /** The real fetcher: background thread, HttpURLConnection, mirroring ThumbnailLoader. */
    static final class HttpFetcher implements Fetcher {
        @Override
        public String fetch(String url) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(CONNECT_TIMEOUT_MS);
                c.setReadTimeout(READ_TIMEOUT_MS);
                c.setInstanceFollowRedirects(true);
                c.setRequestProperty("User-Agent", "trequo-statsbomb-refresh");
                if (c.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
                InputStream in = c.getInputStream();
                try {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        if (out.size() > MAX_BYTES) return null;
                    }
                    return out.toString("UTF-8");
                } finally {
                    in.close();
                }
            } catch (Exception e) {
                return null;
            } finally {
                if (c != null) c.disconnect();
            }
        }
    }

    private static final Fetcher DEFAULT_FETCHER = new HttpFetcher();

    private StatsBombRefresh() {
    }

    /**
     * Refreshes one stored match on a background thread; never blocks the caller and never
     * throws. The callback runs on that background thread — a screen must post back to the UI
     * thread itself before touching views. A {@code null} fetcher uses the real HTTP fetcher;
     * a {@code null} callback is allowed. Throttled (an attempt for this match within the last
     * hour): does nothing and makes no callback.
     */
    static void refresh(final StatsBombStore store, final StatsBombStore.Match stored,
                        final Fetcher fetcher, final Callback cb) {
        if (store == null || stored == null || stored.id == 0) {
            if (cb != null && stored != null) cb.onResult(stored.id, Result.NOT_SUPPORTED, 0);
            return;
        }
        /* Durable throttle (FP-9): the attempt is claimed in the store, so it
           survives process death. */
        if (!store.tryClaimAttempt(stored.id, System.currentTimeMillis(), THROTTLE_MS)) return;
        final Fetcher f = fetcher != null ? fetcher : DEFAULT_FETCHER;
        new Thread(() -> {
            Result result = refreshSync(store, stored, f);
            int count = 0;
            if (result == Result.REFRESHED) {
                StatsBombStore.Match saved = store.match(stored.id);
                if (saved != null) count = saved.events.size();
            }
            if (cb != null) cb.onResult(stored.id, result, count);
        }).start();
    }

    /**
     * The synchronous core, for tests and for any caller already on a background thread.
     * Fetches the raw events array for {@code stored.id}, builds the normalized object from
     * the STORED meta plus the fresh events, and saves it via {@code store.save()}. Does not
     * consult the throttle. Never throws: every failure maps to a {@link Result}.
     */
    static Result refreshSync(StatsBombStore store, StatsBombStore.Match stored, Fetcher fetcher) {
        if (store == null || stored == null || stored.id == 0) return Result.NOT_SUPPORTED;
        Fetcher f = fetcher != null ? fetcher : DEFAULT_FETCHER;
        String body;
        try {
            body = f.fetch(eventsUrl(stored.id));
        } catch (Exception e) {
            return Result.NO_NETWORK;
        }
        if (body == null || body.trim().isEmpty()) return Result.NO_NETWORK;
        JSONArray raw;
        try {
            raw = new JSONArray(body.trim());
        } catch (Exception e) {
            return Result.FAILED;
        }
        if (raw.length() == 0) return Result.FAILED;
        if (!idsMatch(raw, stored.id)) return Result.FAILED;
        String normalized;
        try {
            normalized = buildNormalized(stored, raw).toString();
        } catch (Exception e) {
            return Result.FAILED;
        }
        StatsBombStore.Match saved = store.save(normalized);
        return saved != null ? Result.REFRESHED : Result.FAILED;
    }

    /**
     * The id check: any event carrying a {@code match_id} must agree with the stored id.
     * Raw event files in the current open-data shape carry no per-event {@code match_id}, so
     * the check normally passes vacuously — the URL itself is id-addressed.
     */
    private static boolean idsMatch(JSONArray raw, long storedId) {
        for (int i = 0; i < raw.length(); i++) {
            JSONObject event = raw.optJSONObject(i);
            if (event == null) continue;
            if (event.has("match_id") && event.optLong("match_id", storedId) != storedId) return false;
        }
        return true;
    }

    /**
     * The normalized object the store reads, from the STORED meta (id, date, competition,
     * season, stage, teams, scores) plus the fresh raw events. {@code sample:false},
     * {@code total_events} is the raw array length, and {@code refreshed_at_ms} is now — so a
     * refresh upgrades a trimmed sample to the full match under the same id and meta.
     */
    static JSONObject buildNormalized(StatsBombStore.Match stored, JSONArray rawEvents) throws Exception {
        JSONObject meta = new JSONObject();
        meta.put("id", stored.id);
        meta.put("date", stored.date);
        meta.put("competition", stored.competition);
        meta.put("season", stored.season);
        meta.put("stage", stored.stage);
        meta.put("home_team", stored.homeTeam);
        meta.put("away_team", stored.awayTeam);
        if (stored.homeScore != null) meta.put("home_score", stored.homeScore.intValue());
        if (stored.awayScore != null) meta.put("away_score", stored.awayScore.intValue());
        JSONObject out = new JSONObject();
        out.put("format", "statsbomb-normalized.v1");
        out.put("sample", false);
        out.put("source", StatsBombStore.SOURCE);
        out.put("source_url", StatsBombStore.SOURCE_URL);
        out.put("match", meta);
        out.put("total_events", rawEvents.length());
        out.put("refreshed_at_ms", System.currentTimeMillis());
        out.put("events", rawEvents);
        return out;
    }

}
