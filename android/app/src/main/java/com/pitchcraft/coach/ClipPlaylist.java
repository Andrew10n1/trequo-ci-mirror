package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Named, ordered clip lists for a study match (state-of-the-art review, P2 "ClipPlaylist";
 * 6 Dec 2026).
 *
 * <p>A playlist is the learner's own teaching sequence, not a highlight reel: each clip has a
 * start/end, a label and one purpose line. The seed builds a first list from the event types
 * actually present in the stored StatsBomb match, in match order — goals, chances, set pieces,
 * pressures and recoveries that lead to a shot within 20 seconds. Nothing is seeded from a
 * type the data does not contain, and no purpose line claims an analysis the event does not
 * support; purposes are viewing instructions.
 *
 * <p>Stored per match under {@code trequo.clips.v1.<matchId>}. Malformed payloads read as an
 * empty list and a failed write returns false.
 */
final class ClipPlaylist {

    static final String KEY_PREFIX = "trequo.clips.v1.";
    static final int MAX_CLIPS = 40;
    static final long BEFORE_MS = 8_000L;
    static final long AFTER_MS = 6_000L;
    static final long TRANSITION_WINDOW_MS = 20_000L;

    static final String KIND_GOAL = "goal";
    static final String KIND_CHANCE = "chance";
    static final String KIND_SET_PIECE = "set piece";
    static final String KIND_PRESS = "press";
    static final String KIND_TRANSITION = "transition";

    static final class Clip {
        long startMs;
        long endMs;
        String label = "";
        String purpose = "";
        String eventId = "";
        String kind = "";
        int minute;

        JSONObject toJson() throws Exception {
            return new JSONObject()
                    .put("start", startMs)
                    .put("end", endMs)
                    .put("label", label)
                    .put("purpose", purpose)
                    .put("event", eventId)
                    .put("kind", kind)
                    .put("minute", minute);
        }

        static Clip fromJson(JSONObject o) {
            if (o == null) return null;
            Clip c = new Clip();
            c.startMs = Math.max(0, o.optLong("start"));
            c.endMs = Math.max(c.startMs + 1, o.optLong("end"));
            c.label = o.optString("label", "");
            c.purpose = o.optString("purpose", "");
            c.eventId = o.optString("event", "");
            c.kind = o.optString("kind", "");
            c.minute = o.optInt("minute", 0);
            return c.label.isEmpty() ? null : c;
        }
    }

    private ClipPlaylist() {
    }

    static String storeKey(long matchId) {
        return KEY_PREFIX + matchId;
    }

    static long eventMs(StatsBombStore.Event e) {
        if (e == null) return 0;
        return Math.max(0, e.minute * 60_000L + e.second * 1_000L);
    }

    /**
     * One seeded list from the match's own events. Types absent from the data produce no clip.
     * The limit is applied after ordering by match time, so the first {@code limit} moments of
     * the match are kept rather than an arbitrary subset.
     */
    static List<Clip> seed(StatsBombStore.Match match, int limit) {
        List<Clip> out = new ArrayList<>();
        if (match == null || match.events.isEmpty() || limit <= 0) return out;
        int cap = Math.min(limit, MAX_CLIPS);
        Set<String> seenKinds = new HashSet<>();
        for (int i = 0; i < match.events.size() && out.size() < cap; i++) {
            StatsBombStore.Event e = match.events.get(i);
            if (e == null) continue;
            long t = eventMs(e);
            String kind = null;
            String label = null;
            String purpose = null;
            if ("Shot".equals(e.type)) {
                if ("Goal".equals(e.outcome)) {
                    kind = KIND_GOAL;
                    label = "Goal \u00b7 " + e.team + " " + e.minute + "'";
                    purpose = "Watch the passage before the finish. Name who created the space and who had to cover it.";
                } else if (isSetPiece(e)) {
                    kind = KIND_SET_PIECE;
                    label = "Set piece \u00b7 " + e.team + " " + e.minute + "'";
                    purpose = "Freeze before the delivery. Mark the runs, the blockers and where the second ball lands.";
                } else if (!seenKinds.contains(KIND_CHANCE)) {
                    kind = KIND_CHANCE;
                    label = "Chance \u00b7 " + e.team + " " + e.minute + "'";
                    purpose = "Watch the entry pass and the runner. What made the chance possible?";
                }
            } else if ("Pressure".equals(e.type) && !seenKinds.contains(KIND_PRESS)) {
                kind = KIND_PRESS;
                label = "Press \u00b7 " + e.team + " " + e.minute + "'";
                purpose = "Watch the trigger: the pass, touch or body shape that started the press.";
            } else if ("Ball Recovery".equals(e.type) && !seenKinds.contains(KIND_TRANSITION)
                    && shotSoonAfter(match, e, i)) {
                kind = KIND_TRANSITION;
                label = "Transition \u00b7 " + e.team + " " + e.minute + "'";
                purpose = "Watch the first three seconds after the recovery. Who breaks the line, who rest-defends?";
            }
            if (kind == null || out.size() >= cap) continue;
            // Only one seeded clip per kind keeps the first list a teaching sequence, not a dump.
            if (seenKinds.contains(kind)) continue;
            seenKinds.add(kind);
            Clip c = new Clip();
            c.kind = kind;
            c.startMs = Math.max(0, t - BEFORE_MS);
            c.endMs = t + AFTER_MS;
            c.label = label;
            c.purpose = purpose;
            c.eventId = e.id == null ? "" : e.id;
            c.minute = e.minute;
            out.add(c);
        }
        return out;
    }

    private static boolean isSetPiece(StatsBombStore.Event e) {
        String p = e.playPattern == null ? "" : e.playPattern.toLowerCase(java.util.Locale.ROOT);
        return p.contains("corner") || p.contains("free kick") || p.contains("throw")
                || p.contains("penalty");
    }

    private static boolean shotSoonAfter(StatsBombStore.Match match, StatsBombStore.Event recovery, int index) {
        long t = eventMs(recovery);
        for (int j = index + 1; j < match.events.size(); j++) {
            StatsBombStore.Event next = match.events.get(j);
            if (next == null) continue;
            if (eventMs(next) - t > TRANSITION_WINDOW_MS) return false;
            if ("Shot".equals(next.type) && recovery.team.equals(next.team)) return true;
        }
        return false;
    }

    /** JSON for the stored list: {@code {name, purpose, clips:[...]}}. */
    /** Shareable teaching sequence as plain text (no video leaves the app). */
    static String shareText(String name, List<Clip> clips, boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Clip-Liste: " : "Clip playlist: ")
                .append(name == null || name.isEmpty() ? "—" : name).append("\n");
        if (clips != null) {
            for (Clip clip : clips) {
                sb.append(clip.minute).append("'  ").append(clip.label)
                        .append(" — ").append(clip.purpose).append("\n");
            }
        }
        sb.append(german
                ? "Zeitpunkte und Zweck aus deinen eigenen Markierungen; kein Video enthalten.\n"
                : "Timestamps and purposes from your own tags; no video included.\n");
        return sb.toString();
    }

    static JSONObject toJson(String name, String purpose, List<Clip> clips) {
        JSONArray arr = new JSONArray();
        if (clips != null) {
            for (int i = 0; i < clips.size() && i < MAX_CLIPS; i++) {
                Clip c = clips.get(i);
                if (c == null) continue;
                try {
                    arr.put(c.toJson());
                } catch (Exception ignored) {
                    // A clip that cannot be written is dropped, not written as a blank.
                }
            }
        }
        try {
            return new JSONObject()
                    .put("name", name == null || name.trim().isEmpty() ? "Clips" : name.trim())
                    .put("purpose", purpose == null ? "" : purpose.trim())
                    .put("clips", arr);
        } catch (Exception ignored) {
            return new JSONObject();
        }
    }

    static List<Clip> parseClips(JSONObject root) {
        List<Clip> out = new ArrayList<>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("clips");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < MAX_CLIPS; i++) {
            Clip c = Clip.fromJson(arr.optJSONObject(i));
            if (c != null) out.add(c);
        }
        return out;
    }

    static List<Clip> load(KeyValueStore store, long matchId) {
        if (store == null) return new ArrayList<>();
        try {
            return parseClips(new JSONObject(store.get(storeKey(matchId), "{}")));
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    static String loadName(KeyValueStore store, long matchId) {
        if (store == null) return "Clips";
        try {
            String name = new JSONObject(store.get(storeKey(matchId), "{}")).optString("name", "");
            return name.isEmpty() ? "Clips" : name;
        } catch (Exception ignored) {
            return "Clips";
        }
    }

    /** One tap through the match: minute and kind, the way a match sheet reads. */
    static String chipLabel(Clip c) {
        if (c == null) return "";
        String kind = c.kind == null || c.kind.trim().isEmpty() ? "clip" : c.kind.trim();
        String cap = Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
        return c.minute + "\u2032 " + cap;
    }

    /** The spoken form, so the chip is usable without reading the abbreviation. */
    static String spokenLabel(Clip c) {
        if (c == null) return "";
        String kind = c.kind == null || c.kind.trim().isEmpty() ? "clip" : c.kind.trim();
        String what = c.label == null || c.label.trim().isEmpty() ? "" : ", " + c.label.trim();
        return "Clip: " + kind + " in minute " + c.minute + what;
    }

    /**
     * Stores a first list seeded from the match when the learner has none yet. Returns the
     * clips now stored (existing ones are never overwritten by the seed).
     */
    static List<Clip> seedIfEmpty(KeyValueStore store, StatsBombStore.Match match, int limit) {
        List<Clip> existing = load(store, match == null ? 0 : match.id);
        if (!existing.isEmpty() || store == null || match == null) return existing;
        List<Clip> seeded = seed(match, limit);
        if (seeded.isEmpty()) return seeded;
        try {
            store.put(storeKey(match.id), toJson("First clips", "Seeded from this match's events, in match order.", seeded).toString());
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return seeded;
    }

    static boolean save(KeyValueStore store, long matchId, String name, String purpose, List<Clip> clips) {
        if (store == null || matchId <= 0) return false;
        try {
            store.put(storeKey(matchId), toJson(name, purpose, clips).toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
