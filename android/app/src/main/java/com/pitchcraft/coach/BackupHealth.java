package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Backup health card + honest sync status (12 Dec 2026, Wave 3 W8).
 *
 * <p>State lives under {@code backup.*} / {@code sync.*} keys, which
 * {@link PitchCraftStore#snapshot()} already excludes and
 * {@link PitchCraftStore#restore} already preserves — so health/sync
 * bookkeeping never rides inside a backup and survives a restore.
 * No secret values are stored here, only times, sizes and result words.
 *
 * <p>Honesty rules: a status is only ever what was recorded on this
 * device, with its time. "Healthy" requires a recorded export AND a
 * passed integrity/restore-test check after it; an export alone is
 * "exported, not yet checked". Sync is never called "synced" or
 * "up to date" from hope: that wording requires a recorded successful
 * sync and no local change since (fingerprint comparison from PR #59).
 * Offline is reported as offline, not as a sync failure or success.
 */
final class BackupHealth {

    static final String KEY_LAST_EXPORT_AT = "backup.lastExportAt";
    static final String KEY_LAST_EXPORT_BYTES = "backup.lastExportBytes";
    static final String KEY_LAST_EXPORT_FINGERPRINT = "backup.lastExportFingerprint";
    static final String KEY_LAST_IMPORT_AT = "backup.lastImportAt";
    static final String KEY_LAST_CHECK_AT = "backup.lastCheckAt";
    static final String KEY_LAST_CHECK_OK = "backup.lastCheckOk";
    static final String KEY_LAST_CHECK_DETAIL = "backup.lastCheckDetail";
    static final String KEY_GUIDE_SEEN = "backup.guideSeen";

    static final String KEY_LAST_ATTEMPT_AT = "sync.lastAttemptAt";
    static final String KEY_LAST_RESULT = "sync.lastResult"; // ok|conflict|cancelled|failed|offline
    static final String KEY_LAST_RESULT_DETAIL = "sync.lastResultDetail";
    static final String KEY_LAST_DIRECTION = "sync.lastDirection"; // push|restore

    /** An export older than this is "stale": real, but no longer recent protection. */
    static final long STALE_AFTER_MS = 30L * 24 * 60 * 60 * 1000;

    enum Health { NEVER, EXPORTED_UNCHECKED, HEALTHY, STALE, FAILED }

    private BackupHealth() {
    }

    static String when(long millis) {
        if (millis <= 0) return "at an unknown time";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    static String sizeText(long bytes) {
        if (bytes < 0) return "unknown size";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static long parseLong(String text) {
        if (text == null) return 0;
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------ recording

    static void recordExport(PitchCraftStore store, JSONObject snapshot, long bytes) {
        store.put(KEY_LAST_EXPORT_AT, String.valueOf(System.currentTimeMillis()));
        store.put(KEY_LAST_EXPORT_BYTES, String.valueOf(bytes));
        store.put(KEY_LAST_EXPORT_FINGERPRINT,
                CloudSyncSafety.fingerprint(snapshot.optJSONObject("data")));
    }

    static void recordImport(PitchCraftStore store) {
        store.put(KEY_LAST_IMPORT_AT, String.valueOf(System.currentTimeMillis()));
    }

    static void recordCheck(PitchCraftStore store, BackupPreview.DryRun result) {
        store.put(KEY_LAST_CHECK_AT, String.valueOf(System.currentTimeMillis()));
        store.put(KEY_LAST_CHECK_OK, result.ok ? "1" : "0");
        store.put(KEY_LAST_CHECK_DETAIL, result.detail);
    }

    /** Every sync attempt leaves a trace, including refusals and cancels. */
    static void recordSyncAttempt(PitchCraftStore store, String direction,
                                  String result, String detail) {
        store.put(KEY_LAST_ATTEMPT_AT, String.valueOf(System.currentTimeMillis()));
        store.put(KEY_LAST_DIRECTION, direction);
        store.put(KEY_LAST_RESULT, result);
        store.put(KEY_LAST_RESULT_DETAIL, detail == null ? "" : detail);
    }

    // ------------------------------------------------------------ health

    static Health health(long now, long lastExportAt, long lastCheckAt, boolean lastCheckOk) {
        if (lastCheckAt > 0 && !lastCheckOk && lastCheckAt >= lastExportAt) return Health.FAILED;
        if (lastExportAt <= 0) return Health.NEVER;
        if (now - lastExportAt > STALE_AFTER_MS) return Health.STALE;
        if (lastCheckAt < lastExportAt || !lastCheckOk) return Health.EXPORTED_UNCHECKED;
        return Health.HEALTHY;
    }

    /**
     * Health-card lines. {@code currentSnapshotBytes} is the size a backup
     * of the current data would be, so the card can say what an export now
     * would contain even before the first one exists.
     */
    static List<String> healthLines(PitchCraftStore store, long now, long currentSnapshotBytes) {
        long exportAt = parseLong(store.get(KEY_LAST_EXPORT_AT, ""));
        long exportBytes = parseLong(store.get(KEY_LAST_EXPORT_BYTES, ""));
        long checkAt = parseLong(store.get(KEY_LAST_CHECK_AT, ""));
        boolean checkOk = "1".equals(store.get(KEY_LAST_CHECK_OK, ""));
        long importAt = parseLong(store.get(KEY_LAST_IMPORT_AT, ""));
        Health health = health(now, exportAt, checkAt, checkOk);
        List<String> lines = new ArrayList<>();
        switch (health) {
            case NEVER:
                lines.add("Backup health: never backed up from this device.");
                lines.add("Next step: export a backup (" + sizeText(currentSnapshotBytes)
                        + " right now) and keep the file somewhere safe."
                        + " Until then, losing this device loses this data.");
                break;
            case EXPORTED_UNCHECKED:
                lines.add("Backup health: exported " + when(exportAt) + " ("
                        + sizeText(exportBytes) + "), but not yet restore-tested.");
                lines.add("Next step: run the restore test below. It checks the"
                        + " backup end-to-end without applying anything.");
                break;
            case HEALTHY:
                lines.add("Backup health: healthy. Last export " + when(exportAt)
                        + " (" + sizeText(exportBytes) + "); restore test passed "
                        + when(checkAt) + ".");
                lines.add("That proves the backup parses and would restore in this"
                        + " app. It does not prove the file still exists where you"
                        + " saved it — only you can check that.");
                break;
            case STALE:
                lines.add("Backup health: stale. Last export " + when(exportAt)
                        + " (" + sizeText(exportBytes) + ") is over 30 days old;"
                        + " work since then is not in it.");
                lines.add("Next step: export a fresh backup (" + sizeText(currentSnapshotBytes)
                        + " right now), then run the restore test.");
                break;
            case FAILED:
                lines.add("Backup health: failed its last check " + when(checkAt) + ".");
                String detail = store.get(KEY_LAST_CHECK_DETAIL, "");
                if (detail != null && !detail.isEmpty()) lines.add(detail);
                lines.add("Next step: export a fresh backup and run the restore"
                        + " test again. Do not rely on the previous file.");
                break;
        }
        if (importAt > 0) lines.add("Last import on this device: " + when(importAt) + ".");
        if (BackupActions.canUndo(store)) {
            lines.add("An undo snapshot from before the last "
                    + BackupActions.undoSource(store) + " is saved on this device.");
        }
        return lines;
    }

    /**
     * Runs the restore-test dry run against a fresh snapshot of current
     * data (and the undo snapshot too, when one exists — it is the other
     * backup this device depends on), records the result, returns the
     * plain-language outcome. Mutates nothing but the check record.
     */
    static String runHealthCheck(PitchCraftStore store) {
        try {
            JSONObject snapshot = store.snapshotComplete();
            JSONObject data = snapshot.optJSONObject("data");
            BackupPreview.DryRun result = BackupPreview.dryRun(data, snapshot);
            if (result.ok && BackupActions.canUndo(store)) {
                String saved = store.get(BackupActions.KEY_UNDO, "");
                JSONObject undo = null;
                try {
                    undo = new JSONObject(saved);
                } catch (JSONException unreadable) {
                    // fall through: reported below as a failed check
                }
                if (undo == null || BackupPreview.refusalReason(undo) != null) {
                    result = new BackupPreview.DryRun(false,
                            "Restore test failed: the saved undo snapshot is damaged"
                                    + " and could not be restored. Your current data"
                                    + " was not changed. Export a fresh backup.",
                            result.fingerprint);
                }
            }
            recordCheck(store, result);
            return result.detail;
        } catch (JSONException e) {
            BackupPreview.DryRun failed = new BackupPreview.DryRun(false,
                    "Restore test failed: " + e.getMessage() + " Nothing was changed.", "");
            recordCheck(store, failed);
            return failed.detail;
        }
    }

    // ------------------------------------------------------------ sync status

    /**
     * Sync status lines: exactly what is known, and when. {@code online}
     * is the device's current connectivity (checked by the caller);
     * {@code localChanged} is the PR #59 fingerprint comparison.
     * A conflict (refuse-and-ask) stays visible until a later attempt
     * replaces it — it is never silently cleared by rendering the page.
     */
    static List<String> syncStatusLines(PitchCraftStore store, boolean online,
                                        boolean localChanged) {
        List<String> lines = new ArrayList<>();
        long lastSyncAt = CloudSyncSafety.lastSyncAt(store);
        long attemptAt = parseLong(store.get(KEY_LAST_ATTEMPT_AT, ""));
        String result = store.get(KEY_LAST_RESULT, "");
        String detail = store.get(KEY_LAST_RESULT_DETAIL, "");
        String direction = store.get(KEY_LAST_DIRECTION, "");
        if (!online) {
            lines.add("Offline right now: sync cannot run. Anything below is the"
                    + " last state recorded on this device, not a live check.");
        }
        if (lastSyncAt <= 0) {
            lines.add("Never synced from this device. The cloud copy, if any,"
                    + " has not been checked from here.");
        } else if (localChanged) {
            lines.add("Last successful sync " + when(lastSyncAt)
                    + ". This device has changes since then that have not been"
                    + " pushed — it is not up to date.");
        } else {
            lines.add("Up to date as of the last sync recorded on this device, "
                    + when(lastSyncAt) + ", with no local changes since."
                    + " Another device may have pushed since; that is only"
                    + " known when you push or restore and the guard checks.");
        }
        if (attemptAt > 0 && result != null && !result.isEmpty()
                && !"ok".equals(result)) {
            String what = "conflict".equals(result)
                    ? "paused for your decision (conflict guard)"
                    : "cancelled".equals(result) ? "cancelled by you"
                    : "offline".equals(result) ? "not run (offline)"
                    : "failed";
            lines.add("Last " + (direction == null || direction.isEmpty() ? "sync" : direction)
                    + " attempt " + when(attemptAt) + " " + what + "."
                    + (detail == null || detail.isEmpty() ? "" : " " + detail));
        } else if (attemptAt > 0 && "ok".equals(result)) {
            lines.add("Last " + (direction == null || direction.isEmpty() ? "sync" : direction)
                    + " attempt " + when(attemptAt) + " succeeded.");
        }
        return lines;
    }

    /** Plain-language reason for a sync failure; never a raw exception alone. */
    static String plainSyncError(Exception e) {
        String message = e == null ? "" : String.valueOf(e.getMessage());
        String lower = message.toLowerCase(Locale.US);
        if (lower.contains("unable to resolve host") || lower.contains("unknownhost")
                || lower.contains("network") || lower.contains("timeout")
                || lower.contains("timed out") || lower.contains("connect")) {
            return "Could not reach the sync service. Check the connection and"
                    + " the endpoint URL, then try again. Nothing was changed.";
        }
        if (lower.contains("401") || lower.contains("403") || lower.contains("unauthorized")
                || lower.contains("forbidden")) {
            return "The sync service refused the token. Check the token and try"
                    + " again. Nothing was changed.";
        }
        if (lower.contains("invalid trequo backup") || lower.contains("not a trequo")) {
            return "The sync service returned something that is not a readable"
                    + " Trequo backup, so it was refused. Nothing was changed.";
        }
        if (lower.contains("undo snapshot")) {
            return "The pre-restore undo snapshot could not be saved, so the"
                    + " restore was refused rather than done irreversibly."
                    + " Nothing was changed.";
        }
        return "Sync failed: " + message + " Nothing was changed on this device;"
                + " the cloud copy may or may not have been reached.";
    }

    // ------------------------------------------------------------ guided reading

    /**
     * First-time explainer (guided), shown until the first export or sync
     * is recorded, then replaced by the one-line reminder (scaffolding
     * fades). States what backup/sync does and does not do.
     */
    static List<String> guideLines(PitchCraftStore store) {
        boolean experienced = parseLong(store.get(KEY_LAST_EXPORT_AT, "")) > 0
                || CloudSyncSafety.lastSyncAt(store) > 0
                || "1".equals(store.get(KEY_GUIDE_SEEN, ""));
        List<String> lines = new ArrayList<>();
        if (experienced) {
            lines.add("Reminder: a backup replaces, it does not merge. The local"
                    + " export file includes Jugend D and player data; keep that"
                    + " file private. Secrets, the sync token and API keys are"
                    + " never in it, and cloud sync never carries player data.");
            return lines;
        }
        lines.add("How backup and sync work here");
        lines.add("Export writes one JSON file with your progress, notes, match"
                + " log, board, plans, drafts, Jugend D data and player/IDP data."
                + " You choose where it goes; the app sends it nowhere. Keep the"
                + " file private: it contains young players' first names or"
                + " nicknames. Secrets, the sync token and match-search API keys"
                + " are left out, always. Cloud sync never carries player data.");
        lines.add("Import and cloud restore replace this device's data with the"
                + " backup — they do not merge. Before anything is replaced you"
                + " see a preview of exactly what changes, and an undo snapshot"
                + " of the current data is saved first.");
        lines.add("Sync is manual: nothing uploads or downloads until you tap"
                + " Push or Restore. If the cloud copy and this device disagree,"
                + " the app stops and asks instead of overwriting either side.");
        lines.add("What this does not do: Trequo has no account and uploads"
                + " nothing by itself. Android Auto Backup may copy the main"
                + " app data (never the player file, diagnostics or secrets)"
                + " if it is enabled on this device. Without an exported file"
                + " or a pushed sync, do not rely on that copy.");
        return lines;
    }

    static void markGuideSeen(PitchCraftStore store) {
        store.put(KEY_GUIDE_SEEN, "1");
    }
}
