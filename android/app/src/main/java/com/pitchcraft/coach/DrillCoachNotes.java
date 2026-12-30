package com.pitchcraft.coach;

/* Coach-written notes per drill (Nov 26 2026, Instinct). IMPLEMENTED, NOT COMPILED OR RUN.
   Stored under a NEW additive key in the existing prefs file; no existing key is touched.
   These are the coach's own words (organization, progressions, regressions, match transfer).
   They are never mixed into source-backed drill fields and are labelled as the coach's own in the UI.
   They do not replace sourced drill depth, which stays open in the data. */

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

final class DrillCoachNotes {
    static final String KEY = "pitchcraft.drillnotes.v1";
    static final String[] FIELDS = {"organization", "progressions", "regressions", "transfer"};
    static final String[] LABELS = {"Organization (area, equipment, rules)", "Progressions", "Regressions", "How it transfers to a match"};

    private final SharedPreferences prefs;

    DrillCoachNotes(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
    }

    private JSONObject root() {
        try {
            String raw = prefs.getString(KEY, null);
            return raw == null ? new JSONObject() : new JSONObject(raw);
        } catch (Exception e) {
            // A corrupt notes blob must not take the screen down; the coach just starts empty.
            android.util.Log.w("TrequoNotes", "Drill notes unreadable, starting empty: " + e.getClass().getSimpleName());
            return new JSONObject();
        }
    }

    /** Strict read for writers: the stored root object, or null when the stored value is
        non-blank but cannot be parsed as a JSON object. Blank input is a genuinely empty
        store, not corruption. */
    private JSONObject rootStrict() {
        String raw;
        try {
            raw = prefs.getString(KEY, null);
        } catch (ClassCastException e) {
            // L1: a mistyped stored value (e.g. a number from a hand-edited backup)
            // must refuse the write like a corrupt blob, not crash the "Save notes" tap.
            return null;
        }
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        try { return new JSONObject(raw); } catch (Exception e) { return null; }
    }

    String get(String drillId, String field) {
        JSONObject d = root().optJSONObject(drillId);
        return d == null ? "" : d.optString(field, "");
    }

    boolean hasAny(String drillId) {
        for (String f : FIELDS) if (!get(drillId, f).isEmpty()) return true;
        return false;
    }

    /** Saves the coach's notes. Returns false (and logs) when the write fails, so the caller can
        say so instead of claiming "Notes saved." while nothing persisted. A corrupt stored blob
        also returns false: root() reads it as empty, so saving one drill's notes used to write
        back only that drill and wipe all the others while reporting success (K14, J11 class,
        7th instance) — the write is refused and the blob is left untouched instead. */
    boolean save(String drillId, String[] values) {
        if (rootStrict() == null) {
            android.util.Log.w("TrequoNotes", "Drill notes not saved: stored notes are corrupt, keeping the blob untouched");
            return false;
        }
        try {
            JSONObject r = root();
            JSONObject d = new JSONObject();
            boolean any = false;
            for (int i = 0; i < FIELDS.length; i++) {
                String v = values[i] == null ? "" : values[i].trim();
                d.put(FIELDS[i], v);
                if (!v.isEmpty()) any = true;
            }
            if (any) { d.put("at", System.currentTimeMillis()); r.put(drillId, d); } else r.remove(drillId);
            prefs.edit().putString(KEY, r.toString()).apply();
            return true;
        } catch (Exception e) {
            android.util.Log.w("TrequoNotes", "Drill notes not saved for '" + drillId + "': " + e.getClass().getSimpleName());
            return false;
        }
    }
}
