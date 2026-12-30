package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Safety guards for manual cloud sync (12 Dec 2026). Sync semantics are unchanged —
 * push uploads this device's snapshot, restore replaces local data with the cloud
 * copy, endpoint/token handling is untouched — but neither direction may silently
 * overwrite data any more:
 *
 * <ul>
 *   <li>Every successful push/pull records, under {@code sync.*} keys (excluded from
 *       snapshots and preserved across a restore, like the endpoint), when it
 *       happened, the {@code exported} millis of the cloud copy as of that sync,
 *       and a fingerprint of the local data as of that sync. The {@code exported}
 *       value was previously written into every snapshot and never compared.</li>
 *   <li>Before a restore replaces local data, {@link #restoreDecision} compares the
 *       downloaded copy against that record: a cloud copy older than the one last
 *       synced, local changes made since the last sync, or a copy with no readable
 *       age all become refuse-and-ask instead of a silent overwrite.</li>
 *   <li>Before a push overwrites the cloud, {@link #pushDecision} does the same when
 *       the cloud copy is not the one last synced from here (another device pushed,
 *       or the cloud copy was rolled back). If the cloud copy cannot be read at all
 *       (empty endpoint, GET unsupported), push keeps its previous behaviour — there
 *       is no readable copy to protect, and blocking first push would break setup.</li>
 *   <li>A cloud restore first persists a pre-restore undo snapshot
 *       ({@link BackupActions#saveUndo}), so it can be undone after process death,
 *       the way a local import already could within one process.</li>
 * </ul>
 *
 * The decision methods are pure so the guard logic is unit-testable without a
 * server, a second device, or Android.
 */
final class CloudSyncSafety {

    enum Verdict {
        /** No conflict detected; the existing confirm dialog is the only gate. */
        PROCEED,
        /** Cloud copy is older than the copy last synced from this device. */
        ASK_CLOUD_OLDER,
        /** Local data changed since the last sync; restoring would lose those changes. */
        ASK_LOCAL_CHANGED,
        /** Cloud copy carries no readable exported timestamp, but a sync baseline exists. */
        ASK_UNKNOWN_CLOUD_AGE,
        /** Cloud copy is newer than / different from the one last synced from here. */
        ASK_CLOUD_UNSEEN
    }

    static final String KEY_LAST_SYNC_AT = "sync.lastSyncAt";
    static final String KEY_LAST_CLOUD_EXPORTED = "sync.lastCloudExported";
    static final String KEY_LAST_FINGERPRINT = "sync.lastFingerprint";

    private CloudSyncSafety() {
    }

    // ------------------------------------------------------------------ validation

    /**
     * A pulled blob is only a backup if it names this app, carries a data object,
     * and — when it claims an exported time — claims a numeric, non-negative one.
     * Checked with {@code opt()} type tests, never {@code optString}: on Android
     * {@code optString} of a JSON null returns the literal string "null".
     */
    static boolean isValidBackup(JSONObject backup) {
        if (backup == null) return false;
        Object app = backup.opt("app");
        if (!"Trequo".equals(app) && !"PitchCraft".equals(app)) return false;
        if (!(backup.opt("data") instanceof JSONObject)) return false;
        Object exported = backup.opt("exported");
        if (!backup.isNull("exported")) {
            if (!(exported instanceof Number)) return false;
            if (((Number) exported).longValue() < 0) return false;
        }
        return true;
    }

    /** Exported millis of a backup, or 0 when absent/unreadable (age unknown). */
    static long exportedAt(JSONObject backup) {
        if (backup == null) return 0;
        Object exported = backup.opt("exported");
        return exported instanceof Number ? ((Number) exported).longValue() : 0;
    }

    // ------------------------------------------------------------------ decisions

    /**
     * Restore guard. {@code localChangedSinceSync} is only meaningful when a sync
     * baseline exists ({@code lastSyncAt > 0}); before the first sync the existing
     * "Replace local data?" confirmation is the gate, as before.
     */
    static Verdict restoreDecision(long cloudExported, long lastCloudExported,
                                   long lastSyncAt, boolean localChangedSinceSync) {
        if (cloudExported > 0 && lastCloudExported > 0 && cloudExported < lastCloudExported) {
            return Verdict.ASK_CLOUD_OLDER;
        }
        if (lastSyncAt > 0 && localChangedSinceSync) {
            return Verdict.ASK_LOCAL_CHANGED;
        }
        if (cloudExported <= 0 && lastSyncAt > 0) {
            return Verdict.ASK_UNKNOWN_CLOUD_AGE;
        }
        return Verdict.PROCEED;
    }

    /**
     * Push guard, applied only when the current cloud copy could be read. Any cloud
     * copy that is not the one last synced from this device — newer (another device
     * pushed), older (rolled back), or present before this device ever synced — is
     * refuse-and-ask, never a silent overwrite.
     */
    static Verdict pushDecision(long cloudExported, long lastCloudExported, long lastSyncAt) {
        if (cloudExported <= 0) return Verdict.PROCEED;
        if (lastSyncAt <= 0) return Verdict.ASK_CLOUD_UNSEEN;
        if (cloudExported > lastCloudExported) return Verdict.ASK_CLOUD_UNSEEN;
        if (cloudExported < lastCloudExported) return Verdict.ASK_CLOUD_OLDER;
        return Verdict.PROCEED;
    }

    /** Plain-language reason for an ask verdict, shown in the confirmation dialog. */
    static String describe(Verdict verdict, long cloudExported, long lastCloudExported) {
        switch (verdict) {
            case ASK_CLOUD_OLDER:
                return "The cloud copy is older than the copy this device last synced"
                        + " (cloud exported " + when(cloudExported)
                        + ", last synced copy exported " + when(lastCloudExported) + ").";
            case ASK_LOCAL_CHANGED:
                return "This device has changes made since the last sync."
                        + " Restoring would replace them with the cloud copy.";
            case ASK_UNKNOWN_CLOUD_AGE:
                return "The cloud copy carries no readable export time, so it cannot be"
                        + " checked against the last sync on this device.";
            case ASK_CLOUD_UNSEEN:
                return "The cloud copy is not the one this device last synced"
                        + " (cloud exported " + when(cloudExported) + ")."
                        + " It may have been updated from another device.";
            default:
                return "";
        }
    }

    private static String when(long millis) {
        if (millis <= 0) return "at an unknown time";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(millis));
    }

    // ------------------------------------------------------------------ fingerprint

    /**
     * Stable fingerprint of a snapshot's data object: sorted keys, type-tagged
     * values, SHA-256. Two snapshots of unchanged data fingerprint identically
     * regardless of key order; any value change changes the fingerprint. The data
     * object already excludes secret.*, sync.* and backup.* keys, so recording
     * sync state never changes the fingerprint of the data itself.
     */
    static String fingerprint(JSONObject data) {
        if (data == null) return "";
        List<String> keys = new ArrayList<>();
        Iterator<String> it = data.keys();
        while (it.hasNext()) keys.add(it.next());
        Collections.sort(keys);
        StringBuilder canonical = new StringBuilder();
        for (String key : keys) {
            Object value = data.opt(key);
            canonical.append(key).append('=');
            if (data.isNull(key)) canonical.append("null");
            else canonical.append(value.getClass().getSimpleName()).append(':').append(value);
            canonical.append('\n');
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format(java.util.Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (Exception e) {
            // SHA-256 is guaranteed on Android; fall back to the canonical form's
            // hash so change detection still works rather than failing the sync.
            return Integer.toHexString(canonical.toString().hashCode());
        }
    }

    // ------------------------------------------------------------------ sync state

    static long lastSyncAt(PitchCraftStore store) {
        return parseLong(store.get(KEY_LAST_SYNC_AT, ""));
    }

    static long lastCloudExported(PitchCraftStore store) {
        return parseLong(store.get(KEY_LAST_CLOUD_EXPORTED, ""));
    }

    /** True when local data differs from the data as of the last successful sync. */
    static boolean localChangedSinceSync(PitchCraftStore store) throws JSONException {
        String baseline = store.get(KEY_LAST_FINGERPRINT, "");
        if (baseline == null || baseline.isEmpty()) return false;
        return !baseline.equals(fingerprint(store.snapshot().optJSONObject("data")));
    }

    /** Records a successful sync. {@code syncedData} is the data now on both sides. */
    static void recordSync(PitchCraftStore store, long cloudExported, JSONObject syncedData) {
        store.put(KEY_LAST_SYNC_AT, String.valueOf(System.currentTimeMillis()));
        store.put(KEY_LAST_CLOUD_EXPORTED, String.valueOf(cloudExported));
        store.put(KEY_LAST_FINGERPRINT, fingerprint(syncedData));
    }

    private static long parseLong(String text) {
        if (text == null) return 0;
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ restore

    /**
     * Applies a downloaded cloud backup: validates it, persists the pre-restore
     * undo snapshot, restores, and records the sync baseline. A corrupt blob is
     * refused before anything is touched — local data and any earlier undo
     * snapshot both survive. If the undo snapshot cannot be persisted, the
     * restore is refused rather than done irreversibly.
     */
    static void restoreCloudBackup(PitchCraftStore store, JSONObject backup) throws JSONException {
        // Detailed refusal (12 Dec 2026): same checks as isValidBackup plus a
        // format-version ceiling, with the honest reason surfaced to the user.
        String refusal = BackupPreview.refusalReason(backup);
        if (refusal != null) {
            throw new JSONException(refusal);
        }
        if (!BackupActions.saveUndo(store, "cloud restore")) {
            throw new JSONException("The pre-restore undo snapshot could not be saved,"
                    + " so nothing was restored.");
        }
        store.restore(backup);
        recordSync(store, exportedAt(backup), store.snapshot().optJSONObject("data"));
    }
}
