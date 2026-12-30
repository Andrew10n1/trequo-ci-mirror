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
 * Video clips linked to a match. A clip belongs to a match by event identity, the same rule Match
 * Analysis Notes uses: the clip stores the identity of every event in the log it was saved against,
 * and it is shown again while the current log still shares any of those events. A new match starts
 * with no clips, so a clip can never appear against the wrong game.
 *
 * Additive key "match.clips.v1". The clip itself stays on this device: only its content URI is
 * recorded, and that URI permission is taken persistable so the link survives a relaunch.
 *
 * The library helpers ({@link #rename}, {@link #retime}, {@link #search}, {@link #inBand},
 * {@link #nearby}) are pure functions over the stored clips and the logged events, so the clip
 * list can be browsed, searched and tied back to the match data without touching the store.
 * The "added" field arrived 3 Dec 2026; older clips read back with 0 and sort last by newest.
 *
 * Tags arrived 4 Dec 2026 (audit fix #26): a clip carries the phase it shows, the event it is
 * tied to, and an in/out window inside the video, so clips can be collected by phase across
 * matches and opened at the moment that matters. The guided answer and self-mark arrived with
 * them (audit fix #5): the coach's answer to the clip's guided question and how many of the
 * challenge's four evaluate lines they saw. All six fields are additive and read back with
 * opt access, so clips written before them still parse.
 */
final class MatchClipStore {
    static final String KEY = "match.clips.v1";
    static final int MAX_CLIPS = 300;
    static final int MAX_LABEL = 80;
    /** Events logged this close to a clip's minute count as "near" it, for the clip detail view. */
    static final int NEARBY_WINDOW_MIN = 5;
    /** The phases a clip can be tagged with; "" means untagged. Same words ClipGuided uses. */
    static final String[] PHASES = {"in-possession", "out-of-possession", "attacking-transition",
            "defensive-transition", "set-piece"};
    static final int MAX_GUIDED_ANSWER = 500;

    static final class Clip {
        String id = "";
        String label = "";
        String uri = "";
        int minute;
        /** The daily session this clip belongs to (StudySession key, "yyyy-MM-dd"). */
        String session = "";
        /** Millis since epoch when the clip was saved; 0 for clips saved before 3 Dec 2026. */
        long createdAt;
        /** Identities of the events in the log this clip was saved against. */
        final Set<String> matchIds = new HashSet<>();
        /** The phase the clip shows (one of PHASES, or "" when untagged). */
        String phase = "";
        /** The logged event this clip is tied to, or "" when it is not tied to one. */
        String eventId = "";
        /** In/out window inside the video in milliseconds; 0 means "no window set". */
        long startMs;
        long endMs;
        /** The coach's answer to the clip's guided question. */
        String guidedAnswer = "";
        /** How many of the challenge's four evaluate lines the coach saw; -1 when not marked. */
        int selfMark = -1;
        /** The set-piece routine designed against this clip: delivery id, target, logic, verdict. */
        String routineDelivery = "";
        String routineTarget = "";
        String routineLogic = "";
        /** "keep", "change" or "drop" once judged against an outcome; "" when undecided. */
        String routineVerdict = "";
        String routineReason = "";
    }

    private final KeyValueStore store;

    MatchClipStore(KeyValueStore store) {
        this.store = store;
    }

    List<Clip> all() {
        return parse(store.get(KEY, ""));
    }

    int count() {
        return all().size();
    }

    /** Clips that belong to the match whose events carry these identities; empty for an unknown match. */
    List<Clip> forMatch(Set<String> currentIds) {
        List<Clip> out = new ArrayList<>();
        if (currentIds == null || currentIds.isEmpty()) return out;
        for (Clip c : all()) {
            for (String id : c.matchIds) {
                if (currentIds.contains(id)) {
                    out.add(c);
                    break;
                }
            }
        }
        return out;
    }

    /** Adds a clip; returns the stored clip, or null when there is nothing to store. */
    Clip add(String label, String uri, int minute, Set<String> matchIds) {
        return add(label, uri, minute, matchIds, "");
    }

    /**
     * Five-argument form, kept for both sides' callers: the redesign passes a daily session key
     * (StudySession key, always "yyyy-MM-dd"; StudyWorkbenchTest) and main passes the logged event a
     * clip illustrates (#19; MatchDataReportTest). A session key is exactly a calendar date and an
     * event id never is (MatchReviewEngine.eventId is hex; StatsBomb ids are "statsbomb:..."), so a
     * date-shaped value is the session and anything else the event. New callers should use the
     * six-argument form, which names both.
     */
    Clip add(String label, String uri, int minute, Set<String> matchIds, String sessionOrEventId) {
        String v = sessionOrEventId == null ? "" : sessionOrEventId;
        return isSessionKey(v) ? add(label, uri, minute, matchIds, v, "") : add(label, uri, minute, matchIds, "", v);
    }

    static boolean isSessionKey(String v) {
        return v != null && v.matches("\\d{4}-\\d{2}-\\d{2}");
    }

    /**
     * Adds a clip carrying its daily session and the logged event it illustrates; returns the stored clip,
     * or null when there is nothing to store. Merge of main 6085aac7 (eventId, createdAt) with the redesign's
     * session key: both sides had added a 5-argument String overload, so the union takes both values here.
     */
    Clip add(String label, String uri, int minute, Set<String> matchIds, String session, String eventId) {
        if (uri == null || uri.trim().isEmpty()) return null;
        // L3 (J11 class): never write over a corrupt blob. all() reads it as empty,
        // so adding here used to write that empty list back and wipe up to 300 clips.
        List<Clip> clips = parseStrict(store.get(KEY, ""));
        if (clips == null) {
            android.util.Log.w("TrequoClips", "Clip not saved: stored clips are unreadable, keeping the blob untouched");
            return null;
        }
        if (clips.size() >= MAX_CLIPS) return null;
        Clip clip = new Clip();
        clip.id = UUID.randomUUID().toString();
        clip.label = clean(label);
        clip.uri = uri.trim();
        clip.minute = Math.max(0, minute);
        clip.session = session == null ? "" : session;
        clip.eventId = eventId == null ? "" : eventId;
        clip.createdAt = System.currentTimeMillis();
        if (matchIds != null) clip.matchIds.addAll(matchIds);
        clips.add(clip);
        write(clips);
        return clip;
    }

    /** Renames a clip; false when no clip carries this id. A blank label clears the name (shown as "Untitled clip"). */
    boolean rename(String id, String label) {
        if (id == null) return false;
        List<Clip> clips = all();
        for (Clip c : clips) {
            if (id.equals(c.id)) {
                c.label = clean(label);
                write(clips);
                return true;
            }
        }
        return false;
    }

    /** Re-tags a clip to another match minute; false when no clip carries this id. */
    boolean retime(String id, int minute) {
        if (id == null) return false;
        List<Clip> clips = all();
        for (Clip c : clips) {
            if (id.equals(c.id)) {
                c.minute = Math.max(0, minute);
                write(clips);
                return true;
            }
        }
        return false;
    }

    /**
     * Tags a clip with a phase, an event identity and an in/out window; false when no clip
     * carries this id. An unknown phase is stored as untagged (""), and an end before the
     * start clears the window — a tag the screen cannot show is worse than no tag.
     * Refuses to write over a corrupt blob (same L3 rule as add/remove).
     */
    boolean updateTags(String id, String phase, String eventId, long startMs, long endMs) {
        if (id == null) return false;
        List<Clip> clips = parseStrict(store.get(KEY, ""));
        if (clips == null) {
            android.util.Log.w("TrequoClips", "Clip not tagged: stored clips are unreadable, keeping the blob untouched");
            return false;
        }
        for (Clip c : clips) {
            if (id.equals(c.id)) {
                c.phase = validPhase(phase);
                c.eventId = eventId == null ? "" : eventId.trim();
                c.startMs = Math.max(0, startMs);
                c.endMs = endMs > c.startMs ? endMs : 0;
                write(clips);
                return true;
            }
        }
        return false;
    }

    /** Stores the guided answer and self-mark for a clip; false when no clip carries this id. */
    boolean saveSelfMark(String id, String guidedAnswer, int selfMark) {
        if (id == null) return false;
        List<Clip> clips = parseStrict(store.get(KEY, ""));
        if (clips == null) {
            android.util.Log.w("TrequoClips", "Self-mark not saved: stored clips are unreadable, keeping the blob untouched");
            return false;
        }
        for (Clip c : clips) {
            if (id.equals(c.id)) {
                String answer = guidedAnswer == null ? "" : guidedAnswer.trim();
                c.guidedAnswer = answer.length() > MAX_GUIDED_ANSWER
                        ? answer.substring(0, MAX_GUIDED_ANSWER) : answer;
                c.selfMark = Math.max(-1, Math.min(4, selfMark));
                write(clips);
                return true;
            }
        }
        return false;
    }

    /**
     * Stores the set-piece routine designed against a clip (delivery, target, logic) and, once
     * judged, its verdict and reason; false when no clip carries this id. A delivery that is
     * not one of the four reads back as none, and a verdict that is not keep/change/drop
     * reads back as undecided — the store never keeps a routine it cannot show.
     * Refuses to write over a corrupt blob (same L3 rule as add/remove).
     */
    boolean updateRoutine(String id, String delivery, String target, String logic,
                          String verdict, String reason) {
        if (id == null) return false;
        List<Clip> clips = parseStrict(store.get(KEY, ""));
        if (clips == null) {
            android.util.Log.w("TrequoClips", "Routine not saved: stored clips are unreadable, keeping the blob untouched");
            return false;
        }
        for (Clip c : clips) {
            if (id.equals(c.id)) {
                c.routineDelivery = SetPieceRoutine.validDelivery(delivery) ? delivery : "";
                c.routineTarget = target == null ? "" : target.trim();
                c.routineLogic = logic == null ? "" : logic.trim();
                c.routineVerdict = SetPieceRoutine.validVerdict(verdict) ? verdict : "";
                c.routineReason = reason == null ? "" : reason.trim();
                write(clips);
                return true;
            }
        }
        return false;
    }

    /** A phase id the store recognises, or "" when it is not one of PHASES. */
    static String validPhase(String phase) {
        if (phase == null) return "";
        for (String p : PHASES) if (p.equals(phase)) return p;
        return "";
    }

    /** Clips tagged with one phase; "" is the untagged collection. */
    static List<Clip> inPhase(List<Clip> clips, String phase) {
        List<Clip> out = new ArrayList<>();
        if (clips == null) return out;
        String want = validPhase(phase);
        for (Clip c : clips) if (want.equals(validPhase(c.phase))) out.add(c);
        return out;
    }

    /**
     * Where playback should start for a clip: the in-point when one is set, otherwise the
     * tagged minute. 0 means "from the start". The player, not the store, decides whether
     * the position is reachable — a clip whose video is shorter than the in-point still
     * opens, at whatever the player can do with it.
     */
    static long openSeekMs(Clip c) {
        if (c == null) return 0;
        if (c.startMs > 0) return c.startMs;
        return c.minute > 0 ? c.minute * 60_000L : 0;
    }

    /** Clips whose label contains the query (case-insensitive); a blank query returns the list unchanged. */
    static List<Clip> search(List<Clip> clips, String query) {
        List<Clip> out = new ArrayList<>();
        if (clips == null) return out;
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.isEmpty()) {
            out.addAll(clips);
            return out;
        }
        for (Clip c : clips) if (c.label.toLowerCase(java.util.Locale.ROOT).contains(q)) out.add(c);
        return out;
    }

    /**
     * Clips in one fifteen-minute band (0 = 0–15, …, 5 = 75–90); band -1 is clips with no minute
     * tagged (minute 0). Clips past 90 sit in the last band, the same rule the data report uses.
     */
    static List<Clip> inBand(List<Clip> clips, int band) {
        List<Clip> out = new ArrayList<>();
        if (clips == null) return out;
        for (Clip c : clips) {
            int b = c.minute <= 0 ? -1 : Math.min(MatchDataReport.BANDS - 1, (c.minute - 1) / 15);
            if (b == band) out.add(c);
        }
        return out;
    }

    /** A copy of the list ordered by tagged minute, untagged (minute 0) first. */
    static List<Clip> sortedByMinute(List<Clip> clips) {
        List<Clip> out = new ArrayList<>();
        if (clips == null) return out;
        out.addAll(clips);
        java.util.Collections.sort(out, (x, y) -> Integer.compare(x.minute, y.minute));
        return out;
    }

    /** A copy of the list newest first; clips saved before the "added" field existed sort last. */
    static List<Clip> sortedNewest(List<Clip> clips) {
        List<Clip> out = new ArrayList<>();
        if (clips == null) return out;
        out.addAll(clips);
        java.util.Collections.sort(out, (x, y) -> Long.compare(y.createdAt, x.createdAt));
        return out;
    }

    /**
     * Logged events from this match within {@link #NEARBY_WINDOW_MIN} minutes of the clip's minute,
     * nearest first — the match data the clip shows. An untagged clip (minute 0) has no "near", so
     * the list is empty. Events without a logged minute are never near anything.
     */
    static List<MatchDataReport.Event> nearby(org.json.JSONArray events, int minute) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        if (events == null || minute <= 0) return out;
        for (MatchDataReport.Event e : eventsOf(events)) {
            if (e.minute <= 0) continue;
            if (Math.abs(e.minute - minute) <= NEARBY_WINDOW_MIN) out.add(e);
        }
        final int at = minute;
        java.util.Collections.sort(out, (x, y) -> {
            int d = Integer.compare(Math.abs(x.minute - at), Math.abs(y.minute - at));
            return d != 0 ? d : Integer.compare(x.minute, y.minute);
        });
        return out;
    }

    private static List<MatchDataReport.Event> eventsOf(org.json.JSONArray events) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        for (int i = 0; i < events.length(); i++) {
            org.json.JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            out.add(new MatchDataReport.Event(o.optString("type"), o.optString("team"), o.optString("zone"), o.optInt("minute", 0)));
        }
        return out;
    }

    void remove(String id) {
        if (id == null) return;
        // L3: same refuse-on-corrupt rule as add() — a remove over a corrupt blob
        // would write back an empty list and wipe every clip.
        List<Clip> clips = parseStrict(store.get(KEY, ""));
        if (clips == null) {
            android.util.Log.w("TrequoClips", "Clip not removed: stored clips are unreadable, keeping the blob untouched");
            return;
        }
        for (int i = clips.size() - 1; i >= 0; i--) {
            if (id.equals(clips.get(i).id)) clips.remove(i);
        }
        write(clips);
    }

    private void write(List<Clip> clips) {
        try {
            JSONArray out = new JSONArray();
            for (Clip c : clips) {
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("label", c.label);
                o.put("uri", c.uri);
                o.put("minute", c.minute);
                o.put("session", c.session);
                o.put("added", c.createdAt);
                o.put("phase", c.phase);
                o.put("event", c.eventId);
                o.put("startMs", c.startMs);
                o.put("endMs", c.endMs);
                o.put("answer", c.guidedAnswer);
                o.put("selfMark", c.selfMark);
                o.put("routineDelivery", c.routineDelivery);
                o.put("routineTarget", c.routineTarget);
                o.put("routineLogic", c.routineLogic);
                o.put("routineVerdict", c.routineVerdict);
                o.put("routineReason", c.routineReason);
                JSONArray ids = new JSONArray();
                for (String id : c.matchIds) ids.put(id);
                o.put("match", ids);
                out.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("clips", out);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoClips", "Clip list not saved");
        }
    }

    /** Lenient read: anything unreadable is an empty list. Writers use parseStrict. */
    static List<Clip> parse(String raw) {
        List<Clip> p = parseStrict(raw);
        return p == null ? new ArrayList<>() : p;
    }

    /** Strict parse (L3, J11 class): null when the stored blob is present but unreadable,
     * so a caller about to overwrite it can refuse instead of wiping it. An absent or
     * blank blob parses as an empty list, never null — there is nothing to lose. */
    static List<Clip> parseStrict(String raw) {
        List<Clip> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("clips");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Clip c = new Clip();
                c.id = o.optString("id", "");
                c.uri = o.optString("uri", "");
                if (c.id.isEmpty() || c.uri.isEmpty()) continue;
                c.label = clean(o.optString("label", ""));
                c.minute = Math.max(0, o.optInt("minute", 0));
                c.session = o.optString("session", "");
                c.createdAt = Math.max(0, o.optLong("added", 0));
                c.phase = validPhase(o.optString("phase", ""));
                c.eventId = o.optString("event", "");
                c.startMs = Math.max(0, o.optLong("startMs", 0));
                c.endMs = Math.max(0, o.optLong("endMs", 0));
                if (c.endMs <= c.startMs) c.endMs = 0;
                c.guidedAnswer = o.optString("answer", "");
                c.selfMark = Math.max(-1, Math.min(4, o.optInt("selfMark", -1)));
                c.routineDelivery = SetPieceRoutine.validDelivery(o.optString("routineDelivery", "")) ? o.optString("routineDelivery", "") : "";
                c.routineTarget = o.optString("routineTarget", "");
                c.routineLogic = o.optString("routineLogic", "");
                c.routineVerdict = SetPieceRoutine.validVerdict(o.optString("routineVerdict", "")) ? o.optString("routineVerdict", "") : "";
                c.routineReason = o.optString("routineReason", "");
                JSONArray ids = o.optJSONArray("match");
                for (int j = 0; ids != null && j < ids.length(); j++) {
                    String id = ids.optString(j, "");
                    if (!id.isEmpty()) c.matchIds.add(id);
                }
                out.add(c);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    /** The clip whose tagged minute is nearest to the given minute, or null when none is saved. */
    Clip nearestTo(int minute) {
        Clip best = null;
        int bestGap = Integer.MAX_VALUE;
        for (Clip c : all()) {
            int gap = Math.abs(c.minute - minute);
            if (gap < bestGap) {
                bestGap = gap;
                best = c;
            }
        }
        return best;
    }

    /** "0:00"-style clock for a minute mark, plus the label, for a single readable line. */
    static String line(Clip c) {
        return line(c, AnalysisConfidence.german());
    }

    /** German-flag clip line; the stored label and clock are unchanged. */
    static String line(Clip c, boolean german) {
        String where = c.minute <= 0
                ? MatchLabReportCopy.copy(german, MatchLabReportCopy.C_CLIP_START) : clock(c.minute);
        String name = c.label.isEmpty()
                ? MatchLabReportCopy.copy(german, MatchLabReportCopy.C_CLIP_UNTITLED) : c.label;
        return name + " \u00b7 " + where;
    }

    static String clock(int minute) {
        int m = Math.max(0, minute);
        return m + ":00";
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_LABEL ? trimmed.substring(0, MAX_LABEL) : trimmed;
    }
}
