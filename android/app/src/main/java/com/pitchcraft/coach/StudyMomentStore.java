package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Moments the coach logs by tapping the pitch on the study board: what they saw, where they
 * saw it, and when. A moment is the coach's own note, not data — it sits on the same board as
 * the real events (or the real France–Croatia data) as a magnetic disc, so the comparison is
 * visible: your eye against the record.
 *
 * A moment belongs to a match by event identity, the same rule clips use: it stores the
 * identity of every event in the log it was saved against (or the study story's id), and it is
 * shown again while the current log still shares any of those events. A new match starts with
 * no moments. Additive key "match.moments.v1"; nothing already stored is touched.
 */
final class StudyMomentStore {
    static final String KEY = "match.moments.v1";
    static final int MAX_MOMENTS = 300;
    static final int MAX_NOTE = 140;

    static final class Moment {
        String id = "";
        String type = "";
        String team = "us";
        int minute;
        /** Board position 0..1, x from our goal to theirs, y across the board. */
        double x;
        double y;
        String note = "";
        /** The daily session this moment belongs to (StudySession key, "yyyy-MM-dd"). */
        String session = "";
        /** Identities of the events in the log this moment was saved against. */
        final Set<String> matchIds = new HashSet<>();
    }

    private final KeyValueStore store;

    StudyMomentStore(KeyValueStore store) {
        this.store = store;
    }

    List<Moment> all() {
        return parse(store.get(KEY, ""));
    }

    int count() {
        return all().size();
    }

    /** Moments that belong to the match whose events carry these identities; empty for unknown. */
    List<Moment> forMatch(Set<String> currentIds) {
        List<Moment> out = new ArrayList<>();
        if (currentIds == null || currentIds.isEmpty()) return out;
        for (Moment m : all()) {
            for (String id : m.matchIds) {
                if (currentIds.contains(id)) {
                    out.add(m);
                    break;
                }
            }
        }
        return out;
    }

    /** Adds a moment; returns the stored moment, or null when there is nothing to store. */
    Moment add(String type, String team, int minute, double x, double y, String note, Set<String> matchIds) {
        return add(type, team, minute, x, y, note, matchIds, "");
    }

    /** Adds a moment carrying the daily session it belongs to. */
    Moment add(String type, String team, int minute, double x, double y, String note,
               Set<String> matchIds, String session) {
        if (type == null || type.trim().isEmpty()) return null;
        // L1 (J11 class): never write over a corrupt blob. all() reads it as empty,
        // so adding here used to write that empty list back and wipe up to 300 moments.
        List<Moment> moments = parseStrict(store.get(KEY, ""));
        if (moments == null) {
            android.util.Log.w("TrequoMoments", "Moment not saved: stored moments are unreadable, keeping the blob untouched");
            return null;
        }
        if (moments.size() >= MAX_MOMENTS) return null;
        Moment m = new Moment();
        m.id = UUID.randomUUID().toString();
        m.type = type.trim();
        m.team = "them".equals(team) ? "them" : "us";
        m.minute = Math.max(0, minute);
        m.x = finite01(x);
        m.y = finite01(y);
        m.note = clean(note);
        m.session = session == null ? "" : session;
        if (matchIds != null) m.matchIds.addAll(matchIds);
        moments.add(m);
        write(moments);
        return m;
    }

    void remove(String id) {
        if (id == null) return;
        // L1: same refuse-on-corrupt rule as add() — a remove over a corrupt blob
        // would write back an empty list and wipe every moment.
        List<Moment> moments = parseStrict(store.get(KEY, ""));
        if (moments == null) {
            android.util.Log.w("TrequoMoments", "Moment not removed: stored moments are unreadable, keeping the blob untouched");
            return;
        }
        for (int i = moments.size() - 1; i >= 0; i--) {
            if (id.equals(moments.get(i).id)) moments.remove(i);
        }
        write(moments);
    }

    private void write(List<Moment> moments) {
        try {
            JSONArray out = new JSONArray();
            for (Moment m : moments) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("type", m.type);
                o.put("team", m.team);
                o.put("minute", m.minute);
                o.put("x", m.x);
                o.put("y", m.y);
                o.put("note", m.note);
                o.put("session", m.session);
                JSONArray ids = new JSONArray();
                for (String id : m.matchIds) ids.put(id);
                o.put("match", ids);
                out.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("moments", out);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoMoments", "Moment list not saved");
        }
    }

    /** Lenient read: anything unreadable is an empty list. Writers use parseStrict. */
    static List<Moment> parse(String raw) {
        List<Moment> p = parseStrict(raw);
        return p == null ? new ArrayList<>() : p;
    }

    /** Strict parse (L1, J11 class): null when the stored blob is present but unreadable,
     * so a caller about to overwrite it can refuse instead of wiping it. An absent or
     * blank blob parses as an empty list, never null — there is nothing to lose. */
    static List<Moment> parseStrict(String raw) {
        List<Moment> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("moments");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Moment m = new Moment();
                m.id = o.optString("id", "");
                m.type = o.optString("type", "");
                if (m.id.isEmpty() || m.type.isEmpty()) continue;
                m.team = o.optString("team", "us");
                m.minute = Math.max(0, o.optInt("minute", 0));
                m.x = finite01(o.optDouble("x", 0.5));
                m.y = finite01(o.optDouble("y", 0.5));
                m.note = clean(o.optString("note", ""));
                m.session = o.optString("session", "");
                JSONArray ids = o.optJSONArray("match");
                for (int j = 0; ids != null && j < ids.length(); j++) {
                    String id = ids.optString(j, "");
                    if (!id.isEmpty()) m.matchIds.add(id);
                }
                out.add(m);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    /** Board position 0..1; a non-finite stored or tapped value falls back to the
     * board centre (0.5) — Math.min/max pass NaN through, so the clamp alone
     * cannot do this (L2). */
    private static double finite01(double v) {
        if (!Double.isFinite(v)) return 0.5;
        return Math.max(0, Math.min(1, v));
    }

    /** "12' · Press won · your note" for one readable line. */
    static String line(Moment m) {
        String where = m.minute <= 0 ? "No minute" : m.minute + "'";
        String name = m.type.isEmpty() ? "Moment" : m.type;
        return m.note.isEmpty() ? name + " · " + where : name + " · " + where + " · " + m.note;
    }

    /** Third the tap falls in: 0 defensive, 1 middle, 2 attacking. */
    static int thirdOf(double x) {
        if (x < 1.0 / 3) return 0;
        if (x < 2.0 / 3) return 1;
        return 2;
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_NOTE ? trimmed.substring(0, MAX_NOTE) : trimmed;
    }
}
