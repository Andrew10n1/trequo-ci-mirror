package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Live matchday tagging (state-of-art lane B, 22 Dec 2026): the pitch-side
 * one-tap surface the pro tools (Hudl Sportscode / Coach Logic class) are
 * built around and Trequo lacked — the existing tagger codes a match watched
 * in a provider app against a typed timecode; this codes the coach's OWN
 * match live, against a running match clock.
 *
 * <p>One current match, persisted on every mutation (key
 * {@code livematchday.v1.current}) so rotation and process death lose
 * nothing: the clock is stored as accumulated playing time plus the
 * wall-clock instant it last started, so a killed app reopens with the
 * clock where the match actually is. Finished matches archive to
 * {@code livematchday.v1.history} (cap {@link #MAX_HISTORY}). Corrupt blobs
 * are never overwritten (same rule as {@link MatchWeek} /
 * {@link MatchHistoryStore}): writers refuse and leave the blob untouched.
 * This deliberately does NOT write into {@code match.history.v1}: that
 * history carries provider xG and pitch zones, and padding it with zeros
 * from a hand-tagged match would invent data.
 *
 * <p>Honesty: every number here is a count of the coach's own taps. No xG,
 * no possession, no invented events. Players are aliases only, validated by
 * {@link PlayerDevelopmentLogic#checkAlias} (initials / "Player 7", never
 * full names — same safeguarding rule as the player file; the alias roster
 * in that file lives in its own private prefs, so starters are entered here
 * per match and minutes are derived only from entered starters + tagged
 * substitutions). Pure logic + JSON; all clock methods take {@code nowMs}
 * so the state machine is JVM-testable without sleeping.
 */
final class LiveMatchday {
    static final String KEY_CURRENT = "livematchday.v1.current";
    static final String KEY_HISTORY = "livematchday.v1.history";
    static final String KEY_ARCHIVE = "livematchday.v1.archive";
    static final int MAX_HISTORY = 100;
    static final int MAX_ARCHIVE = 400;
    static final int MAX_EVENTS = 600;
    static final int MAX_TEXT = 80;
    static final int MAX_STARTERS = 18;
    /** Sanity cap: a clock left running overnight freezes here, never wraps. */
    static final long MAX_ELAPSED_MS = 200L * 60_000L;

    static final String PHASE_PRE = "pre";
    static final String PHASE_H1 = "h1";
    static final String PHASE_HT = "ht";
    static final String PHASE_H2 = "h2";
    static final String PHASE_FT = "ft";

    static final String TEAM_US = "us";
    static final String TEAM_THEM = "them";

    static final String[] EVENT_TYPES =
            {"goal", "chance", "shot", "turnover", "setpiece", "sub"};

    static boolean isEventType(String type) {
        for (String t : EVENT_TYPES) if (t.equals(type)) return true;
        return false;
    }

    /** One tagged event. minuteLabel is frozen at tap time ("23'", "45+2'"). */
    static final class Event {
        String type = "";
        String team = TEAM_US;
        int half = 1;
        long elapsedSec;
        String minuteLabel = "";
        String playerOff = "";   // sub only, alias, "us" only
        String playerOn = "";    // sub only, alias, "us" only
        String zone = "";        // pitch location, e.g. "final third · left" (optional)
    }

    /** The current (or just-finished) match. */
    static final class Match {
        String id = "";
        String opponent = "";
        int halfLengthMin = 45;          // youth halves are shorter; coach sets it
        String phase = PHASE_PRE;
        boolean running;
        long accumulatedMs;              // playing time banked before last start
        long runningSinceMs;             // wall clock when the clock last started
        long h1EndMs = -1;               // accumulatedMs when half-time was called
        long createdAt;
        long finishedAt;
        String selectedTeam = TEAM_US;   // persisted so rotation keeps the toggle
        final List<String> starters = new ArrayList<>();  // aliases, optional
        String formation = "";  // coach-entered shape, e.g. 4-3-3 (F-18)
        final List<Event> events = new ArrayList<>();

        /** Playing time at {@code nowMs}; frozen unless running. Capped, never negative. */
        long elapsedMs(long nowMs) {
            long e = accumulatedMs;
            if (running && runningSinceMs > 0) e += Math.max(0, nowMs - runningSinceMs);
            return Math.max(0, Math.min(MAX_ELAPSED_MS, e));
        }

        int half() { return PHASE_H2.equals(phase) || PHASE_FT.equals(phase) ? 2 : 1; }

        boolean live() { return PHASE_H1.equals(phase) || PHASE_H2.equals(phase); }

        /**
         * Display minute at {@code nowMs}: "1'" at kick-off, stoppage as
         * "45+2'" past the half length, second half offset by the half
         * length (not by however long the first half actually ran).
         */
        String minuteLabel(long nowMs) {
            long e = elapsedMs(nowMs);
            if (half() == 1) return label(e, halfLengthMin, 0);
            long h2Ms = h1EndMs >= 0 ? Math.max(0, e - h1EndMs) : e;
            return label(h2Ms, halfLengthMin, halfLengthMin);
        }

        private static String label(long inHalfMs, int halfLengthMin, int baseMin) {
            long minute = inHalfMs / 60_000L;              // completed minutes in this half
            if (minute < halfLengthMin) return (baseMin + minute + 1) + "'";
            return (baseMin + halfLengthMin) + "+" + (minute - halfLengthMin + 1) + "'";
        }

        /** mm:ss playing clock for the big pitch-side readout. */
        String clockLabel(long nowMs) {
            long sec = elapsedMs(nowMs) / 1000L;
            return String.format(Locale.ROOT, "%02d:%02d", sec / 60, sec % 60);
        }

        // ---- clock state machine (each returns false when the move is illegal) ----

        boolean kickOff(long nowMs) {
            if (!PHASE_PRE.equals(phase)) return false;
            phase = PHASE_H1;
            startClock(nowMs);
            return true;
        }

        boolean pause(long nowMs) {
            if (!live() || !running) return false;
            accumulatedMs = elapsedMs(nowMs);
            running = false;
            runningSinceMs = 0;
            return true;
        }

        boolean resume(long nowMs) {
            if (!live() || running) return false;
            startClock(nowMs);
            return true;
        }

        boolean halfTime(long nowMs) {
            if (!PHASE_H1.equals(phase)) return false;
            accumulatedMs = elapsedMs(nowMs);
            h1EndMs = accumulatedMs;
            running = false;
            runningSinceMs = 0;
            phase = PHASE_HT;
            return true;
        }

        boolean secondHalf(long nowMs) {
            if (!PHASE_HT.equals(phase)) return false;
            phase = PHASE_H2;
            startClock(nowMs);
            return true;
        }

        boolean fullTime(long nowMs) {
            if (!PHASE_H2.equals(phase) && !PHASE_HT.equals(phase)) return false;
            if (PHASE_HT.equals(phase)) {          // abandoned at half-time: still honest
                if (h1EndMs < 0) h1EndMs = accumulatedMs;
            } else {
                accumulatedMs = elapsedMs(nowMs);
            }
            running = false;
            runningSinceMs = 0;
            phase = PHASE_FT;
            finishedAt = nowMs;
            return true;
        }

        private void startClock(long nowMs) {
            running = true;
            runningSinceMs = nowMs;
        }

        // ---- tagging ----

        /**
         * Tag one event at the current clock. Returns the event, or null when
         * not live / unknown type or team / event cap reached. Sub aliases
         * are kept only for "us" (the opponent's are not the coach's to store).
         */
        Event tag(String type, String team, String playerOff, String playerOn, long nowMs) {
            return tag(type, team, playerOff, playerOn, "", nowMs);
        }

        Event tag(String type, String team, String playerOff, String playerOn, String zone, long nowMs) {
            if (!live() || !isEventType(type)) return null;
            if (!TEAM_US.equals(team) && !TEAM_THEM.equals(team)) return null;
            if (events.size() >= MAX_EVENTS) return null;
            Event e = new Event();
            e.type = type;
            e.team = team;
            e.half = half();
            e.elapsedSec = elapsedMs(nowMs) / 1000L;
            e.minuteLabel = minuteLabel(nowMs);
            if ("sub".equals(type) && TEAM_US.equals(team)) {
                e.playerOff = clean(playerOff);
                e.playerOn = clean(playerOn);
            }
            e.zone = clean(zone);
            events.add(e);
            return e;
        }

        /** Remove the last tagged event (the fat-finger fix). Null when none. */
        Event undo() {
            return events.isEmpty() ? null : events.remove(events.size() - 1);
        }

        int count(String type, String team) {
            int n = 0;
            for (Event e : events) if (e.type.equals(type) && e.team.equals(team)) n++;
            return n;
        }

        int goals(String team) { return count("goal", team); }

        /** Shots including goals, as every scoresheet counts them. */
        int shots(String team) { return count("shot", team) + count("goal", team); }

        List<Event> chances() {
            List<Event> out = new ArrayList<>();
            for (Event e : events) if ("chance".equals(e.type) || "goal".equals(e.type)) out.add(e);
            return out;
        }

        /**
         * Minutes per alias at {@code nowMs}, from entered starters (on from
         * 0') and tagged "us" substitutions only. A player subbed off and
         * back on (youth rolling subs) accumulates both spells. Aliases
         * never entered and never subbed on do not appear — no invented
         * minutes. Rounded to whole minutes played.
         */
        Map<String, Integer> minutesPerPlayer(long nowMs) {
            Map<String, Long> onSinceSec = new LinkedHashMap<>();
            Map<String, Long> playedSec = new LinkedHashMap<>();
            for (String s : starters) onSinceSec.put(s, 0L);
            for (Event e : events) {
                if (!"sub".equals(e.type) || !TEAM_US.equals(e.team)) continue;
                if (!e.playerOff.isEmpty() && onSinceSec.containsKey(e.playerOff)) {
                    long played = playedSec.containsKey(e.playerOff) ? playedSec.get(e.playerOff) : 0L;
                    playedSec.put(e.playerOff,
                            played + Math.max(0, e.elapsedSec - onSinceSec.remove(e.playerOff)));
                }
                if (!e.playerOn.isEmpty() && !onSinceSec.containsKey(e.playerOn)) {
                    onSinceSec.put(e.playerOn, e.elapsedSec);
                    if (!playedSec.containsKey(e.playerOn)) playedSec.put(e.playerOn, 0L);
                }
            }
            long endSec = elapsedMs(nowMs) / 1000L;
            for (Map.Entry<String, Long> en : onSinceSec.entrySet()) {
                long played = playedSec.containsKey(en.getKey()) ? playedSec.get(en.getKey()) : 0L;
                playedSec.put(en.getKey(), played + Math.max(0, endSec - en.getValue()));
            }
            Map<String, Integer> out = new LinkedHashMap<>();
            for (Map.Entry<String, Long> en : playedSec.entrySet()) {
                out.put(en.getKey(), (int) Math.round(en.getValue() / 60.0));
            }
            return out;
        }

        /** Guided next step for the current phase. Never a dead end. */
        String nextStep(boolean german) {
            switch (phase) {
                case PHASE_PRE:
                    return german
                            ? "Nächster Schritt: Gegner und Halbzeitlänge prüfen, Startelf-Kürzel "
                                    + "eintragen (optional), dann Anpfiff tippen."
                            : "Next step: check the opponent and half length, add starter "
                                    + "aliases (optional), then tap kick-off.";
                case PHASE_H1:
                case PHASE_H2:
                    return german
                            ? "Tippe Ereignisse, wenn sie passieren — Team wählen, ein Tipp, "
                                    + "Minute wird automatisch gestempelt. Fehlgriff? Rückgängig."
                            : "Tap events as they happen — pick the team, one tap, the minute "
                                    + "is stamped for you. Fat finger? Undo.";
                case PHASE_HT:
                    return german
                            ? "Halbzeit: " + goals(TEAM_US) + ":" + goals(TEAM_THEM) + ", Chancen "
                                    + count("chance", TEAM_US) + ":" + count("chance", TEAM_THEM)
                                    + ". Eine Anpassung wählen, dann zweite Halbzeit starten."
                            : "Half-time: " + goals(TEAM_US) + "-" + goals(TEAM_THEM) + ", chances "
                                    + count("chance", TEAM_US) + "-" + count("chance", TEAM_THEM)
                                    + ". Pick one adjustment, then start the second half.";
                default: {   // full time: review the chances while they are fresh
                    StringBuilder mins = new StringBuilder();
                    for (Event e : chances()) {
                        if (TEAM_US.equals(e.team)) {
                            if (mins.length() > 0) mins.append(", ");
                            mins.append(e.minuteLabel);
                        }
                    }
                    String list = mins.length() == 0
                            ? (german ? "keine eigenen Chancen markiert" : "no chances of ours tagged")
                            : mins.toString();
                    return german
                            ? "Abpfiff " + goals(TEAM_US) + ":" + goals(TEAM_THEM)
                                    + ". Nächster Schritt: Chancen prüfen (" + list
                                    + ") — was hat sie erzeugt, was hat sie verhindert? "
                                    + "Dann MD+1 in der Spielwoche eintragen."
                            : "Full time " + goals(TEAM_US) + "-" + goals(TEAM_THEM)
                                    + ". Next step: review the chances (" + list
                                    + ") — what created them, what stopped them? "
                                    + "Then log MD+1 in Match week.";
                }
            }
        }
    }

    // ---- store ----

    private final KeyValueStore store;

    LiveMatchday(KeyValueStore store) { this.store = store; }

    /** The stored current match, or null when none / unreadable (blob untouched). */
    Match current() {
        String raw = store.get(KEY_CURRENT, "");
        if (raw == null || raw.trim().isEmpty()) return null;
        return parseMatch(raw);
    }

    boolean currentUnreadable() {
        String raw = store.get(KEY_CURRENT, "");
        return raw != null && !raw.trim().isEmpty() && parseMatch(raw) == null;
    }

    /**
     * Persist the current match after every mutation. False when the stored
     * blob is unreadable (left untouched) or the write fails.
     */
    boolean saveCurrent(Match match) {
        if (match == null) return false;
        if (currentUnreadable()) return false;
        match.opponent = clean(match.opponent);
        match.halfLengthMin = clamp(match.halfLengthMin, 5, 60);
        if (match.id == null || match.id.isEmpty()) {
            if (match.createdAt == 0) match.createdAt = System.currentTimeMillis();
            match.id = match.createdAt + "-live";
        }
        try {
            store.put(KEY_CURRENT, toJson(match).toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Discard the current match (coach confirmed). History is untouched. */
    void clearCurrent() {
        store.put(KEY_CURRENT, "");
    }

    List<Match> history() {
        List<Match> h = parseHistoryStrict(store.get(KEY_HISTORY, ""));
        return h == null ? new ArrayList<Match>() : h;
    }

    /**
     * Archive a finished match and clear it as current. Null when the match
     * is not at full time or either stored blob is unreadable (both left
     * untouched, current match not cleared).
     */
    Match archive(Match match) {
        if (match == null || !PHASE_FT.equals(match.phase)) return null;
        if (currentUnreadable()) return null;
        List<Match> list = parseHistoryStrict(store.get(KEY_HISTORY, ""));
        if (list == null) return null;
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (match.id != null && match.id.equals(list.get(i).id)) {
                list.set(i, match);
                replaced = true;
            }
        }
        if (!replaced) {
            list.add(match);
            if (list.size() > MAX_HISTORY) {
                List<Match> archived = parseHistoryStrict(store.get(KEY_ARCHIVE, ""));
                if (archived == null || !CoachingHandoffs.archiveCanHold(
                        archived.size(),
                        CoachingHandoffs.overflowOf(list.size(), MAX_HISTORY),
                        MAX_ARCHIVE)) return null;
                CoachingHandoffs.archiveOverflow(list, MAX_HISTORY, archived);
                try {
                    JSONArray a = new JSONArray();
                    for (Match m : archived) a.put(toJson(m));
                    store.put(KEY_ARCHIVE, a.toString());
                } catch (Exception e) {
                    return null;
                }
            }
        }
        try {
            JSONArray arr = new JSONArray();
            for (Match m : list) arr.put(toJson(m));
            store.put(KEY_HISTORY, arr.toString());
        } catch (Exception e) {
            return null;
        }
        clearCurrent();
        return match;
    }

    List<Match> archivedMatches() {
        List<Match> a = parseHistoryStrict(store.get(KEY_ARCHIVE, ""));
        return a == null ? new ArrayList<Match>() : a;
    }

    int archivedCount() { return archivedMatches().size(); }

    /** Restore an archived match into history (F-04); refuses when full. */
    boolean restoreArchived(String id) {
        if (id == null) return false;
        List<Match> history = parseHistoryStrict(store.get(KEY_HISTORY, ""));
        List<Match> archived = parseHistoryStrict(store.get(KEY_ARCHIVE, ""));
        if (history == null || archived == null || history.size() >= MAX_HISTORY) return false;
        for (int i = 0; i < archived.size(); i++) {
            if (id.equals(archived.get(i).id)) {
                history.add(archived.remove(i));
                return writeMatches(KEY_HISTORY, history)
                        && writeMatches(KEY_ARCHIVE, archived);
            }
        }
        return false;
    }

    boolean deleteArchived(String id) {
        return deleteFrom(KEY_ARCHIVE, id);
    }

    boolean deleteHistory(String id) {
        return deleteFrom(KEY_HISTORY, id);
    }

    private boolean deleteFrom(String key, String id) {
        if (id == null) return false;
        List<Match> list = parseHistoryStrict(store.get(key, ""));
        if (list == null) return false;
        boolean removed = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (id.equals(list.get(i).id)) { list.remove(i); removed = true; }
        }
        return removed && writeMatches(key, list);
    }

    private boolean writeMatches(String key, List<Match> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Match m : list) arr.put(toJson(m));
            store.put(key, arr.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- JSON ----

    private static JSONObject toJson(Match m) throws Exception {
        JSONObject o = new JSONObject()
                .put("id", m.id).put("opponent", m.opponent)
                .put("halfLengthMin", m.halfLengthMin).put("phase", m.phase)
                .put("running", m.running).put("accumulatedMs", m.accumulatedMs)
                .put("runningSinceMs", m.runningSinceMs).put("h1EndMs", m.h1EndMs)
                .put("createdAt", m.createdAt).put("finishedAt", m.finishedAt)
                .put("selectedTeam", m.selectedTeam).put("formation", m.formation);
        JSONArray starters = new JSONArray();
        for (String s : m.starters) starters.put(s);
        o.put("starters", starters);
        JSONArray events = new JSONArray();
        for (Event e : m.events) {
            events.put(new JSONObject().put("type", e.type).put("team", e.team)
                    .put("half", e.half).put("elapsedSec", e.elapsedSec)
                    .put("minuteLabel", e.minuteLabel)
                    .put("playerOff", e.playerOff).put("playerOn", e.playerOn).put("zone", e.zone));
        }
        o.put("events", events);
        return o;
    }

    /** Null on corrupt blob (caller must not overwrite). */
    static Match parseMatch(String raw) {
        try {
            return fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    /** Null on corrupt blob; empty list when nothing stored. */
    static List<Match> parseHistoryStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            List<Match> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                Match m = fromJson(arr.getJSONObject(i));
                if (m == null) return null;
                out.add(m);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static Match fromJson(JSONObject o) {
        Match m = new Match();
        m.id = o.optString("id", "");
        m.opponent = o.optString("opponent", "");
        m.halfLengthMin = clamp(o.optInt("halfLengthMin", 45), 5, 60);
        m.phase = o.optString("phase", PHASE_PRE);
        if (!PHASE_PRE.equals(m.phase) && !PHASE_H1.equals(m.phase)
                && !PHASE_HT.equals(m.phase) && !PHASE_H2.equals(m.phase)
                && !PHASE_FT.equals(m.phase)) return null;
        m.running = o.optBoolean("running", false) && m.live();
        m.accumulatedMs = clampLong(o.optLong("accumulatedMs", 0), 0, MAX_ELAPSED_MS);
        m.runningSinceMs = Math.max(0, o.optLong("runningSinceMs", 0));
        m.h1EndMs = o.optLong("h1EndMs", -1);
        m.createdAt = o.optLong("createdAt", 0);
        m.finishedAt = o.optLong("finishedAt", 0);
        m.selectedTeam = TEAM_THEM.equals(o.optString("selectedTeam", TEAM_US))
                ? TEAM_THEM : TEAM_US;
        m.formation = clean(o.optString("formation", ""));
        JSONArray starters = o.optJSONArray("starters");
        if (starters != null) {
            for (int i = 0; i < starters.length() && m.starters.size() < MAX_STARTERS; i++) {
                String s = clean(starters.optString(i, ""));
                if (!s.isEmpty() && !m.starters.contains(s)) m.starters.add(s);
            }
        }
        JSONArray events = o.optJSONArray("events");
        if (events == null) return null;
        for (int i = 0; i < events.length() && m.events.size() < MAX_EVENTS; i++) {
            JSONObject eo = events.optJSONObject(i);
            if (eo == null || !isEventType(eo.optString("type", ""))) return null;
            Event e = new Event();
            e.type = eo.optString("type", "");
            e.team = TEAM_THEM.equals(eo.optString("team", TEAM_US)) ? TEAM_THEM : TEAM_US;
            e.half = clamp(eo.optInt("half", 1), 1, 2);
            e.elapsedSec = Math.max(0, eo.optLong("elapsedSec", 0));
            e.minuteLabel = clean(eo.optString("minuteLabel", ""));
            e.playerOff = clean(eo.optString("playerOff", ""));
            e.playerOn = clean(eo.optString("playerOn", ""));
            e.zone = clean(eo.optString("zone", ""));
            m.events.add(e);
        }
        return m;
    }

    /** Parse the starters field: comma/newline separated aliases, deduped, capped. */
    static List<String> parseStarters(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String part : raw.split("[,\\n;]+")) {
            String s = clean(part);
            if (!s.isEmpty() && !out.contains(s) && out.size() < MAX_STARTERS) out.add(s);
        }
        return out;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static long clampLong(long v, long lo, long hi) { return Math.max(lo, Math.min(hi, v)); }

    private static String clean(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t;
    }
}
