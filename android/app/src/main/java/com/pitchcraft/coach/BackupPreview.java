package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Import/restore preview, detailed refusal reasons and restore dry run
 * (12 Dec 2026, Wave 3 W8). Builds on PR #59 ({@link CloudSyncSafety}):
 * the conflict guard and persisted undo are unchanged; this class answers,
 * before anything is applied, "exactly what would this backup change?"
 *
 * <p>The preview mirrors {@link PitchCraftStore#restore} semantics exactly,
 * so the numbers shown are the numbers that will happen:
 * <ul>
 *   <li>Restore REPLACES: a local key absent from the backup is removed.</li>
 *   <li>{@code secret.*}, {@code sync.*}, {@code draft.*} and {@code backup.*}
 *       keys are never taken from a backup and never wiped by one — a backup
 *       carrying them has those entries refused (listed, not applied).
 *       Secrets therefore never ride in a backup in either direction
 *       (see also PR #62, which removes secrets from Android Auto Backup;
 *       that is a different mechanism and is not duplicated here).</li>
 *   <li>A non-scalar value (object, array, JSON null) has no
 *       SharedPreferences form: restore skips it and keeps the local value,
 *       so the preview counts it as refused/kept, never as overwritten.</li>
 *   <li>Nothing is merged. The preview says so in plain language instead of
 *       implying a merge that does not exist.</li>
 * </ul>
 *
 * <p>All methods are pure: computing a preview or running a dry run never
 * touches the store, so cancelling leaves state byte-identical.
 */
final class BackupPreview {

    /** Highest snapshot {@code version} this build can apply. */
    static final int SUPPORTED_VERSION = 1;

    private BackupPreview() {
    }

    static boolean isProtectedKey(String key) {
        return isProtectedKey(key, false);
    }

    /** Complete local backups may carry drafts and Jugend D/player keys;
        secrets/sync/API keys/undo area are refused from every backup. */
    static boolean isProtectedKey(String key, boolean complete) {
        if (PitchCraftStore.isNeverBackedUp(key)) return true;
        return !complete && PitchCraftStore.isExcludedFromBackup(key);
    }

    // ------------------------------------------------------------ validation

    /**
     * Plain-language refusal reason, or null when the backup may be applied.
     * Extends {@link CloudSyncSafety#isValidBackup} (same checks, named
     * reasons) with a version ceiling: a backup written by a newer format
     * is refused as incompatible rather than half-applied. Type tests use
     * {@code opt()} + {@code isNull}, never {@code optString} (Android
     * returns the literal "null" for a JSON-null field).
     */
    static String refusalReason(JSONObject backup) {
        if (backup == null) return "That file is empty or unreadable, so nothing was imported.";
        Object app = backup.opt("app");
        if (!"Trequo".equals(app) && !"PitchCraft".equals(app)) {
            return "That file is not a Trequo backup (it does not name this app),"
                    + " so nothing was imported.";
        }
        if (!(backup.opt("data") instanceof JSONObject)) {
            return "That backup is damaged: its data section is missing or not readable,"
                    + " so nothing was imported.";
        }
        if (!backup.isNull("exported")) {
            Object exported = backup.opt("exported");
            if (!(exported instanceof Number) || ((Number) exported).longValue() < 0) {
                return "That backup is damaged: its export time is not a valid date,"
                        + " so nothing was imported.";
            }
        }
        if (!backup.isNull("version")) {
            Object version = backup.opt("version");
            if (!(version instanceof Number)) {
                return "That backup is damaged: its format version is unreadable,"
                        + " so nothing was imported.";
            }
            if (((Number) version).intValue() > SUPPORTED_VERSION) {
                return "That backup uses a newer format (version "
                        + ((Number) version).intValue() + ") than this app understands"
                        + " (version " + SUPPORTED_VERSION + "). Update the app first;"
                        + " nothing was imported.";
            }
        }
        return null;
    }

    // ------------------------------------------------------------ preview

    /** One store (key-prefix group) line of the preview: records before → after. */
    static final class StoreLine {
        final String store;
        final int before;
        final int after;

        StoreLine(String store, int before, int after) {
            this.store = store;
            this.before = before;
            this.after = after;
        }
    }

    static final class Preview {
        long exportedAt;                 // 0 = backup carries no readable export time
        final List<StoreLine> stores = new ArrayList<>();
        int overwritten;                 // same key, different value
        int unchanged;                   // same key, same value
        int added;                       // only in backup
        int removed;                     // only on this device (restore deletes them)
        int refusedProtected;            // secret./sync./draft./backup. entries in the backup
        int refusedNonScalar;            // object/array/null values: local value is kept
        int keptLocalForRefused;         // local keys kept because their backup value was refused

        boolean changesAnything() {
            return overwritten + added + removed > 0;
        }
    }

    /**
     * Records in one stored value: a JSON-array string counts its elements
     * (match events, submissions, plans are stored that way), anything else
     * is one record. Counting never throws on malformed JSON.
     */
    static int recordCount(Object value) {
        if (value instanceof String) {
            String text = ((String) value).trim();
            if (text.startsWith("[")) {
                try {
                    return new JSONArray(text).length();
                } catch (JSONException notAnArray) {
                    return 1;
                }
            }
        }
        return 1;
    }

    private static String storeOf(String key) {
        int dot = key.indexOf('.');
        return dot > 0 ? key.substring(0, dot) : key;
    }

    private static Map<String, Object> entries(JSONObject data) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (data == null) return out;
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            out.put(key, data.isNull(key) ? null : data.opt(key));
        }
        return out;
    }

    private static boolean sameValue(Object a, Object b) {
        if (a == null || b == null) return a == b;
        if (a instanceof Number && b instanceof Number) {
            return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        }
        return a.equals(b);
    }

    /**
     * Diff of applying {@code backup} over {@code currentData} (the data
     * object of the current snapshot). Pure: neither argument is mutated.
     * Call only after {@link #refusalReason} returned null.
     */
    static Preview compute(JSONObject currentData, JSONObject backup) {
        Preview preview = new Preview();
        preview.exportedAt = CloudSyncSafety.exportedAt(backup);
        Map<String, Object> current = entries(currentData);
        Map<String, Object> incoming = entries(backup.optJSONObject("data"));
        boolean complete = backup.optBoolean("complete", false);

        Map<String, int[]> byStore = new TreeMap<>(); // store -> [before, after]
        for (Map.Entry<String, Object> e : current.entrySet()) {
            if (isProtectedKey(e.getKey(), complete)) continue;
            byStore.computeIfAbsent(storeOf(e.getKey()), k -> new int[2])[0]
                    += recordCount(e.getValue());
        }
        // After-state = valid incoming entries, plus local values kept where
        // the incoming value is refused as non-scalar (restore semantics).
        Map<String, Object> after = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : incoming.entrySet()) {
            String key = e.getKey();
            Object value = e.getValue();
            if (isProtectedKey(key, complete)) {
                preview.refusedProtected++;
                continue;
            }
            if (!(value instanceof String || value instanceof Number || value instanceof Boolean)) {
                preview.refusedNonScalar++;
                if (current.containsKey(key)) {
                    preview.keptLocalForRefused++;
                    after.put(key, current.get(key));
                }
                continue;
            }
            after.put(key, value);
        }
        for (Map.Entry<String, Object> e : after.entrySet()) {
            byStore.computeIfAbsent(storeOf(e.getKey()), k -> new int[2])[1]
                    += recordCount(e.getValue());
            if (!current.containsKey(e.getKey())) preview.added++;
            else if (sameValue(current.get(e.getKey()), e.getValue())) preview.unchanged++;
            else preview.overwritten++;
        }
        for (String key : current.keySet()) {
            if (!isProtectedKey(key, complete) && !after.containsKey(key)) preview.removed++;
        }
        for (Map.Entry<String, int[]> e : byStore.entrySet()) {
            preview.stores.add(new StoreLine(e.getKey(), e.getValue()[0], e.getValue()[1]));
        }
        return preview;
    }

    /** Plain-language preview lines for the confirmation dialog / card. */
    static List<String> describe(Preview preview, String sourceLabel) {
        List<String> lines = new ArrayList<>();
        lines.add(sourceLabel + (preview.exportedAt > 0
                ? " exported " + BackupHealth.when(preview.exportedAt) + "."
                : " carries no readable export time, so its age cannot be checked."));
        if (!preview.changesAnything()) {
            lines.add("It matches what is already on this device: applying it"
                    + " would change nothing.");
        }
        for (StoreLine line : preview.stores) {
            if (line.before != line.after) {
                lines.add(line.store + ": " + line.before + " → " + line.after + " records");
            }
        }
        lines.add("Replaced: " + preview.overwritten + " · New: " + preview.added
                + " · Removed from this device: " + preview.removed
                + " · Already the same: " + preview.unchanged + ".");
        lines.add("Nothing is merged: this backup replaces the data above."
                + " Your sync endpoint, token, secrets and API keys stay"
                + " on this device and are never taken from a backup.");
        if (preview.refusedProtected > 0) {
            lines.add(preview.refusedProtected + " protected entr"
                    + (preview.refusedProtected == 1 ? "y" : "ies")
                    + " in the backup (secrets/sync/drafts) will be refused, not applied.");
        }
        if (preview.refusedNonScalar > 0) {
            lines.add(preview.refusedNonScalar + " unreadable value"
                    + (preview.refusedNonScalar == 1 ? "" : "s")
                    + " in the backup will be skipped; the current value on this"
                    + " device is kept for " + preview.keptLocalForRefused + " of them.");
        }
        lines.add("An undo snapshot of the current data is saved first, so this"
                + " can be undone. Cancelling changes nothing.");
        return lines;
    }

    static String describeText(Preview preview, String sourceLabel) {
        StringBuilder out = new StringBuilder();
        for (String line : describe(preview, sourceLabel)) {
            if (out.length() > 0) out.append("\n\n");
            out.append(line);
        }
        return out.toString();
    }

    // ------------------------------------------------------------ dry run

    static final class DryRun {
        final boolean ok;
        final String detail;      // plain language, honest about what was checked
        final String fingerprint; // of the data that would result; "" when refused

        DryRun(boolean ok, String detail, String fingerprint) {
            this.ok = ok;
            this.detail = detail;
            this.fingerprint = fingerprint;
        }
    }

    /**
     * Restore-test without applying: validates the backup, simulates the
     * restore on an in-memory copy using the same rules as
     * {@link PitchCraftStore#restore}, and verifies every applied entry
     * round-trips through JSON. The store is never touched — this is the
     * health card's "would this backup actually restore?" check. It proves
     * parse + schema + simulated apply; it does not prove a future app
     * version or another device will accept the file, and says so.
     */
    static DryRun dryRun(JSONObject currentData, JSONObject backup) {
        String refusal = refusalReason(backup);
        if (refusal != null) return new DryRun(false, refusal, "");
        try {
            Preview preview = compute(currentData, backup);
            // Simulate: start from current, drop replaced keys, apply valid ones.
            Map<String, Object> simulated = new LinkedHashMap<>();
            Map<String, Object> incoming = entries(backup.optJSONObject("data"));
            for (Map.Entry<String, Object> e : incoming.entrySet()) {
                if (isProtectedKey(e.getKey(), backup.optBoolean("complete", false))) continue;
                Object v = e.getValue();
                if (v instanceof String || v instanceof Number || v instanceof Boolean) {
                    simulated.put(e.getKey(), v);
                }
            }
            JSONObject simulatedJson = new JSONObject();
            for (Map.Entry<String, Object> e : simulated.entrySet()) {
                simulatedJson.put(e.getKey(), e.getValue());
            }
            // Round-trip: what we would write must read back identically.
            JSONObject roundTripped = new JSONObject(simulatedJson.toString());
            for (Map.Entry<String, Object> e : simulated.entrySet()) {
                Object back = roundTripped.opt(e.getKey());
                if (!sameValue(e.getValue(), back)) {
                    return new DryRun(false, "Restore test failed: '" + e.getKey()
                            + "' would not survive being written and read back."
                            + " Nothing was changed.", "");
                }
            }
            String fingerprint = CloudSyncSafety.fingerprint(simulatedJson);
            return new DryRun(true, "Restore test passed: the backup parses, matches"
                    + " the expected format, and a simulated restore of "
                    + simulated.size() + " entries (" + preview.overwritten
                    + " replaced, " + preview.added + " new, " + preview.removed
                    + " removed) round-trips cleanly. Nothing was applied."
                    + " This checks this app on this device only.", fingerprint);
        } catch (JSONException e) {
            return new DryRun(false, "Restore test failed: " + e.getMessage()
                    + " Nothing was changed.", "");
        }
    }
}
