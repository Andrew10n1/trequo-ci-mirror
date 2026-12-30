package com.pitchcraft.coach;

/**
 * Profile/utility honesty logic for P6 (ROUTE-P4-P7-SPEC.md
 * section 4): pure rules behind ProfileHub/SettingsScreen binding.
 * Utility = prompt feedback only; this model owns what may be
 * claimed, never how it animates.
 *
 * <p>Rules encoded: real counts only -- zero is shown as zero with
 * the one real next action, never hidden or inflated; missing
 * figures are Unavailable with no number (no invented ratings,
 * load or development values); sync status comes only from real
 * records (CloudSyncSafety lastSyncAt/lastCloudExported) -- no
 * fake success, no invented timestamp, conflict names both versions
 * and waits for the user, nothing silently overwritten; offline
 * sync is queued with local data explicitly safe; destructive
 * actions confirm naming exactly what is lost, or offer undo, and
 * confirm is idempotent (recorded once).
 *
 * <p>Never reads or stores the sync/Coach K credential. Pure Java.
 */
final class ProfileUtilityModel {

    private ProfileUtilityModel() {}

    /** Evidence count line: zero stays zero, next action named. */
    static String countLine(String label, int count, String nextAction) {
        String name = label == null || label.isEmpty() ? "Entries" : label;
        int n = Math.max(0, count);
        if (n == 0) {
            return name + ": 0. " + (nextAction == null || nextAction.isEmpty()
                    ? "Nothing recorded yet." : nextAction);
        }
        return name + ": " + n + ".";
    }

    /** A figure that does not exist is Unavailable, with no number attached. */
    static String figureLine(String label, Double value, String unit) {
        String name = label == null || label.isEmpty() ? "Figure" : label;
        if (value == null || value.isNaN() || value.isInfinite()) {
            return name + ": Unavailable.";
        }
        String u = unit == null || unit.isEmpty() ? "" : " " + unit;
        return name + ": " + trimNumber(value) + u + ".";
    }

    private static String trimNumber(double v) {
        if (v == Math.rint(v)) return Long.toString(Math.round(v));
        return Double.toString(v);
    }

    // -- Sync status: real records only. --

    enum SyncPhase { NEVER_SYNCED, SYNCED, QUEUED_OFFLINE, SYNCING, CONFLICT, FAILED }

    static final class SyncStatus {
        final SyncPhase phase;
        final long lastSyncAtMs; // 0 = never; only ever a recorded value
        final String detail;

        SyncStatus(SyncPhase phase, long lastSyncAtMs, String detail) {
            this.phase = phase;
            this.lastSyncAtMs = Math.max(0L, lastSyncAtMs);
            this.detail = detail == null ? "" : detail;
        }

        /**
         * Status sentence. A timestamp is claimed only when a real
         * record exists (lastSyncAtMs &gt; 0 from CloudSyncSafety);
         * QUEUED/FAILED always state local data is safe.
         */
        String line() {
            switch (phase) {
                case NEVER_SYNCED:
                    return "Never synced. Your data is on this device only.";
                case SYNCED:
                    return lastSyncAtMs > 0
                            ? "Synced. Last sync recorded on this device."
                            : "Synced.";
                case QUEUED_OFFLINE:
                    return "Offline. Changes are queued and will sync when "
                            + "you are back online. Local data is safe.";
                case SYNCING:
                    return "Syncing.";
                case CONFLICT:
                    return "Sync conflict: this device and the cloud copy "
                            + "both changed. Choose which to keep; nothing "
                            + "has been overwritten.";
                case FAILED:
                default:
                    return "Sync failed" + (detail.isEmpty() ? "." : ": " + detail)
                            + " Local data is safe. You can retry.";
            }
        }
    }

    /**
     * Derive phase from recorded facts only. Conflict (both sides
     * changed since the recorded sync) outranks everything except an
     * in-flight sync; offline with unsynced changes queues, never
     * pretends success.
     */
    static SyncStatus deriveSync(boolean online, boolean syncing,
                                 boolean localChanged, boolean cloudChanged,
                                 long lastSyncAtMs, String failureDetail) {
        if (syncing) return new SyncStatus(SyncPhase.SYNCING, lastSyncAtMs, "");
        if (failureDetail != null && !failureDetail.isEmpty()) {
            return new SyncStatus(SyncPhase.FAILED, lastSyncAtMs, failureDetail);
        }
        if (localChanged && cloudChanged) {
            return new SyncStatus(SyncPhase.CONFLICT, lastSyncAtMs, "");
        }
        if (!online && localChanged) {
            return new SyncStatus(SyncPhase.QUEUED_OFFLINE, lastSyncAtMs, "");
        }
        if (lastSyncAtMs <= 0) {
            return new SyncStatus(SyncPhase.NEVER_SYNCED, 0, "");
        }
        return new SyncStatus(SyncPhase.SYNCED, lastSyncAtMs, "");
    }

    /**
     * Destructive-action gate (delete note/player, reset/clear data,
     * discard draft): confirm names exactly what is lost; undo keeps
     * the previous value; confirming twice records once.
     */
    static final class DestructiveGate {
        private final String whatIsLost;
        private boolean confirmed;
        private boolean undone;

        DestructiveGate(String whatIsLost) {
            this.whatIsLost = whatIsLost == null || whatIsLost.isEmpty()
                    ? "This cannot be undone." : whatIsLost;
        }

        String confirmPrompt() { return whatIsLost; }
        boolean isConfirmed() { return confirmed && !undone; }
        boolean isUndone() { return undone; }

        /** Idempotent: second confirm is ignored, recorded once. */
        boolean confirm() {
            if (confirmed) return false;
            confirmed = true;
            undone = false;
            return true;
        }

        /** Undo only after confirm; restores the pre-action state upstream. */
        boolean undo() {
            if (!confirmed || undone) return false;
            undone = true;
            return true;
        }
    }

    /** Settings toggle/choice: applies immediately, announced, reversible. */
    static String settingAppliedLine(String label, String value) {
        String name = label == null || label.isEmpty() ? "Setting" : label;
        String v = value == null || value.isEmpty() ? "updated" : value;
        return name + ": " + v + ".";
    }
}
