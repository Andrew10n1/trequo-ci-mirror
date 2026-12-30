package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The coach's own drills: validated, saved under the additive key {@code drills.custom.v1}, and
 * registered into {@link DrillLibraryData#DRILLS} so the library, search, session blocks and
 * diagrams treat them like any other drill. Custom ids start with {@code my-}; they never replace
 * a library drill and carry no source or lesson links, because none exists. Pure logic plus org.json.
 */
final class CustomDrillStore {
    static final String KEY = "drills.custom.v1";
    static final String ID_PREFIX = "my-";
    static final String SOURCE = "Your own drill";
    static final int MAX_DRILLS = 60;
    static final int MAX_POINTS = 6;
    static final int MAX_ENTITIES = 40;

    private CustomDrillStore() {
    }

    /** What the editor holds before saving. */
    static final class Draft {
        String id = "";
        String name = "";
        String cat = "Possession";
        String level = "beg";
        int minutes = 12;
        int players = 8;
        String why = "";
        final List<String> points = new ArrayList<>();
        final List<String> entities = new ArrayList<>();

        static Draft from(DrillLibraryData.Drill d) {
            Draft draft = new Draft();
            draft.id = d.id;
            draft.name = d.name;
            draft.cat = d.cat;
            draft.level = d.level;
            draft.minutes = d.dur;
            draft.players = d.players;
            draft.why = d.why;
            draft.points.addAll(d.points);
            draft.entities.addAll(d.entities);
            return draft;
        }
    }

    /** Null when the draft can be saved, otherwise the one thing to fix, in plain words. */
    static String problem(Draft d) {
        if (d == null) return "Nothing to save.";
        if (d.name.trim().isEmpty()) return "Give the drill a name.";
        if (d.name.trim().length() > 60) return "Keep the name under 60 characters.";
        if (!DrillLibraryData.CATS.contains(d.cat) || "All".equals(d.cat)) return "Choose a category.";
        if (!"beg".equals(d.level) && !"int".equals(d.level) && !"adv".equals(d.level)) return "Choose a level.";
        if (d.minutes < 1 || d.minutes > 120) return "Duration must be between 1 and 120 minutes.";
        if (d.players < 1 || d.players > 30) return "Players must be between 1 and 30.";
        if (d.why.trim().isEmpty()) return "Say in a sentence what the drill is for.";
        int points = 0;
        for (String p : d.points) {
            if (p.trim().isEmpty()) continue;
            if (p.trim().length() > 140) return "Keep each coaching point under 140 characters.";
            points++;
        }
        if (points == 0) return "Add at least one coaching point.";
        if (points > MAX_POINTS) return "Use at most " + MAX_POINTS + " coaching points.";
        if (d.entities.size() > MAX_ENTITIES) return "The diagram has too many markers.";
        for (String e : d.entities) if (!validEntity(e)) return "A diagram marker is not valid.";
        return null;
    }

    /** Only static player, ball and cone markers are drawn by the editor: "type|team|num|x,y|". */
    static boolean validEntity(String raw) {
        if (raw == null) return false;
        String[] f = raw.split("\\|", -1);
        if (f.length < 4) return false;
        if (!"player".equals(f[0]) && !"ball".equals(f[0]) && !"cone".equals(f[0])) return false;
        String[] xy = f[3].split(",");
        if (xy.length != 2) return false;
        try {
            float x = Float.parseFloat(xy[0]), y = Float.parseFloat(xy[1]);
            return x >= 0 && x <= 100 && y >= 0 && y <= 64;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static DrillLibraryData.Drill toDrill(Draft d) {
        List<String> points = new ArrayList<>();
        for (String p : d.points) if (!p.trim().isEmpty()) points.add(p.trim());
        return new DrillLibraryData.Drill(d.id, d.name.trim(), d.cat, d.level, d.minutes, d.players, d.why.trim(), SOURCE,
                points.toArray(new String[0]), null, 4f, d.entities.toArray(new String[0]));
    }

    private static JSONArray read(KeyValueStore kv) {
        try {
            return new JSONArray(kv.get(KEY, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** Saved drills, oldest first. Unreadable entries are skipped, never thrown. */
    static List<DrillLibraryData.Drill> load(KeyValueStore kv) {
        List<DrillLibraryData.Drill> out = new ArrayList<>();
        JSONArray all = read(kv);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            Draft d = new Draft();
            d.id = o.optString("id");
            d.name = o.optString("name");
            d.cat = o.optString("cat");
            d.level = o.optString("level");
            d.minutes = o.optInt("minutes");
            d.players = o.optInt("players");
            d.why = o.optString("why");
            JSONArray pts = o.optJSONArray("points"), ents = o.optJSONArray("entities");
            if (pts != null) for (int j = 0; j < pts.length(); j++) d.points.add(pts.optString(j));
            if (ents != null) for (int j = 0; j < ents.length(); j++) d.entities.add(ents.optString(j));
            if (d.id.startsWith(ID_PREFIX) && problem(d) == null) out.add(toDrill(d));
        }
        return out;
    }

    /**
     * Saves a new drill (empty id) or replaces the one with that id. Returns the saved id, or null with
     * {@code problemOut[0]} set when the draft is invalid or the shelf is full.
     */
    static String save(KeyValueStore kv, Draft d, String[] problemOut) {
        String problem = problem(d);
        JSONArray all = read(kv);
        boolean replacing = d != null && d.id.startsWith(ID_PREFIX);
        if (problem == null && !replacing && all.length() >= MAX_DRILLS) problem = "You can keep up to " + MAX_DRILLS + " own drills. Delete one first.";
        if (problem != null) {
            if (problemOut != null && problemOut.length > 0) problemOut[0] = problem;
            return null;
        }
        String id = replacing ? d.id : ID_PREFIX + Long.toString(System.currentTimeMillis(), 36) + all.length();
        try {
            JSONObject o = new JSONObject().put("id", id).put("name", d.name.trim()).put("cat", d.cat).put("level", d.level)
                    .put("minutes", d.minutes).put("players", d.players).put("why", d.why.trim());
            JSONArray pts = new JSONArray();
            for (String p : d.points) if (!p.trim().isEmpty()) pts.put(p.trim());
            o.put("points", pts).put("entities", new JSONArray(d.entities));
            int at = -1;
            for (int i = 0; i < all.length(); i++) {
                JSONObject e = all.optJSONObject(i);
                if (e != null && id.equals(e.optString("id"))) at = i;
            }
            if (at >= 0) all.put(at, o); else all.put(o);
            kv.put(KEY, all.toString());
        } catch (JSONException e) {
            if (problemOut != null && problemOut.length > 0) problemOut[0] = "Could not save the drill.";
            return null;
        }
        DrillLibraryData.DRILLS.remove(id);
        DrillLibraryData.DRILLS.put(id, toDrill(withId(d, id)));
        return id;
    }

    private static Draft withId(Draft d, String id) {
        d.id = id;
        return d;
    }

    static boolean delete(KeyValueStore kv, String id) {
        JSONArray all = read(kv);
        JSONArray kept = new JSONArray();
        boolean found = false;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) { found = true; continue; }
            kept.put(all.opt(i));
        }
        if (found) {
            kv.put(KEY, kept.toString());
            DrillLibraryData.DRILLS.remove(id);
        }
        return found;
    }

    /** Puts every saved drill into the library map. Safe to call more than once. */
    static void registerAll(KeyValueStore kv) {
        for (DrillLibraryData.Drill d : load(kv)) DrillLibraryData.DRILLS.put(d.id, d);
    }
}
