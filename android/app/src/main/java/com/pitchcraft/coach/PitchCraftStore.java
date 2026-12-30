package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;

final class PitchCraftStore {
    private static final String FILE = "pitchcraft";
    private final SharedPreferences preferences;

    PitchCraftStore(Context context) {
        preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /* Defence in depth: a wrong-typed value (an old backup, a future writer) removes the key and
       returns the fallback instead of throwing ClassCastException on a hot path at launch. */
    String get(String key, String fallback) {
        try {
            return preferences.getString(key, fallback);
        } catch (ClassCastException e) {
            drop(key, e);
            return fallback;
        }
    }

    int getInt(String key, int fallback) {
        try {
            return preferences.getInt(key, fallback);
        } catch (ClassCastException e) {
            /* A String-typed value (e.g. a quoted number in a hand-edited backup) parses
               instead of being deleted: migrate it to int so later reads stay typed.
               Only an unparseable value is dropped (J15, 4 Dec 2026). */
            try {
                int parsed = Integer.parseInt(preferences.getString(key, "").trim());
                preferences.edit().putInt(key, parsed).apply();
                return parsed;
            } catch (Exception parseFailure) {
                drop(key, e);
                return fallback;
            }
        }
    }

    /** True when the key exists, without reading (and parsing) its value. Home's recent-work scan
        used to JSON-parse a submissions array for every one of the 121 lessons on each render; a
        contains() check skips the parse for lessons with no submissions at all. */
    boolean contains(String key) {
        return preferences.contains(key);
    }

    /** All stored keys (names only), for local-only pruning/migration. */
    java.util.Set<String> keys() {
        return new java.util.HashSet<>(preferences.getAll().keySet());
    }

    /* Only the key name is logged, never the value: a dropped key should be diagnosable without
       putting user data into logcat. */
    private void drop(String key, ClassCastException e) {
        android.util.Log.w("TrequoStore", "Dropped mistyped preference '" + key + "': " + e.getMessage());
        preferences.edit().remove(key).apply();
    }

    void put(String key, String value) {
        preferences.edit().putString(key, value).apply();
    }

    void putInt(String key, int value) {
        preferences.edit().putInt(key, value).apply();
    }

    /* Synchronous write for the pre-restore undo snapshot: it must be on disk
       before the restore it protects against begins, or process death between
       the two would leave the restore irreversible (12 Dec 2026). */
    boolean putSync(String key, String value) {
        return preferences.edit().putString(key, value).commit();
    }

    void remove(String key) {
        preferences.edit().remove(key).apply();
    }

    /** Synchronous remove (audit C-28): undo-snapshot removal must survive
        process death, or the snapshot resurrects after a restore. */
    boolean removeSync(String key) {
        return preferences.edit().remove(key).commit();
    }

    /**
     * Keys that never ride in a backup export or cloud sync snapshot, and are
     * never wiped or overwritten by a restore: secrets and the sync token,
     * unsent drafts, the backup undo snapshot, and match-search API keys
     * (audit C-01 — keys now live in SecureSecretStore; this exclusion is
     * defence in depth for any legacy plaintext copy not yet migrated).
     */
    static boolean isExcludedFromBackup(String key) {
        return key.startsWith("secret.") || key.startsWith("sync.")
                || key.startsWith("draft.") || key.startsWith("backup.")
                || key.startsWith("search.api_key.")
                // Audit C-05 + solve-partials R-1/R-2: D-Jugend observation
                // AND attendance/group data are about minors, and any IDP
                // key is player-development data — all local-only welfare
                // data, like pitchcraft_playerdev. Excluded from snapshot
                // AND restore, so a backup can neither carry nor wipe them.
                || key.startsWith("djugend.observation")
                || key.startsWith("djugend.attendance.")
                || key.startsWith("djugend.group.")
                || key.startsWith("idp.")
                || key.startsWith("playerdev.");
    }

    JSONObject snapshot() throws JSONException {
        JSONObject data = new JSONObject();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            String key = entry.getKey();
            /* backup.* holds the persisted undo snapshot: it must never ride inside
               a snapshot (it would nest copies of itself) nor be wiped by a restore. */
            if (isExcludedFromBackup(key)) continue;
            data.put(key, entry.getValue());
        }
        return new JSONObject().put("app", "Trequo").put("version", 1)
                .put("exported", System.currentTimeMillis()).put("data", data);
    }

    void restore(JSONObject backup) throws JSONException {
        if (!"Trequo".equals(backup.optString("app")) && !"PitchCraft".equals(backup.optString("app"))) throw new JSONException("Not a Trequo backup.");
        /* Forward-compat (FP-15, ported 12 Dec 2026): snapshot() stamps version 1. A future
           format change must fail loudly here, not be silently accepted and then
           misread. A backup with no version field is not one this app wrote. */
        int version = backup.optInt("version", -1);
        if (version != 1) throw new JSONException("Unsupported backup version: " + version + ". This build reads version 1 backups.");
        JSONObject data = backup.optJSONObject("data");
        if (data == null) throw new JSONException("Backup data is missing.");
        Map<String, ?> before = preferences.getAll();
        // Validate BEFORE wiping (2026-12-04, F7): a null, object or array value has
        // no SharedPreferences form, and stringifying it would store the literal
        // "null" (or "[...]") and corrupt the key after the good local copy is
        // already gone. Skipped keys keep their local value; only validated
        // entries are written. Only the key name is logged, never the value.
        java.util.Map<String, Object> valid = new java.util.LinkedHashMap<>();
        java.util.Set<String> skipped = new java.util.HashSet<>();
        java.util.Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (isExcludedFromBackup(key)) continue;
            Object value = data.get(key);
            if (value instanceof Number || value instanceof Boolean || value instanceof String) valid.put(key, value);
            else skipped.add(key);
        }
        for (String key : skipped) {
            android.util.Log.w("TrequoStore", "Skipped non-scalar backup value for '" + key + "'; kept the local value.");
        }
        SharedPreferences.Editor editor = preferences.edit();
        for (String key : before.keySet()) {
            if (!isExcludedFromBackup(key) && !skipped.contains(key)) editor.remove(key);
        }
        for (Map.Entry<String, Object> entry : valid.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value instanceof Number) putNumber(editor, key, (Number) value, before.get(key));
            else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else editor.putString(key, (String) value);
        }
        // commit, not apply: restore replaces all user data and callers
        // immediately report success / drop the undo snapshot. With apply,
        // process death before the async disk write could silently revert
        // to the pre-restore data (or lose the restore) after success was
        // already shown. putSync's undo snapshot is synchronous for the
        // same reason; the restore it protects must be too.
        if (!editor.commit()) {
            throw new JSONException("Restore could not be saved to disk; nothing was reported as restored.");
        }
    }

    JSONArray getArray(String key) {
        try {
            return new JSONArray(get(key, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /* Backup JSON numbers arrive as Integer or Double, but the app reads those keys with getInt.
       Store each number in the type the key already used, so one float in a backup cannot make
       every later launch throw ClassCastException after the local values were cleared. */
    private static void putNumber(SharedPreferences.Editor editor, String key, Number value, Object previous) {
        if (previous instanceof Integer) editor.putInt(key, value.intValue());
        else if (previous instanceof Long) editor.putLong(key, value.longValue());
        else if (previous instanceof Float) editor.putFloat(key, value.floatValue());
        else if (value.doubleValue() == Math.rint(value.doubleValue())
                && value.doubleValue() >= Integer.MIN_VALUE && value.doubleValue() <= Integer.MAX_VALUE) {
            editor.putInt(key, value.intValue());
        } else {
            editor.putFloat(key, value.floatValue());
        }
    }
}
