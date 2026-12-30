package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Set-piece design studio (transform lane 7b, P3-7, 11 Dec 2026): design a routine
 * against a real defensive setup taken from a canonical match, then keep, change
 * or drop it — with the reason written down each time, so the log shows why a
 * routine lived or died.
 *
 * Conversion data is never invented: it comes from
 * {@link StatsBombAnalysis#setPieceGroups} over a stored StatsBomb match's event
 * stream, and is shown only when that stored data exists. A design whose match
 * has no stored events yet shows no conversion at all — "no data yet" is the
 * honest state, not a zero. Every conversion line carries its source (match,
 * date, refresh state) via {@link #sourceLine}.
 *
 * Storage: additive key "setpiece.studio.v1", device only. Corrupt blobs are
 * never overwritten (J11 class, same rule as MatchClipStore/MatchHistoryStore).
 */
final class SetPieceStudio {
    static final String KEY = "setpiece.studio.v1";
    static final int MAX_DESIGNS = 50;
    static final int MAX_TEXT = 200;

    static final String ROUTINE_CORNER = "CORNER";
    static final String ROUTINE_FREE_KICK = "FREE_KICK";
    static final String ROUTINE_PENALTY = "PENALTY";
    static final String ROUTINE_THROW_IN = "THROW_IN";
    static final String[] ROUTINES = {ROUTINE_CORNER, ROUTINE_FREE_KICK, ROUTINE_PENALTY, ROUTINE_THROW_IN};

    static String routineLabel(String routine) {
        if (ROUTINE_CORNER.equals(routine)) return "Corner";
        if (ROUTINE_FREE_KICK.equals(routine)) return "Free kick";
        if (ROUTINE_PENALTY.equals(routine)) return "Penalty";
        if (ROUTINE_THROW_IN.equals(routine)) return "Throw-in";
        return "";
    }

    static final String DECISION_KEEP = "KEEP";
    static final String DECISION_CHANGE = "CHANGE";
    static final String DECISION_DROP = "DROP";

    static String decisionLabel(String decision) {
        if (DECISION_KEEP.equals(decision)) return "Keep";
        if (DECISION_CHANGE.equals(decision)) return "Change";
        if (DECISION_DROP.equals(decision)) return "Drop";
        return "";
    }

    static final class DecisionEntry {
        long at;
        String decision = "";
        String reason = "";
    }

    static final class Design {
        String id = "";
        String name = "";
        String routine = ROUTINE_CORNER;
        String delivery = "";
        String targetZone = "";
        /** Canonical match id whose defensive setup this is designed against; 0 = none yet. */
        long againstMatchId;
        /** Latest decision: "" (undecided), KEEP, CHANGE or DROP. */
        String decision = "";
        final List<DecisionEntry> log = new ArrayList<>();
        long createdAt;
        long updatedAt;
    }

    /** One verified conversion line: a play pattern and what it produced in the stored match. */
    static final class Conversion {
        final String pattern;
        final int events;
        final int shots;
        final double xg;
        final int goals;

        Conversion(String pattern, int events, int shots, double xg, int goals) {
            this.pattern = pattern;
            this.events = events;
            this.shots = shots;
            this.xg = xg;
            this.goals = goals;
        }

        /** "1 of 4 shots" — or "—" when there were no shots: no shots means no conversion to report. */
        String rate() {
            if (shots <= 0) return "—";
            return goals + " of " + shots + " shots";
        }

        String reading() {
            return pattern + " — " + events + (events == 1 ? " event, " : " events, ")
                    + shots + (shots == 1 ? " shot, " : " shots, ")
                    + String.format(Locale.ROOT, "%.2f", xg) + " xG, "
                    + goals + (goals == 1 ? " goal." : " goals.");
        }
    }

    private final KeyValueStore store;

    SetPieceStudio(KeyValueStore store) {
        this.store = store;
    }

    List<Design> all() {
        List<Design> d = parseStrict(store.get(KEY, ""));
        return d == null ? new ArrayList<Design>() : d;
    }

    Design byId(String id) {
        if (id == null) return null;
        for (Design d : all()) if (id.equals(d.id)) return d;
        return null;
    }

    /** Saves a design (new or updated by id). Null when the design is empty or the blob is unreadable. */
    Design save(Design design) {
        if (design == null || design.name == null || design.name.trim().isEmpty()) return null;
        List<Design> list = parseStrict(store.get(KEY, ""));
        if (list == null) {
            android.util.Log.w("TrequoSetPiece", "Design not saved: stored designs are unreadable, keeping the blob untouched");
            return null;
        }
        design.name = clean(design.name);
        design.delivery = clean(design.delivery);
        design.targetZone = clean(design.targetZone);
        if (routineLabel(design.routine).isEmpty()) design.routine = ROUTINE_CORNER;
        if (design.id == null || design.id.isEmpty()) {
            design.id = design.createdAt + "-" + Math.abs(design.name.toLowerCase(Locale.ROOT).hashCode());
        }
        if (design.createdAt == 0) design.createdAt = System.currentTimeMillis();
        design.updatedAt = System.currentTimeMillis();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (design.id.equals(list.get(i).id)) {
                list.set(i, design);
                replaced = true;
            }
        }
        if (!replaced) {
            list.add(design);
            while (list.size() > MAX_DESIGNS) list.remove(0);
        }
        return write(list) ? design : null;
    }

    /**
     * Records a keep / change / drop decision with its reason, appended to the
     * design's log. The reason is the coach's own words; an empty reason is stored
     * as "" rather than invented. Returns the updated design, or null when the
     * decision is unknown or the design does not exist.
     */
    Design decide(String id, String decision, String reason, long at) {
        if (decisionLabel(decision).isEmpty()) return null;
        Design design = byId(id);
        if (design == null) return null;
        DecisionEntry entry = new DecisionEntry();
        entry.at = at;
        entry.decision = decision;
        entry.reason = reason == null ? "" : reason.trim();
        if (entry.reason.length() > MAX_TEXT) entry.reason = entry.reason.substring(0, MAX_TEXT);
        design.log.add(entry);
        design.decision = decision;
        design.updatedAt = at;
        return save(design);
    }

    void delete(String id) {
        if (id == null) return;
        List<Design> list = parseStrict(store.get(KEY, ""));
        if (list == null) return;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (id.equals(list.get(i).id)) list.remove(i);
        }
        write(list);
    }

    /**
     * Verified conversion for one team in a stored match, from
     * {@link StatsBombAnalysis#setPieceGroups}. Empty when the match is null, has
     * no events, or produced no set-piece groups — the caller shows "no data yet"
     * instead of a zero.
     */
    static List<Conversion> conversionsFor(StatsBombStore.Match match, String team) {
        List<Conversion> out = new ArrayList<>();
        if (match == null || team == null || match.events.isEmpty()) return out;
        for (StatsBombAnalysis.SetPieceGroup g : StatsBombAnalysis.setPieceGroups(match.events, team)) {
            out.add(new Conversion(g.pattern, g.events, g.shots, g.xg, g.goals));
        }
        return out;
    }

    /** The source line for a conversion table: match, date, and whether the data was ever refreshed. */
    static String sourceLine(StatsBombStore.Match match) {
        if (match == null) return "";
        String date = match.date == null || match.date.isEmpty() ? "" : " · " + match.date;
        String refreshed = match.refreshedAtMs > 0
                ? " · refreshed " + DatasetColophon.formatIsoDate(
                        new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(new java.util.Date(match.refreshedAtMs)))
                : " · bundled sample, never refreshed";
        return StatsBombStore.SOURCE + " · " + match.homeTeam + " v " + match.awayTeam + date + refreshed;
    }

    private boolean write(List<Design> list) {
        try {
            JSONArray out = new JSONArray();
            for (Design d : list) out.put(toJson(d));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("designs", out);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            android.util.Log.w("TrequoSetPiece", "Set-piece designs not saved");
            return false;
        }
    }

    private static JSONObject toJson(Design d) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", d.id);
        o.put("name", d.name);
        o.put("routine", d.routine);
        o.put("delivery", d.delivery);
        o.put("targetZone", d.targetZone);
        o.put("againstMatchId", d.againstMatchId);
        o.put("decision", d.decision);
        JSONArray log = new JSONArray();
        for (DecisionEntry e : d.log) {
            JSONObject eo = new JSONObject();
            eo.put("at", e.at);
            eo.put("decision", e.decision);
            eo.put("reason", e.reason);
            log.put(eo);
        }
        o.put("log", log);
        o.put("createdAt", d.createdAt);
        o.put("updatedAt", d.updatedAt);
        return o;
    }

    static List<Design> parse(String raw) {
        List<Design> d = parseStrict(raw);
        return d == null ? new ArrayList<Design>() : d;
    }

    /** Strict parse (J11 class): null when the stored blob is present but unreadable. */
    static List<Design> parseStrict(String raw) {
        List<Design> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("designs");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Design d = new Design();
                d.id = str(o, "id");
                d.name = str(o, "name");
                d.routine = str(o, "routine");
                d.delivery = str(o, "delivery");
                d.targetZone = str(o, "targetZone");
                d.againstMatchId = o.optLong("againstMatchId", 0);
                d.decision = str(o, "decision");
                JSONArray log = o.optJSONArray("log");
                if (log != null) {
                    for (int j = 0; j < log.length(); j++) {
                        JSONObject eo = log.optJSONObject(j);
                        if (eo == null) continue;
                        DecisionEntry e = new DecisionEntry();
                        e.at = eo.optLong("at", 0);
                        e.decision = str(eo, "decision");
                        e.reason = str(eo, "reason");
                        if (!e.decision.isEmpty()) d.log.add(e);
                    }
                }
                d.createdAt = o.optLong("createdAt", 0);
                d.updatedAt = o.optLong("updatedAt", 0);
                if (!d.name.isEmpty()) out.add(d);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    /** JSON-null-safe string read (same rule as CanonicalLibrary: isNull agrees on both runtimes). */
    static String str(JSONObject o, String key) {
        return o.isNull(key) ? "" : o.optString(key, "");
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_TEXT ? trimmed.substring(0, MAX_TEXT) : trimmed;
    }
}
