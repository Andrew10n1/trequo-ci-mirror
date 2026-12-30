package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * Backup health + honest sync status logic (12 Dec 2026, Wave 3 W8):
 * healthy requires export AND a passed check after it; sync wording never
 * claims more than was recorded on this device; a conflict pause stays
 * visible; offline is reported as offline.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BackupHealthTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final long DAY = 24L * 60 * 60 * 1000;

    private PitchCraftStore store;

    @Before public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        store = new PitchCraftStore(context);
    }

    @Test public void healthStates() {
        assertEquals(BackupHealth.Health.NEVER, BackupHealth.health(NOW, 0, 0, false));
        assertEquals(BackupHealth.Health.EXPORTED_UNCHECKED,
                BackupHealth.health(NOW, NOW - DAY, 0, false));
        assertEquals(BackupHealth.Health.EXPORTED_UNCHECKED,
                BackupHealth.health(NOW, NOW - DAY, NOW - 2 * DAY, true));
        assertEquals(BackupHealth.Health.HEALTHY,
                BackupHealth.health(NOW, NOW - DAY, NOW - DAY / 2, true));
        assertEquals(BackupHealth.Health.STALE,
                BackupHealth.health(NOW, NOW - 31 * DAY, NOW - 30 * DAY, true));
        assertEquals(BackupHealth.Health.FAILED,
                BackupHealth.health(NOW, NOW - DAY, NOW - DAY / 2, false));
    }

    @Test public void healthCardNeverAndHealthyWording() throws Exception {
        List<String> never = BackupHealth.healthLines(store, NOW, 2048);
        assertTrue(never.get(0).contains("never backed up"));
        assertTrue(never.toString().contains("2.0 KB"));

        store.put("match.note", "x");
        JSONObject snapshot = store.snapshot();
        BackupHealth.recordExport(store, snapshot, 1234);
        List<String> unchecked = BackupHealth.healthLines(
                store, System.currentTimeMillis(), 1234);
        assertTrue(unchecked.get(0).contains("not yet restore-tested"));

        String detail = BackupHealth.runHealthCheck(store);
        assertTrue(detail, detail.contains("Restore test passed"));
        assertTrue(detail.contains("Nothing was applied"));
        List<String> healthy = BackupHealth.healthLines(
                store, System.currentTimeMillis(), 1234);
        assertTrue(healthy.get(0).contains("healthy"));
        assertTrue(healthy.toString().contains("only you can check"));
    }

    @Test public void healthCheckFailsOnDamagedUndoSnapshot() throws Exception {
        store.put("match.note", "x");
        store.put(BackupActions.KEY_UNDO, "not json at all");
        String detail = BackupHealth.runHealthCheck(store);
        assertTrue(detail, detail.contains("undo snapshot is damaged"));
        assertEquals("0", store.get(BackupHealth.KEY_LAST_CHECK_OK, ""));
        assertEquals("check must not mutate data", "x", store.get("match.note", null));
    }

    @Test public void syncStatusNeverClaimsUnrecordedSync() {
        List<String> lines = BackupHealth.syncStatusLines(store, true, false);
        assertTrue(lines.toString().contains("Never synced from this device"));
        assertFalse(lines.toString().contains("Up to date"));
    }

    @Test public void syncStatusUpToDateOnlyWithBaselineAndNoLocalChange() throws Exception {
        store.put("match.note", "x");
        CloudSyncSafety.recordSync(store, 1000, store.snapshot().optJSONObject("data"));
        List<String> ok = BackupHealth.syncStatusLines(store, true, false);
        assertTrue(ok.toString().contains("Up to date as of the last sync recorded"));
        List<String> changed = BackupHealth.syncStatusLines(store, true, true);
        assertTrue(changed.toString().contains("not up to date"));
        assertFalse(changed.toString().contains("Up to date as of"));
    }

    @Test public void syncStatusShowsConflictAndOfflineHonestly() {
        BackupHealth.recordSyncAttempt(store, "restore", "conflict",
                "The cloud copy is older than the copy this device last synced.");
        List<String> lines = BackupHealth.syncStatusLines(store, false, false);
        assertTrue(lines.get(0).contains("Offline right now"));
        assertTrue(lines.toString().contains("paused for your decision (conflict guard)"));
        assertTrue(lines.toString().contains("cloud copy is older"));
    }

    @Test public void plainSyncErrors() {
        assertTrue(BackupHealth.plainSyncError(new Exception("Unable to resolve host x"))
                .contains("Could not reach the sync service"));
        assertTrue(BackupHealth.plainSyncError(new Exception("HTTP 401"))
                .contains("refused the token"));
        assertTrue(BackupHealth.plainSyncError(
                new Exception("Sync service returned an invalid Trequo backup."))
                .contains("refused"));
        assertTrue(BackupHealth.plainSyncError(new Exception("boom"))
                .contains("Nothing was changed"));
    }

    @Test public void guideFadesAfterFirstExport() throws Exception {
        List<String> guide = BackupHealth.guideLines(store);
        assertTrue(guide.toString().contains("How backup and sync work here"));
        assertTrue(guide.toString().contains("does not do"));
        store.put("match.note", "x");
        BackupHealth.recordExport(store, store.snapshot(), 10);
        List<String> faded = BackupHealth.guideLines(store);
        assertEquals(1, faded.size());
        assertTrue(faded.get(0).startsWith("Reminder:"));
    }

    @Test public void healthKeysNeverRideInSnapshot() throws Exception {
        store.put("match.note", "x");
        BackupHealth.recordExport(store, store.snapshot(), 10);
        BackupHealth.recordSyncAttempt(store, "push", "ok", "");
        JSONObject data = store.snapshot().optJSONObject("data");
        assertFalse(data.has(BackupHealth.KEY_LAST_EXPORT_AT));
        assertFalse(data.has(BackupHealth.KEY_LAST_RESULT));
    }
}
