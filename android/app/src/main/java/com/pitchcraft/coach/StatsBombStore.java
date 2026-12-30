package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * StatsBomb open-data matches on the device. A downloaded match is stored as the normalized JSON
 * written by tools/statsbomb-import.js (format "statsbomb-normalized.v1"); the bundled trimmed
 * sample (format "statsbomb-sample.v1") reads the same way. The parser accepts both shapes of
 * event inside those files: raw StatsBomb events (type/team/player as {"id","name"} objects,
 * location as [x, y]) and already-normalized events (plain strings, x/y numbers) — so a file
 * re-reads to the same events it was written from.
 *
 * Additive key "statsbomb.matches.v1". Full matches are fetched on demand into local storage
 * (see tools/statsbomb-import.js); only the small labelled sample ships in the app. Source is
 * StatsBomb Open Data (github.com/hudl/open-data), free open data under the StatsBomb Public Data User Agreement (no CC licence) — see
 * docs/video-data-study/statsbomb-format.md for the model, the coordinate contract and the terms.
 *
 * Visual contract: every event carries x/y on the 120 x 80 StatsBomb pitch (see StatsBombStore
 * Javadoc on the coordinate rule), and the aggregates below hand the pitch visuals point lists —
 * passMap points (start -> end), shotMap points, heatZones cells — never tables. The Java rules
 * mirror js/statsbomb.js exactly; the two parsers must agree on the bundled sample.
 *
 * Freeze-frame delta (Match Study M2, 12 Dec 2026): a Shot event also carries its
 * {@code shot.freeze_frame} (every player StatsBomb located at the shot, teammate flag
 * included), {@code shot.technique}, {@code shot.type}, {@code shot.first_time} and the
 * event-level {@code under_pressure} flag, when the file has them. The bundled trimmed
 * sample has none of the freeze frames (its sample_note says they were dropped in
 * trimming) and no under_pressure; a refreshed or fully imported match does. Absence is
 * kept as absence (empty list / null) — never filled in. This is a single located frame
 * per shot from event data, not tracking data, and nothing here is pitch control.
 *
 * Audit-fixes-data delta (4 Dec 2026): Event also carries {@code recipient} — the pass
 * recipient from raw {@code pass.recipient}, or from an already-normalized file. The branch
 * parser dropped it, so no pass network could be built from explicit passer -> receiver
 * edges; a missing recipient is "" — never an invented receiver.
 */
final class StatsBombStore {
    static final String KEY = "statsbomb.matches.v1";
    /** Last refresh *attempt* per match id, as a JSON object {"<id>": <epoch ms>}.
     * Separate from the matches blob: an attempt is recorded up front (before the
     * fetch), so a failed attempt still counts against the throttle. Durable
     * (FP-9, 8 Dec 2026): the old in-memory throttle reset on process death, so
     * every restart re-fetched every match. */
    static final String ATTEMPT_KEY = "statsbomb.refresh.attempts.v1";
    static final int MAX_MATCHES = 20;
    static final int MAX_EVENTS_PER_MATCH = 4000;
    static final double PITCH_LENGTH = 120.0;
    static final double PITCH_WIDTH = 80.0;
    static final int HEAT_COLS = 6;
    static final int HEAT_ROWS = 4;

    /** Event types that carry no on-ball action and are skipped, not parsed. The real data spells
     * it "Camera off" (lowercase o), so both casings are listed. */
    static final Set<String> META_TYPES = new HashSet<>(Arrays.asList(
            "Starting XI", "Half Start", "Half End", "Half Time", "Camera On", "Camera Off", "Camera off"));

    /** A pass with no outcome recorded completed; these outcomes mean it did not. */
    static final Set<String> INCOMPLETE_PASS_OUTCOMES = new HashSet<>(Arrays.asList(
            "Incomplete", "Out", "Pass Offside", "Unknown"));

    static final String SOURCE = "StatsBomb Open Data";
    static final String SOURCE_URL = "https://github.com/hudl/open-data";
    /** The bundled sample match: France 4–2 Croatia, 2018 World Cup final, match 8658. */
    static final long SAMPLE_MATCH_ID = 8658L;
    static final String SAMPLE_ASSET = "statsbomb/sample-france-croatia-2018-final.json";

    static final class Event {
        String id = "";
        int index = -1;
        int period;
        int minute;
        int second;
        String timestamp = "";
        String type = "";
        String team = "";
        String player = "";
        String recipient = "";
        /** Substitution replacement (player coming ON), "" otherwise.
         *  D-22: retained so lineup minutes survive import. */
        String replacement = "";
        String position = "";
        String playPattern = "";
        Double x;
        Double y;
        Double endX;
        Double endY;
        String outcome = "";
        Double xg;
        String bodyPart = "";
        /** StatsBomb pass.type ("Corner", "Free Kick", ...), pass.technique
         * ("Inswinging", ...) and pass.body_part ("Head", ...) from the raw file,
         * so set-piece deliveries can be identified and their swing read.
         * "" when the file does not carry them (older stored matches, trimmed
         * sample): never invented. */
        String passType = "";
        String passTechnique = "";
        String passBodyPart = "";
        /** Shot technique ("Normal", "Volley", ...), "" when not recorded / not a shot. */
        String shotTechnique = "";
        /** Shot type ("Open Play", "Penalty", ...), "" when not recorded / not a shot. */
        String shotType = "";
        /** shot.key_pass_id: id of the pass that created this shot, "" when the file
         * records none (older stored matches, no key pass). Never invented; xA
         * (ExpectedAssists) credits only links that resolve to a pass in the file. */
        String keyPassId = "";
        /** shot.first_time; null when the file does not say (absence is not "false"). */
        Boolean firstTime;
        /** Event-level under_pressure; null when the file does not say. */
        Boolean underPressure;
        /** Players located at the shot (shot.freeze_frame); empty when the file has none. */
        final List<FreezePlayer> freezeFrame = new ArrayList<>();

        boolean hasLocation() {
            return x != null && y != null;
        }
    }

    /** One player in a shot freeze frame, in the same attacking-right 120 x 80 frame. */
    static final class FreezePlayer {
        String player = "";
        String position = "";
        boolean teammate;
        double x;
        double y;

        boolean isGoalkeeper() {
            return position != null && position.contains("Goalkeeper");
        }
    }

    static final class Match {
        long id;
        String date = "";
        String competition = "";
        String season = "";
        String stage = "";
        String homeTeam = "";
        String awayTeam = "";
        Integer homeScore;
        Integer awayScore;
        boolean sample;
        int totalEvents;
        boolean truncated;
        /** Epoch ms of the last successful refresh from the StatsBomb repo (Lane B, 3 Dec 2026).
         * 0 = never refreshed: the bundled sample and every record stored before this field
         * existed. It is metadata only; it never changes parsing, aggregates or storage. */
        long refreshedAtMs;
        /** D-22 lineup minutes by player name, computed at import from
         *  Starting XI + Substitution (+ red-card) events when the file
         *  carries them; empty when it does not (per-90 then falls back
         *  to the labelled event-span estimate). */
        final java.util.Map<String, Double> lineupMinutes =
                new java.util.LinkedHashMap<>();
        /** "lineup" when lineupMinutes came from lineups/subs, else "". */
        String minutesSource = "";
        final List<Event> events = new ArrayList<>();
    }

    /** One point on a map: a pass (start -> end) or a shot. Draw these, not the event list. */
    static final class MapPoint {
        double x;
        double y;
        Double endX;
        Double endY;
        int minute;
        int second;
        int period;
        String player = "";
        String outcome = "";
        double xg;
        String bodyPart = "";
        boolean complete;
        boolean forward;
        boolean progressive;
        boolean goal;
    }

    /** One 20 x 20-yard cell of the 6 x 4 heat grid over the 120 x 80 pitch. */
    static final class HeatCell {
        int col;
        int row;
        double x0;
        double y0;
        double x1;
        double y1;
        int count;
        double share;
    }

    /**
     * F6 (P2, 3 Dec 2026): one static lock for every read-modify-write on the single store
     * key {@code statsbomb.matches.v1}. {@code triggerRefreshes()} fires one background
     * thread per stored match, and each thread's {@code save()} used to read the same list
     * and write back only its own update — last writer won and the other match's refreshed
     * events vanished, while the per-match throttle had already marked the attempt, so it
     * would not retry for an hour. With the whole read-modify-write under this lock a
     * refresh's write can no longer be lost to a concurrent refresh, which is what keeps
     * the throttle marking (an attempt, made up front in {@link StatsBombRefresh#refresh})
     * consistent with the save: no attempt is ever marked while its write was silently
     * dropped to another refresh. A save that fails for another reason now returns null
     * instead of claiming success, so the refresh reports FAILED and the screen shows
     * "Couldn't refresh data" rather than a false refresh. The lock is static because
     * the key is global to the store, not per instance — two {@code StatsBombStore}
     * instances over the same {@link KeyValueStore} share it.
     */
    private static final Object LOCK = new Object();

    private final KeyValueStore store;

    StatsBombStore(KeyValueStore store) {
        this.store = store;
    }

    List<Match> all() {
        synchronized (LOCK) {
            return parse(store.get(KEY, ""));
        }
    }

    int count() {
        return all().size();
    }

    Match match(long id) {
        for (Match m : all()) {
            if (m.id == id) return m;
        }
        return null;
    }

    /**
     * Saves a normalized match file (JSON string as written by tools/statsbomb-import.js).
     * Replaces a match with the same id. The whole read-modify-write runs under
     * {@link #LOCK}, so concurrent saves cannot lose each other (F6). Returns the stored
     * match, or null when the file does not parse, the store already holds MAX_MATCHES
     * different matches, the stored blob is corrupt (it is left untouched, never
     * overwritten with only this match — see {@link #parseStrict}), or the write itself
     * fails. A null return is therefore never a silent loss: the caller
     * (StatsBombRefresh.refreshSync) reports it as FAILED.
     */
    Match save(String normalizedJson) {
        Match parsed = parseMatch(normalizedJson);
        if (parsed == null) return null;
        synchronized (LOCK) {
            List<Match> matches = parseStrict(store.get(KEY, ""));
            if (matches == null) {
                android.util.Log.w("TrequoStatsBomb",
                        "Match not saved: stored matches are corrupt, keeping the blob untouched");
                return null;
            }
            boolean exists = false;
            for (int i = 0; i < matches.size(); i++) {
                if (matches.get(i).id == parsed.id) {
                    matches.set(i, parsed);
                    exists = true;
                }
            }
            if (!exists) {
                if (matches.size() >= MAX_MATCHES) return null;
                matches.add(parsed);
            }
            return write(matches) ? parsed : null;
        }
    }

    void remove(long id) {
        synchronized (LOCK) {
            List<Match> matches = parseStrict(store.get(KEY, ""));
            if (matches == null) {
                android.util.Log.w("TrequoStatsBomb",
                        "Match not removed: stored matches are corrupt, keeping the blob untouched");
                return;
            }
            for (int i = matches.size() - 1; i >= 0; i--) {
                if (matches.get(i).id == id) matches.remove(i);
            }
            write(matches);
        }
    }

    /**
     * Throttle, durable (FP-9, 8 Dec 2026). Atomically claims one refresh attempt
     * for a match: returns true and records the attempt when no attempt was made
     * within {@code throttleMs}, false when throttled. The attempt is recorded up
     * front (before the fetch), so a failed attempt still counts. The attempts live
     * under {@link #ATTEMPT_KEY}, separate from the matches blob, and survive process
     * death — the old in-memory throttle reset on every restart. Fail-soft: a corrupt
     * attempts blob reads as no attempts, and a failed write leaves the throttle
     * unclaimed (the refresh may run twice, never lost).
     */
    boolean tryClaimAttempt(long matchId, long now, long throttleMs) {
        synchronized (LOCK) {
            JSONObject attempts = readAttempts();
            long last = attempts.optLong(Long.toString(matchId), 0);
            if (last > 0 && now - last < throttleMs) return false;
            try {
                attempts.put(Long.toString(matchId), now);
                store.put(ATTEMPT_KEY, attempts.toString());
            } catch (JSONException e) {
                android.util.Log.w("TrequoStatsBomb", "Refresh attempt not recorded");
            }
            return true;
        }
    }

    /** Test-only: clears the persisted attempts so a test can attempt again. */
    void clearAttemptsForTests() {
        synchronized (LOCK) {
            store.put(ATTEMPT_KEY, "{}");
        }
    }

    private JSONObject readAttempts() {
        try {
            String raw = store.get(ATTEMPT_KEY, "{}");
            if (raw == null || raw.isEmpty()) return new JSONObject();
            return new JSONObject(raw);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /**
     * Writes the whole match list back under {@link #LOCK} (callers hold it; this is
     * synchronised too so a direct call can never interleave). Returns false when the
     * list could not be serialised, so save() can report the loss instead of claiming
     * the match is stored.
     */
    private boolean write(List<Match> matches) {
        synchronized (LOCK) {
            try {
                JSONArray out = new JSONArray();
                for (Match m : matches) out.put(toJson(m));
                JSONObject root = new JSONObject();
                root.put("v", 1);
                root.put("matches", out);
                store.put(KEY, root.toString());
                return true;
            } catch (JSONException e) {
                android.util.Log.w("TrequoStatsBomb", "Match list not saved");
                return false;
            }
        }
    }

    static JSONObject toJson(Match m) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", m.id);
        o.put("date", m.date);
        o.put("competition", m.competition);
        o.put("season", m.season);
        o.put("stage", m.stage);
        o.put("home_team", m.homeTeam);
        o.put("away_team", m.awayTeam);
        if (m.homeScore != null) o.put("home_score", m.homeScore.intValue());
        if (m.awayScore != null) o.put("away_score", m.awayScore.intValue());
        o.put("sample", m.sample);
        o.put("truncated", m.truncated);
        o.put("total_events", m.totalEvents);
        o.put("refreshed_at_ms", m.refreshedAtMs);
        if (!m.lineupMinutes.isEmpty()) {
            JSONObject minutes = new JSONObject();
            for (java.util.Map.Entry<String, Double> en
                    : m.lineupMinutes.entrySet()) {
                minutes.put(en.getKey(), en.getValue().doubleValue());
            }
            o.put("lineup_minutes", minutes);
            o.put("minutes_source", m.minutesSource);
        }
        JSONArray events = new JSONArray();
        for (Event e : m.events) events.put(eventToJson(e));
        o.put("events", events);
        return o;
    }

    static JSONObject eventToJson(Event e) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", e.id);
        o.put("index", e.index);
        o.put("period", e.period);
        o.put("minute", e.minute);
        o.put("second", e.second);
        o.put("timestamp", e.timestamp);
        o.put("type", e.type);
        o.put("team", e.team);
        o.put("player", e.player);
        o.put("recipient", e.recipient);
        o.put("replacement", e.replacement);
        o.put("position", e.position);
        o.put("playPattern", e.playPattern);
        if (e.x != null) o.put("x", e.x.doubleValue());
        if (e.y != null) o.put("y", e.y.doubleValue());
        if (e.endX != null) o.put("endX", e.endX.doubleValue());
        if (e.endY != null) o.put("endY", e.endY.doubleValue());
        o.put("outcome", e.outcome);
        if (e.xg != null) o.put("xg", e.xg.doubleValue());
        o.put("bodyPart", e.bodyPart);
        o.put("passType", e.passType);
        o.put("passTechnique", e.passTechnique);
        o.put("passBodyPart", e.passBodyPart);
        o.put("shotTechnique", e.shotTechnique);
        o.put("shotType", e.shotType);
        o.put("keyPassId", e.keyPassId);
        if (e.firstTime != null) o.put("firstTime", e.firstTime.booleanValue());
        if (e.underPressure != null) o.put("underPressure", e.underPressure.booleanValue());
        if (!e.freezeFrame.isEmpty()) {
            JSONArray frame = new JSONArray();
            for (FreezePlayer f : e.freezeFrame) {
                JSONObject fo = new JSONObject();
                fo.put("player", f.player);
                fo.put("position", f.position);
                fo.put("teammate", f.teammate);
                fo.put("x", f.x);
                fo.put("y", f.y);
                frame.put(fo);
            }
            o.put("freezeFrame", frame);
        }
        return o;
    }

    /** Fail-soft: corrupt or empty storage reads as no matches, never a crash. */
    static List<Match> parse(String raw) {
        List<Match> parsed = parseStrict(raw);
        return parsed == null ? new ArrayList<>() : parsed;
    }

    /**
     * Strict read for writers: the parsed list, or null when {@code raw} is non-blank but
     * cannot be parsed at all, or is a valid JSON object with no {@code matches} key.
     * Blank input is a genuinely empty store, not corruption.
     * {@link #save} and {@link #remove} refuse to write on null instead of writing back
     * only the matches they know about — the old fail-soft parse returned an empty list
     * for a corrupt blob, so a save wrote back just the new match and silently dropped
     * every other match from the blob (F6 follow-up). The corrupt value is left in place,
     * so nothing is destroyed and a repaired import can still recover it.
     */
    private static List<Match> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            // J17: a valid JSON object with no "matches" key at all is the wrong shape
            // (e.g. a single match object), not an empty store — treat it as corrupt
            // so save() refuses and leaves the blob untouched, as for unparseable JSON.
            if (!root.has("matches")) return null;
            if (root.optJSONArray("matches") == null) return null;
            JSONArray arr = root.optJSONArray("matches");
            List<Match> out = new ArrayList<>();
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Match m = parseMatchObject(o);
                if (m != null) out.add(m);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Parses one normalized match file (or one stored match object). Null when it is not one. */
    static Match parseMatch(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            return parseMatchObject(new JSONObject(json));
        } catch (Exception e) {
            return null;
        }
    }

    static Match parseMatchObject(JSONObject o) {
        if (o == null) return null;
        JSONObject meta = o.has("match") ? o.optJSONObject("match") : o;
        if (meta == null) return null;
        Match m = new Match();
        if (meta.has("id")) m.id = meta.optLong("id", 0);
        else if (meta.has("match_id")) m.id = meta.optLong("match_id", 0);
        if (m.id == 0) return null;
        m.date = meta.optString("date", meta.optString("match_date", ""));
        m.competition = meta.optString("competition", "");
        if (m.competition.isEmpty() && meta.has("competition")) {
            JSONObject c = meta.optJSONObject("competition");
            if (c != null) m.competition = c.optString("competition_name", "");
        }
        m.season = meta.optString("season", "");
        if (m.season.isEmpty() && meta.has("season")) {
            JSONObject s = meta.optJSONObject("season");
            if (s != null) m.season = s.optString("season_name", "");
        }
        m.stage = meta.optString("stage", "");
        m.homeTeam = meta.optString("home_team", "");
        m.awayTeam = meta.optString("away_team", "");
        // JSON null is "unknown", never 0 (has() is true for a null value).
        if (o.has("home_score") && !o.isNull("home_score")) m.homeScore = o.optInt("home_score");
        else if (meta.has("home_score") && !meta.isNull("home_score")) m.homeScore = meta.optInt("home_score");
        if (o.has("away_score") && !o.isNull("away_score")) m.awayScore = o.optInt("away_score");
        else if (meta.has("away_score") && !meta.isNull("away_score")) m.awayScore = meta.optInt("away_score");
        m.sample = o.optBoolean("sample", false);
        m.truncated = o.optBoolean("truncated", false);
        m.totalEvents = o.optInt("total_events", o.optInt("full_event_count", 0));
        // Top-level key as written by toJson(); fall back to the nested meta object.
        // Old stored records have neither, so optLong's 0 keeps them parsing as "never refreshed".
        m.refreshedAtMs = o.optLong("refreshed_at_ms", meta.optLong("refreshed_at_ms", 0));
        JSONArray arr = o.optJSONArray("events");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                if (m.events.size() >= MAX_EVENTS_PER_MATCH) {
                    m.truncated = true;
                    break;
                }
                JSONObject raw = arr.optJSONObject(i);
                if (raw == null) continue;
                Event e = parseEvent(raw);
                if (e != null) m.events.add(e);
            }
        }
        if (m.totalEvents == 0) m.totalEvents = m.events.size();
        // A declared sample whose full count exceeds the stored event array
        // is a trimmed stream even when no cap was hit while parsing it;
        // fitting/validation pools must not read it as a full match.
        if (m.sample && arr != null && m.totalEvents > arr.length()) m.truncated = true;
        // D-22: lineup minutes from the raw file (Starting XI is a meta
        // type dropped from events, so read it here), or the stored
        // lineup_minutes object on re-read. Empty stays empty.
        JSONObject storedMinutes = o.optJSONObject("lineup_minutes");
        if (storedMinutes != null) {
            java.util.Iterator<String> keys = storedMinutes.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                double v = storedMinutes.optDouble(name, Double.NaN);
                if (!name.isEmpty() && Double.isFinite(v) && v >= 0) {
                    m.lineupMinutes.put(name, v);
                }
            }
            if (!m.lineupMinutes.isEmpty()) {
                m.minutesSource = o.optString("minutes_source", "lineup");
            }
        }
        if (m.lineupMinutes.isEmpty() && arr != null && !m.truncated) {
            computeLineupMinutes(m, arr);
        }
        return m;
    }

    /**
     * D-22: minutes from Starting XI (tactics.lineup) + Substitution
     * (player off, substitution.replacement on) + red cards
     * (foul_committed/bad_behaviour card) + Player Off/On, closed at
     * the last event minute. No Starting XI in the file = no lineup
     * minutes (never guessed from first events).
     */
    static void computeLineupMinutes(Match m, JSONArray arr) {
        java.util.Map<String, Double> onSince = new java.util.LinkedHashMap<>();
        java.util.Map<String, Double> totals = new java.util.LinkedHashMap<>();
        double end = 0;
        boolean sawLineup = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject raw = arr.optJSONObject(i);
            if (raw == null) continue;
            String type = nameOf(raw, "type");
            double t = raw.optInt("minute", 0) + raw.optInt("second", 0) / 60.0;
            end = Math.max(end, t);
            if ("Starting XI".equals(type)) {
                JSONObject tactics = raw.optJSONObject("tactics");
                JSONArray lineup = tactics == null ? null
                        : tactics.optJSONArray("lineup");
                if (lineup == null) continue;
                for (int j = 0; j < lineup.length(); j++) {
                    JSONObject row = lineup.optJSONObject(j);
                    if (row == null) continue;
                    String name = nameOf(row, "player");
                    if (!name.isEmpty() && !onSince.containsKey(name)) {
                        onSince.put(name, 0.0);
                        sawLineup = true;
                    }
                }
            } else if ("Substitution".equals(type)) {
                String off = nameOf(raw, "player");
                JSONObject sub = raw.optJSONObject("substitution");
                String on = sub == null ? optStringOrEmpty(raw, "replacement")
                        : nameOf(sub, "replacement");
                closeMinutes(onSince, totals, off, t);
                if (!on.isEmpty() && !onSince.containsKey(on)) {
                    onSince.put(on, t);
                }
            } else if ("Player Off".equals(type)) {
                closeMinutes(onSince, totals, nameOf(raw, "player"), t);
            } else if ("Player On".equals(type)) {
                String on = nameOf(raw, "player");
                if (!on.isEmpty() && !onSince.containsKey(on)) {
                    onSince.put(on, t);
                }
            } else if ("Foul Committed".equals(type)
                    || "Bad Behaviour".equals(type)) {
                JSONObject detail = raw.optJSONObject(
                        "Foul Committed".equals(type)
                                ? "foul_committed" : "bad_behaviour");
                String card = detail == null ? "" : nameOf(detail, "card");
                if (card.contains("Red") || card.contains("Second Yellow")) {
                    closeMinutes(onSince, totals, nameOf(raw, "player"), t);
                }
            }
        }
        if (!sawLineup || end <= 0) return;
        for (java.util.Map.Entry<String, Double> en
                : new java.util.ArrayList<>(onSince.entrySet())) {
            closeMinutes(onSince, totals, en.getKey(), end);
        }
        m.lineupMinutes.putAll(totals);
        m.minutesSource = "lineup";
    }

    private static void closeMinutes(java.util.Map<String, Double> onSince,
                                     java.util.Map<String, Double> totals,
                                     String name, double t) {
        if (name == null || name.isEmpty()) return;
        Double since = onSince.remove(name);
        if (since == null) return;
        double played = Math.max(0, t - since);
        Double prev = totals.get(name);
        totals.put(name, (prev == null ? 0 : prev) + played);
    }

    /** One event in either shape; null for meta types, malformed input or a missing type. */
    static Event parseEvent(JSONObject raw) {
        if (raw == null) return null;
        String type = nameOf(raw, "type");
        if (type.isEmpty() || META_TYPES.contains(type)) return null;
        Event e = new Event();
        e.id = raw.optString("id", "");
        e.index = raw.has("index") ? raw.optInt("index", -1) : -1;
        e.period = raw.optInt("period", 0);
        e.minute = raw.optInt("minute", 0);
        e.second = raw.optInt("second", 0);
        e.timestamp = raw.optString("timestamp", "");
        e.type = type;
        e.team = nameOf(raw, "team");
        e.player = nameOf(raw, "player");
        JSONObject pass = raw.optJSONObject("pass");
        e.recipient = pass != null ? nameOf(pass, "recipient") : "";
        if (e.recipient.isEmpty()) e.recipient = raw.optString("recipient", "");
        JSONObject substitution = raw.optJSONObject("substitution");
        e.replacement = substitution == null
                ? optStringOrEmpty(raw, "replacement")
                : nameOf(substitution, "replacement");
        e.position = nameOf(raw, "position");
        e.playPattern = nameOf(raw, "play_pattern");
        if (e.playPattern.isEmpty()) e.playPattern = raw.optString("playPattern", "");
        JSONArray loc = raw.optJSONArray("location");
        Double x = loc != null && loc.length() > 0 ? num(loc.opt(0)) : num(raw.opt("x"));
        Double y = loc != null && loc.length() > 1 ? num(loc.opt(1)) : num(raw.opt("y"));
        e.x = clamp(x, PITCH_LENGTH);
        e.y = clamp(y, PITCH_WIDTH);
        double[] end = endLocation(raw);
        e.endX = clamp(end == null ? num(raw.opt("endX")) : Double.valueOf(end[0]), PITCH_LENGTH);
        e.endY = clamp(end == null ? num(raw.opt("endY")) : Double.valueOf(end[1]), PITCH_WIDTH);
        e.outcome = outcomeOf(raw);
        JSONObject shot = raw.optJSONObject("shot");
        e.xg = shot != null ? num(shot.opt("statsbomb_xg")) : num(raw.opt("xg"));
        if (shot != null) e.bodyPart = nameOf(shot, "body_part");
        if (e.bodyPart.isEmpty() && !raw.isNull("bodyPart")) e.bodyPart = raw.optString("bodyPart", "");
        JSONObject pass0 = raw.optJSONObject("pass");
        if (pass0 != null) {
            e.passType = nameOf(pass0, "type");
            e.passTechnique = nameOf(pass0, "technique");
            e.passBodyPart = nameOf(pass0, "body_part");
        }
        if (e.passType.isEmpty()) e.passType = optStringOrEmpty(raw, "passType");
        if (e.passTechnique.isEmpty()) e.passTechnique = optStringOrEmpty(raw, "passTechnique");
        if (e.passBodyPart.isEmpty()) e.passBodyPart = optStringOrEmpty(raw, "passBodyPart");
        if (shot != null) {
            e.shotTechnique = nameOf(shot, "technique");
            e.shotType = nameOf(shot, "type");
            if (!shot.isNull("first_time")) e.firstTime = shot.optBoolean("first_time");
        }
        if (e.shotTechnique.isEmpty() && !raw.isNull("shotTechnique")) {
            e.shotTechnique = raw.optString("shotTechnique", "");
        }
        if (e.shotType.isEmpty() && !raw.isNull("shotType")) e.shotType = raw.optString("shotType", "");
        if (shot != null) e.keyPassId = optStringOrEmpty(shot, "key_pass_id");
        if (e.keyPassId.isEmpty()) e.keyPassId = optStringOrEmpty(raw, "keyPassId");
        if (e.firstTime == null && !raw.isNull("firstTime")) e.firstTime = raw.optBoolean("firstTime");
        if (!raw.isNull("under_pressure")) e.underPressure = raw.optBoolean("under_pressure");
        else if (!raw.isNull("underPressure")) e.underPressure = raw.optBoolean("underPressure");
        JSONArray frame = shot != null ? shot.optJSONArray("freeze_frame") : null;
        if (frame == null) frame = raw.optJSONArray("freezeFrame");
        if (frame != null) {
            for (int i = 0; i < frame.length() && e.freezeFrame.size() < 30; i++) {
                JSONObject fo = frame.optJSONObject(i);
                if (fo == null) continue;
                JSONArray floc = fo.optJSONArray("location");
                Double fx = floc != null && floc.length() > 0 ? num(floc.opt(0)) : num(fo.opt("x"));
                Double fy = floc != null && floc.length() > 1 ? num(floc.opt(1)) : num(fo.opt("y"));
                if (fx == null || fy == null) continue;
                FreezePlayer f = new FreezePlayer();
                f.player = nameOf(fo, "player");
                f.position = nameOf(fo, "position");
                f.teammate = !fo.isNull("teammate") && fo.optBoolean("teammate", false);
                f.x = clamp(fx, PITCH_LENGTH).doubleValue();
                f.y = clamp(fy, PITCH_WIDTH).doubleValue();
                e.freezeFrame.add(f);
            }
        }
        return e;
    }

    /** Reads a {"name": ...} object or a plain string, whichever the file uses. */
    /** optString that never returns the literal "null" for a JSON-null field
     * (Android's optString does; the reference org.json does not). */
    static String optStringOrEmpty(JSONObject raw, String key) {
        if (raw == null || raw.isNull(key)) return "";
        String v = raw.optString(key, "");
        return v == null ? "" : v;
    }

    static String nameOf(JSONObject raw, String key) {
        if (raw == null || !raw.has(key)) return "";
        Object v = raw.opt(key);
        if (v instanceof String) return (String) v;
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            return o.isNull("name") ? "" : o.optString("name", "");
        }
        return "";
    }

    static Double num(Object v) {
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        return null;
    }

    static Double clamp(Double v, double max) {
        if (v == null) return null;
        return Math.min(max, Math.max(0.0, v.doubleValue()));
    }

    static double[] endLocation(JSONObject raw) {
        for (String key : new String[]{"pass", "shot", "carry"}) {
            JSONObject sub = raw.optJSONObject(key);
            if (sub == null) continue;
            JSONArray end = sub.optJSONArray("end_location");
            if (end != null && end.length() >= 2) {
                Double x = num(end.opt(0));
                Double y = num(end.opt(1));
                if (x != null && y != null) return new double[]{x.doubleValue(), y.doubleValue()};
            }
        }
        return null;
    }

    static String outcomeOf(JSONObject raw) {
        for (String key : new String[]{"pass", "shot", "duel", "dribble", "clearance",
                "interception", "goalkeeper", "foul_committed", "ball_recovery", "block",
                "miscontrol", "carry"}) {
            JSONObject sub = raw.optJSONObject(key);
            if (sub == null) continue;
            String outcome = nameOf(sub, "outcome");
            if (!outcome.isEmpty()) return outcome;
        }
        return raw.optString("outcome", "");
    }

    static boolean isCompletePass(Event e) {
        return e != null && "Pass".equals(e.type) && !INCOMPLETE_PASS_OUTCOMES.contains(e.outcome);
    }

    static boolean isGoal(Event e) {
        return e != null && "Shot".equals(e.type) && "Goal".equals(e.outcome);
    }

    /** Which third of the pitch an x coordinate sits in, from the attacking team's view. */
    static String third(Double x) {
        if (x == null) return "";
        if (x < 40.0) return "defensive";
        if (x < 80.0) return "middle";
        return "attacking";
    }

    /**
     * Coordinate rule — read before drawing. StatsBomb maps every event onto a 120 x 80 pitch
     * and flips coordinates so the team in possession always attacks toward x = 120. Both teams'
     * raw points therefore live in the same "attacking right" frame. To draw both teams on one
     * fixed pitch (home attacks right all match), flip the away team's points with this method
     * (x -> 120 - x, y -> 80 - y). Drawing raw coordinates for both teams puts one team in the
     * wrong half.
     */
    static double[] fixedPoint(Double x, Double y, boolean flip) {
        if (x == null || y == null) return new double[]{Double.NaN, Double.NaN};
        return flip
                ? new double[]{PITCH_LENGTH - x.doubleValue(), PITCH_WIDTH - y.doubleValue()}
                : new double[]{x.doubleValue(), y.doubleValue()};
    }

    static Event fixedEvent(Event e, boolean flip) {
        if (e == null) return null;
        Event out = new Event();
        out.id = e.id;
        out.index = e.index;
        out.period = e.period;
        out.minute = e.minute;
        out.second = e.second;
        out.timestamp = e.timestamp;
        out.type = e.type;
        out.team = e.team;
        out.player = e.player;
        out.recipient = e.recipient;
        out.replacement = e.replacement;
        out.position = e.position;
        out.playPattern = e.playPattern;
        double[] start = fixedPoint(e.x, e.y, flip);
        double[] end = fixedPoint(e.endX, e.endY, flip);
        out.x = Double.isNaN(start[0]) ? null : start[0];
        out.y = Double.isNaN(start[1]) ? null : start[1];
        out.endX = Double.isNaN(end[0]) ? null : end[0];
        out.endY = Double.isNaN(end[1]) ? null : end[1];
        out.outcome = e.outcome;
        out.xg = e.xg;
        out.bodyPart = e.bodyPart;
        out.passType = e.passType;
        out.passTechnique = e.passTechnique;
        out.passBodyPart = e.passBodyPart;
        out.keyPassId = e.keyPassId;
        return out;
    }

    /**
     * D-12 progressive definition (named, FBref/Wyscout-style): a COMPLETED
     * pass/carry starting outside the defensive 40% (x >= 48) that moves the
     * ball at least 10 yards closer to goal (distance to goal centre
     * (120,40), not raw dx), or into the penalty box from outside it.
     * Incomplete passes and deep build-up shuffles never count.
     */
    static boolean isProgressive(Double x, Double y, Double endX, Double endY,
            boolean complete) {
        if (!complete || x == null || y == null || endX == null || endY == null) return false;
        if (x.doubleValue() < 48.0) return false;
        // Forward only: a corner swung back from (120,0) to (105,40) is
        // nearer the goal point by distance but is not progression.
        if (endX.doubleValue() <= x.doubleValue()) return false;
        double before = Math.hypot(120.0 - x, 40.0 - y);
        double after = Math.hypot(120.0 - endX, 40.0 - endY);
        if (before - after >= 10.0) return true;
        boolean intoBox = endX.doubleValue() >= 102.0
                && endY.doubleValue() >= 18.0 && endY.doubleValue() <= 62.0
                && x.doubleValue() < 102.0;
        return intoBox;
    }

    static final String PROGRESSIVE_DEFINITION =
            "Progressive = completed pass/carry from outside the defensive 40% "
            + "moving at least 10 yards closer to goal (or into the box). "
            + "Incomplete passes never count.";

    /** Pass map: one point per pass, start -> end, with completion and progression. */
    static List<MapPoint> passMap(List<Event> events, String team) {
        List<MapPoint> out = new ArrayList<>();
        // K16: a null team must degrade to empty, not NPE on team.equals(e.team).
        if (events == null || team == null) return out;
        for (Event e : events) {
            if (e == null || !"Pass".equals(e.type) || !team.equals(e.team) || !e.hasLocation()) continue;
            MapPoint p = new MapPoint();
            p.x = e.x;
            p.y = e.y;
            p.endX = e.endX;
            p.endY = e.endY;
            p.minute = e.minute;
            p.second = e.second;
            p.period = e.period;
            p.player = e.player;
            p.outcome = e.outcome;
            p.complete = isCompletePass(e);
            p.forward = e.endX != null && e.endX > e.x;
            p.progressive = isProgressive(e.x, e.y, e.endX, e.endY, p.complete);
            out.add(p);
        }
        return out;
    }

    /** Shot map: one point per shot, with xG, outcome and goal flag. A goal is outcome "Goal". */
    static List<MapPoint> shotMap(List<Event> events, String team) {
        List<MapPoint> out = new ArrayList<>();
        // K16: a null team must degrade to empty, not NPE on team.equals(e.team).
        if (events == null || team == null) return out;
        for (Event e : events) {
            if (e == null || !"Shot".equals(e.type) || !team.equals(e.team) || !e.hasLocation()
                    || !Double.isFinite(e.x) || !Double.isFinite(e.y)) continue;
            MapPoint p = new MapPoint();
            p.x = e.x;
            p.y = e.y;
            p.endX = e.endX;
            p.endY = e.endY;
            p.minute = e.minute;
            p.second = e.second;
            p.period = e.period;
            p.player = e.player;
            p.outcome = e.outcome;
            // Missing/invalid provider xG maps to 0.0 (callers count it as
            // outside the xG range); NaN/infinite/out-of-[0,1] must never
            // poison a total or a drawn chance size.
            p.xg = e.xg != null && Double.isFinite(e.xg)
                    && e.xg >= 0.0 && e.xg <= 1.0 ? e.xg.doubleValue() : 0.0;
            p.bodyPart = e.bodyPart;
            p.goal = "Goal".equals(e.outcome);
            out.add(p);
        }
        return out;
    }

    /**
     * Heat zones: 6 x 4 grid, counts AND share of located events per cell
     * (D-27 density normalisation: read share, not raw count, across matches).
     */
    static List<HeatCell> heatZones(List<Event> events, String team) {
        List<HeatCell> grid = new ArrayList<>();
        double cellW = PITCH_LENGTH / HEAT_COLS;
        double cellH = PITCH_WIDTH / HEAT_ROWS;
        for (int row = 0; row < HEAT_ROWS; row++) {
            for (int col = 0; col < HEAT_COLS; col++) {
                HeatCell c = new HeatCell();
                c.col = col;
                c.row = row;
                c.x0 = col * cellW;
                c.y0 = row * cellH;
                c.x1 = (col + 1) * cellW;
                c.y1 = (row + 1) * cellH;
                grid.add(c);
            }
        }
        int located = 0;
        // K16 sibling: a null team must degrade to an all-zero grid, not NPE on team.equals(e.team).
        if (events != null && team != null) {
            for (Event e : events) {
                if (e == null || !team.equals(e.team) || !e.hasLocation()) continue;
                located++;
                int col = Math.min(HEAT_COLS - 1, (int) (e.x / cellW));
                int row = Math.min(HEAT_ROWS - 1, (int) (e.y / cellH));
                grid.get(row * HEAT_COLS + col).count++;
            }
        }
        for (HeatCell c : grid) c.share = located == 0 ? 0.0 : (double) c.count / located;
        return grid;
    }

    /** One readable line for a match: teams, score, competition, and sample size when trimmed. */
    static String label(Match m) {
        if (m == null) return "";
        String score = m.homeScore != null && m.awayScore != null
                ? " " + m.homeScore + "–" + m.awayScore : "";
        String comp = m.competition.isEmpty() ? "" : " · " + m.competition
                + (m.season.isEmpty() ? "" : " " + m.season)
                + (m.stage.isEmpty() ? "" : ", " + m.stage);
        String size = m.sample
                ? " · sample: " + m.events.size() + " of " + m.totalEvents + " events"
                : " · " + m.events.size() + " events";
        return m.homeTeam + score + " " + m.awayTeam + comp + size;
    }

    static String attribution(Match m) {
        String label = m != null && !m.homeTeam.isEmpty() && !m.awayTeam.isEmpty()
                ? m.homeTeam + " v " + m.awayTeam : "this match";
        return "Event data: " + SOURCE + " — " + label + ". Free open data, " + SOURCE_URL + ".";
    }
}

