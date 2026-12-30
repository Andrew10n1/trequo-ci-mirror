package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Visual study log: what the user saw in a pro match, logged by tapping the pitch and the
 * video timeline — not by filling in a form. One entry per tap.
 *
 * <p>Storage follows the MatchClipStore pattern: one JSON string under one additive key
 * ({@value #KEY}) in the KeyValueStore, fail-soft parse (a corrupt value reads as an empty
 * log, never a crash), UUID ids, capped counts. Entries are stored per study match: every
 * entry carries its study match id, and {@link #forMatch} returns only that match's entries,
 * so a log can never appear against the wrong game. This is a different concern from
 * MatchClipStore, which ties LOCAL clips (content URIs) to the local match log — this store
 * holds no URIs and no local footage, only the study match id, the YouTube video id and the
 * moment the user tapped.</p>
 *
 * <h2>Read shape for the video+data lane (the overlay consumer)</h2>
 * <p>Call {@link #forMatch(String)} with the study match id. It returns entries sorted by
 * video time (unknown time last), each entry carrying everything an overlay needs:</p>
 * <ul>
 *   <li>Pitch marker: {@code x}, {@code y} (0..1 inside the 105:68 pitch, see StudyLogTap),
 *       {@code colour} (fill), {@code symbol} (letter drawn inside the marker).</li>
 *   <li>Timeline marker: {@code videoMs} (milliseconds into the YouTube video; -1 means the
 *       time was never captured — draw it without a timeline position, never at 0), {@code colour},
 *       {@code symbol}.</li>
 *   <li>Tap a marker to seek: {@link #seekMs(Entry)} gives the seek target in ms, or -1 when
 *       there is nothing to seek to. {@code matchMinute} (1-based, 0 = unknown) is the label,
 *       not the seek key — YouTube seeks by video time, not by match minute.</li>
 * </ul>
 * <p>The "current study match" ({@link #setCurrent} / {@link #current}) is the seam the
 * StatsBomb-import and YouTube-player lanes write: whichever lane lets the user pick a pro
 * match to study stores it here (id, title, YouTube video id, kick-off offset), and the
 * study-log screen reads it. Until a lane writes it, the screen shows an honest empty state.</p>
 */
final class StudyLogStore {
    // 4 Dec 2026: this key used to be shared with StudyResources' learner log
    // (LOG_KEY, same string "study.log.v1"), which writes a different shape — an
    // array [{resourceId, step, at, text}] where this store writes an object
    // {"v":1,"entries":[...]}. Each side's J11 refuse-to-save then fired on the
    // other's valid data, so one log blocked the other from saving at all.
    // StudyResources moved to "study.resources.log.v1"; this store keeps the old
    // key, and any resource-shaped array still sitting under it is moved out by
    // shape (ensureMigrated / StudyResources.migrateLegacyLog) before any read
    // or write, so neither log loses data and both can save.
    static final String KEY = "study.log.v1";
    static final String CURRENT_KEY = "study.current.v1";
    static final int MAX_ENTRIES = 500;
    static final int MAX_LABEL = 40;

    /** A pro match being studied: the StatsBomb match id (or the YouTube video id when the lane has no StatsBomb id yet). */
    static final class StudyMatch {
        String id = "";
        String title = "";
        String youtubeVideoId = "";
        /** Milliseconds into the video where kick-off happens (0 when the video starts at kick-off). */
        long kickoffOffsetMs;

        StudyMatch() {}

        StudyMatch(String id, String title, String youtubeVideoId, long kickoffOffsetMs) {
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.youtubeVideoId = youtubeVideoId == null ? "" : youtubeVideoId;
            this.kickoffOffsetMs = Math.max(0, kickoffOffsetMs);
        }
    }

    static final class Entry {
        String id = "";
        String matchId = "";
        String youtubeVideoId = "";
        String typeId = "";
        /** Type name snapshotted at log time, so the entry still reads if the type is later renamed. */
        String typeName = "";
        int colour;
        String symbol = "";
        /** Pitch position, 0..1 along the length (0 = left goal) and across the width (0 = top touchline). */
        float x;
        float y;
        /** Milliseconds into the YouTube video; -1 when no video clock was connected when logged. */
        long videoMs = -1;
        /** 1-based match minute; 0 = unknown / before kick-off. */
        int matchMinute;
        /** Optional one-short-note label; empty when the user wrote nothing. */
        String label = "";
        long createdAtMs;
    }

    private final KeyValueStore store;

    StudyLogStore(KeyValueStore store) {
        this.store = store;
    }

    List<Entry> all() {
        ensureMigrated();
        return parse(store.get(KEY, ""));
    }

    /** Moves a resource log stranded under this key to its own key (see KEY). */
    private void ensureMigrated() {
        StudyResources.migrateLegacyLog(store);
    }

    int count() {
        return all().size();
    }

    /**
     * THE overlay read shape: this match's entries, sorted by video time (unknown time last),
     * then by creation time. Empty for an unknown match id.
     */
    List<Entry> forMatch(String matchId) {
        List<Entry> out = new ArrayList<>();
        if (matchId == null || matchId.isEmpty()) return out;
        for (Entry e : all()) {
            if (matchId.equals(e.matchId)) out.add(e);
        }
        Collections.sort(out, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                long av = a.videoMs < 0 ? Long.MAX_VALUE : a.videoMs;
                long bv = b.videoMs < 0 ? Long.MAX_VALUE : b.videoMs;
                if (av != bv) return av < bv ? -1 : 1;
                return a.createdAtMs < b.createdAtMs ? -1 : (a.createdAtMs > b.createdAtMs ? 1 : 0);
            }
        });
        return out;
    }

    /** Seek target for a tapped marker, in video milliseconds; -1 when the entry has no captured time. */
    static long seekMs(Entry e) {
        return e == null ? -1 : Math.max(-1, e.videoMs);
    }

    /** One readable line for a list row: "63' · Pressing trigger · 12:34". No invented time: unknown shows "--:--". */
    static String line(Entry e) {
        String minute = e.matchMinute <= 0 ? "—'" : e.matchMinute + "'";
        String name = e.typeName.isEmpty() ? "Logged moment" : e.typeName;
        String when = StudyLogTap.clockLabel(e.videoMs);
        String line = minute + " · " + name + " · " + when;
        return e.label.isEmpty() ? line : line + " · " + e.label;
    }

    /** Adds an entry; returns the stored entry, or null when there is nothing to store or the log is full. */
    Entry add(String matchId, String youtubeVideoId, CustomEventTypeStore.EventType type,
              float x, float y, long videoMs, int matchMinute, String label) {
        if (matchId == null || matchId.trim().isEmpty() || type == null) return null;
        // A resource log stranded under this key moves to its own key first, so
        // the add no longer refuses (J11) on a value that is a valid resource log
        // in the wrong place — and the resource entries are preserved, not dropped.
        ensureMigrated();
        List<Entry> entries = parseStrict(store.get(KEY, ""));
        if (entries == null) {
            // J11: the stored log is corrupt — refuse the write and leave the blob
            // untouched instead of writing back only this entry (the F6 wipe class).
            android.util.Log.w("TrequoStudyLog", "Study log entry not saved: stored log is corrupt, keeping the blob untouched");
            return null;
        }
        if (entries.size() >= MAX_ENTRIES) return null;
        Entry e = new Entry();
        e.id = UUID.randomUUID().toString();
        e.matchId = matchId.trim();
        e.youtubeVideoId = youtubeVideoId == null ? "" : youtubeVideoId.trim();
        e.typeId = type.id;
        e.typeName = type.name;
        e.colour = type.colour;
        e.symbol = type.symbol;
        e.x = clamp01(x);
        e.y = clamp01(y);
        e.videoMs = videoMs < 0 ? -1 : videoMs;
        e.matchMinute = Math.max(0, matchMinute);
        e.label = clean(label);
        e.createdAtMs = System.currentTimeMillis();
        entries.add(e);
        write(entries);
        return e;
    }

    void remove(String id) {
        if (id == null) return;
        ensureMigrated();
        List<Entry> entries = parseStrict(store.get(KEY, ""));
        if (entries == null) {
            android.util.Log.w("TrequoStudyLog", "Study log entry not removed: stored log is corrupt, keeping the blob untouched");
            return;
        }
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (id.equals(entries.get(i).id)) entries.remove(i);
        }
        write(entries);
    }

    /** The study match the log screen is currently logging against; null until a lane sets one. */
    StudyMatch current() {
        String raw = store.get(CURRENT_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(raw);
            StudyMatch m = new StudyMatch();
            m.id = o.optString("id", "");
            m.title = o.optString("title", "");
            m.youtubeVideoId = o.optString("video", "");
            m.kickoffOffsetMs = Math.max(0, o.optLong("kickoffMs", 0));
            return m.id.isEmpty() ? null : m;
        } catch (Exception e) {
            return null;
        }
    }

    /** Sets the current study match (called by the lane that lets the user pick a pro match). */
    void setCurrent(StudyMatch match) {
        if (match == null || match.id == null || match.id.trim().isEmpty()) return;
        try {
            JSONObject o = new JSONObject();
            o.put("id", match.id.trim());
            o.put("title", match.title == null ? "" : match.title);
            o.put("video", match.youtubeVideoId == null ? "" : match.youtubeVideoId);
            o.put("kickoffMs", Math.max(0, match.kickoffOffsetMs));
            store.put(CURRENT_KEY, o.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoStudyLog", "Current study match not saved");
        }
    }

    void clearCurrent() {
        store.put(CURRENT_KEY, "");
    }

    private void write(List<Entry> entries) {
        try {
            JSONArray out = new JSONArray();
            for (Entry e : entries) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("match", e.matchId);
                o.put("video", e.youtubeVideoId);
                o.put("type", e.typeId);
                o.put("typeName", e.typeName);
                o.put("colour", e.colour);
                o.put("symbol", e.symbol);
                o.put("x", (double) e.x);
                o.put("y", (double) e.y);
                o.put("videoMs", e.videoMs);
                o.put("minute", e.matchMinute);
                o.put("label", e.label);
                o.put("created", e.createdAtMs);
                out.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("entries", out);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoStudyLog", "Study log not saved");
        }
    }

    /**
     * Fail-soft read: a corrupt value reads as an empty log, never a crash. Writers must
     * not use this — see {@link #parseStrict}, which returns null on corruption so an
     * add/remove refuses instead of overwriting the stored log with only the new entry.
     */
    static List<Entry> parse(String raw) {
        List<Entry> parsed = parseStrict(raw);
        return parsed == null ? new ArrayList<>() : parsed;
    }

    /**
     * Strict read for writers: the parsed list, or null when {@code raw} is non-blank but
     * cannot be parsed at all, or is a valid JSON object with no {@code entries} key /
     * an {@code entries} value that is not an array. Blank input is a genuinely empty
     * store, not corruption. Same rule as {@code StatsBombStore.parseStrict} (F6/J17).
     */
    static List<Entry> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            if (!root.has("entries")) return null;
            JSONArray arr = root.optJSONArray("entries");
            if (arr == null) return null;
            List<Entry> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = new Entry();
                e.id = o.optString("id", "");
                e.matchId = o.optString("match", "");
                if (e.id.isEmpty() || e.matchId.isEmpty()) continue;
                e.youtubeVideoId = o.optString("video", "");
                e.typeId = o.optString("type", "");
                e.typeName = o.optString("typeName", "");
                e.colour = o.optInt("colour", TrequoTheme.WARNING);
                e.symbol = o.optString("symbol", "");
                // J13: optDouble returns NaN for a present-but-non-numeric value and the
                // [0,1] clamp does not remove NaN — a NaN marker is drawn nowhere, can
                // never be tapped, yet still counts in the totals. Default it to 0.
                e.x = (float) finite01(o.optDouble("x", 0));
                e.y = (float) finite01(o.optDouble("y", 0));
                e.videoMs = o.optLong("videoMs", -1);
                if (e.videoMs < -1) e.videoMs = -1;
                e.matchMinute = Math.max(0, o.optInt("minute", 0));
                e.label = clean(o.optString("label", ""));
                e.createdAtMs = o.optLong("created", 0);
                out.add(e);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Clamp a stored coordinate to [0,1]; a non-finite value reads as 0 (J13). */
    private static double finite01(double v) {
        if (!Double.isFinite(v)) return 0;
        return Math.max(0d, Math.min(1d, v));
    }

    /** Clamp a tap coordinate to [0,1]; a non-finite value reads as 0 (J13, symmetry with parse). */
    private static float clamp01(float v) {
        if (!Float.isFinite(v)) return 0f;
        return Math.max(0f, Math.min(1f, v));
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_LABEL ? trimmed.substring(0, MAX_LABEL) : trimmed;
    }
}

