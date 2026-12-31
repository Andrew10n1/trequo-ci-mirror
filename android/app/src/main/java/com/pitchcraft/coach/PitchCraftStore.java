package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;

final class PitchCraftStore {
    private static final String FILE = "pitchcraft";
    /** Player/Jugend D welfare file: local-only, never cloud-synced. */
    static final String PLAYER_FILE = "pitchcraft_playerdev";
    private final Context context;
    private final SharedPreferences preferences;

    PitchCraftStore(Context context) {
        this.context = context.getApplicationContext();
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
        // Never delete the only copy: quarantine the raw value first
        // (data-loss fix 2026-12-31), then remove the mistyped key.
        Object raw = preferences.getAll().get(key);
        if (raw != null) quarantine(key, String.valueOf(raw));
        android.util.Log.w("TrequoStore", "Dropped mistyped preference '" + key + "': " + e.getMessage());
        preferences.edit().remove(key).apply();
    }

    /**
     * Strict-read quarantine (data-loss fix 2026-12-31): a non-blank value
     * that no longer parses as JSON is the user's only copy of something.
     * Preserve it verbatim under {@code backup.corrupt.<key>.<millis>}
     * (excluded from snapshots/restores, so no backup can wipe it) before
     * any read-as-empty or overwrite. Idempotent per distinct raw value.
     * Returns true when a quarantine copy exists afterwards.
     */
    boolean quarantine(String key, String raw) {
        return quarantineIn(preferences, key, raw);
    }

    /** Same quarantine for the player file's direct SharedPreferences users. */
    static boolean quarantineIn(SharedPreferences prefs, String key, String raw) {
        if (raw == null || raw.trim().isEmpty()) return false;
        String prefix = "backup.corrupt." + key + ".";
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (e.getKey().startsWith(prefix) && raw.equals(e.getValue())) return true;
        }
        boolean saved = prefs.edit()
                .putString(prefix + System.currentTimeMillis(), raw).commit();
        if (saved) android.util.Log.w("TrequoStore",
                "Quarantined unreadable value for '" + key + "' before it could be overwritten.");
        return saved;
    }

    /** True when a stored string claims to be JSON but does not parse. */
    static boolean isCorruptJson(String raw) {
        if (raw == null) return false;
        String t = raw.trim();
        if (t.isEmpty()) return false;
        try {
            if (t.startsWith("[")) new JSONArray(t);
            else if (t.startsWith("{")) new JSONObject(t);
            else return false;
            return false;
        } catch (JSONException e) {
            return true;
        }
    }

    /**
     * Guard run before every overwrite: if the current value is corrupt
     * JSON, quarantine it first so the write can never destroy the only
     * copy. This is the chokepoint every read-modify-write store passes
     * through, including writers that read fail-soft as empty.
     */
    private void guardOverwrite(String key) {
        Object current = preferences.getAll().get(key);
        if (current instanceof String && isCorruptJson((String) current)) {
            quarantine(key, (String) current);
        }
    }

    void put(String key, String value) {
        guardOverwrite(key);
        preferences.edit().putString(key, value).apply();
    }

    void putInt(String key, int value) {
        guardOverwrite(key);
        preferences.edit().putInt(key, value).apply();
    }

    /* Synchronous write for the pre-restore undo snapshot: it must be on disk
       before the restore it protects against begins, or process death between
       the two would leave the restore irreversible (12 Dec 2026). */
    boolean putSync(String key, String value) {
        guardOverwrite(key);
        return preferences.edit().putString(key, value).commit();
    }

    void remove(String key) {
        guardOverwrite(key);
        preferences.edit().remove(key).apply();
    }

    /** Synchronous remove (audit C-28): undo-snapshot removal must survive
        process death, or the snapshot resurrects after a restore. */
    boolean removeSync(String key) {
        guardOverwrite(key);
        return preferences.edit().remove(key).commit();
    }

    /**
     * Keys that never ride in a backup export or cloud sync snapshot, and are
     * never wiped or overwritten by a restore: secrets and the sync token,
     * unsent drafts, the backup undo snapshot, and match-search API keys
     * (audit C-01 — keys now live in SecureSecretStore; this exclusion is
     * defence in depth for any legacy plaintext copy not yet migrated).
     */
    /** Keys no backup of any kind may carry or wipe: secrets, sync token,
        API keys, and the undo/quarantine area itself. */
    static boolean isNeverBackedUp(String key) {
        return key.startsWith("secret.") || key.startsWith("sync.")
                || key.startsWith("backup.")
                || key.startsWith("search.api_key.");
    }

    static boolean isExcludedFromBackup(String key) {
        return isNeverBackedUp(key)
                || key.startsWith("draft.")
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

    /**
     * Cloud-safe snapshot: minors'/player data and drafts stay on device.
     * This is what cloud sync pushes; it must never widen.
     */
    JSONObject snapshot() throws JSONException {
        return snapshot(false);
    }

    /**
     * Complete LOCAL backup (data-loss fix 2026-12-31): everything except
     * secrets/sync/API keys — including Jugend D observations, attendance,
     * groups, IDP, drafts, and the whole player file under
     * {@code playerData}. Only for the user-chosen export file and the
     * on-device undo snapshot; never for cloud sync.
     */
    JSONObject snapshotComplete() throws JSONException {
        return snapshot(true);
    }

    private JSONObject snapshot(boolean complete) throws JSONException {
        JSONObject data = new JSONObject();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            String key = entry.getKey();
            if (complete ? isNeverBackedUp(key) : isExcludedFromBackup(key)) continue;
            data.put(key, entry.getValue());
        }
        JSONObject out = new JSONObject().put("app", "Trequo").put("version", 1)
                .put("exported", System.currentTimeMillis()).put("data", data);
        if (complete) {
            out.put("complete", true);
            JSONObject playerData = new JSONObject();
            for (Map.Entry<String, ?> entry : context
                    .getSharedPreferences(PLAYER_FILE, Context.MODE_PRIVATE)
                    .getAll().entrySet()) {
                if (isNeverBackedUp(entry.getKey())) continue;
                playerData.put(entry.getKey(), entry.getValue());
            }
            out.put("playerData", playerData);
        }
        return out;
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
        // Complete local backups also replace Jugend D/player/draft data;
        // older or cloud backups must never wipe what they do not carry.
        boolean complete = backup.optBoolean("complete", false);
        JSONObject playerData = complete ? backup.optJSONObject("playerData") : null;
        if (complete && playerData == null) {
            throw new JSONException("Complete backup is missing its player data section.");
        }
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
            if (complete ? isNeverBackedUp(key) : isExcludedFromBackup(key)) continue;
            Object value = data.get(key);
            if (value instanceof Number || value instanceof Boolean || value instanceof String) valid.put(key, value);
            else skipped.add(key);
        }
        for (String key : skipped) {
            android.util.Log.w("TrequoStore", "Skipped non-scalar backup value for '" + key + "'; kept the local value.");
        }
        // Restore is an overwrite of every local key it wipes or
        // replaces (data-loss hole closed 2026-12-31): a corrupt
        // local value the backup does not carry must be quarantined
        // before the wipe, exactly as put() guards a single key.
        for (Map.Entry<String, ?> entry : before.entrySet()) {
            if (entry.getValue() instanceof String
                    && isCorruptJson((String) entry.getValue())
                    && !skipped.contains(entry.getKey())) {
                if (!quarantine(entry.getKey(),
                        (String) entry.getValue())) {
                    throw new JSONException("Restore refused: "
                            + "corrupt local value for '"
                            + entry.getKey()
                            + "' could not be quarantined first.");
                }
            }
        }
        SharedPreferences.Editor editor = preferences.edit();
        for (String key : before.keySet()) {
            boolean excluded = complete ? isNeverBackedUp(key) : isExcludedFromBackup(key);
            if (!excluded && !skipped.contains(key)) editor.remove(key);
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
        if (complete) restorePlayerData(playerData);
    }

    /** Replaces the player/Jugend D file from a complete backup. Validated
        before wiping, committed synchronously, same rules as restore(). */
    private void restorePlayerData(JSONObject playerData) throws JSONException {
        SharedPreferences playerPrefs =
                context.getSharedPreferences(PLAYER_FILE, Context.MODE_PRIVATE);
        Map<String, ?> before = playerPrefs.getAll();
        java.util.Map<String, Object> valid = new java.util.LinkedHashMap<>();
        java.util.Set<String> skipped = new java.util.HashSet<>();
        java.util.Iterator<String> keys = playerData.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (isNeverBackedUp(key)) continue;
            Object value = playerData.get(key);
            if (value instanceof Number || value instanceof Boolean || value instanceof String) {
                valid.put(key, value);
            } else skipped.add(key);
        }
        // Same restore-overwrite quarantine for the player file.
        for (Map.Entry<String, ?> entry : before.entrySet()) {
            if (entry.getValue() instanceof String
                    && isCorruptJson((String) entry.getValue())
                    && !skipped.contains(entry.getKey())) {
                if (!quarantineIn(playerPrefs, entry.getKey(),
                        (String) entry.getValue())) {
                    throw new JSONException("Restore refused: "
                            + "corrupt player value for '"
                            + entry.getKey()
                            + "' could not be quarantined first.");
                }
            }
        }
        SharedPreferences.Editor editor = playerPrefs.edit();
        for (String key : before.keySet()) {
            if (!skipped.contains(key) && !isNeverBackedUp(key)) editor.remove(key);
        }
        for (Map.Entry<String, Object> entry : valid.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Number) putNumber(editor, entry.getKey(), (Number) value, before.get(entry.getKey()));
            else if (value instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) value);
            else editor.putString(entry.getKey(), (String) value);
        }
        if (!editor.commit()) {
            throw new JSONException("Player data could not be saved to disk.");
        }
    }

    JSONArray getArray(String key) {
        String raw = get(key, "[]");
        try {
            return new JSONArray(raw == null || raw.trim().isEmpty() ? "[]" : raw);
        } catch (JSONException e) {
            // Read-as-empty is only safe once the raw copy is quarantined.
            quarantine(key, raw);
            return new JSONArray();
        }
    }

    /** Strict object read: blank = empty object; non-blank unparseable =
        null (refuse) with the raw value quarantined, never overwritten. */
    JSONObject getObjectStrict(String key) {
        String raw = get(key, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            quarantine(key, raw);
            return null;
        }
    }

    /** Strict array read: blank = empty; corrupt = null + quarantine. */
    JSONArray getArrayStrict(String key) {
        String raw = get(key, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (JSONException e) {
            quarantine(key, raw);
            return null;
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
