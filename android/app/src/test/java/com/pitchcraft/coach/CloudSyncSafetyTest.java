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

/**
 * First tests for the cloud-sync safety guards (12 Dec 2026): the conflict
 * decision logic, the persisted pre-restore undo snapshot, corrupt-blob
 * refusal, and the snapshot/restore round-trip the sync path relies on.
 * No server is involved — the network half (CloudSyncApi push/pull against a
 * real endpoint, two devices) remains unverified by these tests.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CloudSyncSafetyTest {

    private Context context;
    private PitchCraftStore store;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        store = new PitchCraftStore(context);
    }

    // ------------------------------------------------------------ round-trip

    @Test public void snapshotRestoreRoundTripPreservesDataAndSyncKeys() throws Exception {
        store.put("match.events", "[one]");
        store.putInt("mastery.press", 3);
        store.put("sync.endpoint", "https://sync.example/trequo");
        JSONObject snapshot = store.snapshot();
        assertFalse("sync keys never ride in a snapshot",
                snapshot.optJSONObject("data").has("sync.endpoint"));

        context.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        PitchCraftStore target = new PitchCraftStore(context);
        target.put("sync.endpoint", "https://other.example/trequo");
        target.restore(new JSONObject(snapshot.toString()));
        assertEquals("[one]", target.get("match.events", null));
        assertEquals(3, target.getInt("mastery.press", 0));
        assertEquals("a restore must not wipe this device's sync endpoint",
                "https://other.example/trequo", target.get("sync.endpoint", null));
    }

    // ------------------------------------------------------------ restore decision

    @Test public void restoreAsksWhenCloudCopyIsOlderThanLastSynced() {
        assertEquals(CloudSyncSafety.Verdict.ASK_CLOUD_OLDER,
                CloudSyncSafety.restoreDecision(1_000, 2_000, 2_500, false));
    }

    @Test public void restoreAsksWhenLocalDataChangedSinceLastSync() {
        assertEquals(CloudSyncSafety.Verdict.ASK_LOCAL_CHANGED,
                CloudSyncSafety.restoreDecision(3_000, 2_000, 2_500, true));
        // Even the same cloud copy must not silently eat unsynced local changes.
        assertEquals(CloudSyncSafety.Verdict.ASK_LOCAL_CHANGED,
                CloudSyncSafety.restoreDecision(2_000, 2_000, 2_500, true));
    }

    @Test public void restoreAsksWhenCloudAgeUnknownButBaselineExists() {
        assertEquals(CloudSyncSafety.Verdict.ASK_UNKNOWN_CLOUD_AGE,
                CloudSyncSafety.restoreDecision(0, 2_000, 2_500, false));
    }

    @Test public void restoreProceedsForNewerCloudAndUnchangedLocal() {
        assertEquals(CloudSyncSafety.Verdict.PROCEED,
                CloudSyncSafety.restoreDecision(3_000, 2_000, 2_500, false));
        // First sync ever: the existing confirm dialog is the gate.
        assertEquals(CloudSyncSafety.Verdict.PROCEED,
                CloudSyncSafety.restoreDecision(3_000, 0, 0, false));
        assertEquals(CloudSyncSafety.Verdict.PROCEED,
                CloudSyncSafety.restoreDecision(0, 0, 0, false));
    }

    // ------------------------------------------------------------ push decision

    @Test public void pushAsksBeforeOverwritingAnUnseenCloudCopy() {
        // Another device pushed since this device last synced.
        assertEquals(CloudSyncSafety.Verdict.ASK_CLOUD_UNSEEN,
                CloudSyncSafety.pushDecision(3_000, 2_000, 2_500));
        // Cloud copy exists but this device has never synced.
        assertEquals(CloudSyncSafety.Verdict.ASK_CLOUD_UNSEEN,
                CloudSyncSafety.pushDecision(3_000, 0, 0));
        // Cloud copy was rolled back behind the last synced copy.
        assertEquals(CloudSyncSafety.Verdict.ASK_CLOUD_OLDER,
                CloudSyncSafety.pushDecision(1_000, 2_000, 2_500));
        // The cloud copy is exactly the one last synced from here.
        assertEquals(CloudSyncSafety.Verdict.PROCEED,
                CloudSyncSafety.pushDecision(2_000, 2_000, 2_500));
    }

    // ------------------------------------------------------------ fingerprint

    @Test public void fingerprintTracksDataChangesNotSyncState() throws Exception {
        store.put("quiz.l1", "taken");
        CloudSyncSafety.recordSync(store, 2_000, store.snapshot().optJSONObject("data"));
        assertFalse(CloudSyncSafety.localChangedSinceSync(store));
        assertEquals(2_000, CloudSyncSafety.lastCloudExported(store));
        assertTrue(CloudSyncSafety.lastSyncAt(store) > 0);

        store.put("sync.endpoint", "https://sync.example/trequo");
        assertFalse("recording sync state must not look like a data change",
                CloudSyncSafety.localChangedSinceSync(store));

        store.put("quiz.l1", "retaken");
        assertTrue(CloudSyncSafety.localChangedSinceSync(store));
    }

    // ------------------------------------------------------------ undo snapshot

    @Test public void cloudRestoreTakesPersistedUndoSnapshotThatSurvivesProcessDeath() throws Exception {
        store.put("match.events", "[local]");
        JSONObject cloud = new JSONObject()
                .put("app", "Trequo").put("version", 1).put("exported", 5_000)
                .put("data", new JSONObject().put("match.events", "[cloud]"));

        CloudSyncSafety.restoreCloudBackup(store, cloud);
        assertEquals("[cloud]", store.get("match.events", null));
        assertEquals(5_000, CloudSyncSafety.lastCloudExported(store));
        assertFalse("restored data is the new sync baseline",
                CloudSyncSafety.localChangedSinceSync(store));

        // Process death: a fresh store object over the same preferences must
        // still see and apply the undo snapshot.
        PitchCraftStore afterDeath = new PitchCraftStore(context);
        assertTrue(BackupActions.canUndo(afterDeath));
        assertEquals("cloud restore", BackupActions.undoSource(afterDeath));
        String message = BackupActions.undo(afterDeath);
        assertTrue(message, message.startsWith("Undone"));
        assertEquals("[local]", afterDeath.get("match.events", null));
        assertFalse(BackupActions.canUndo(afterDeath));
    }

    @Test public void undoSnapshotNeverRidesInsideASnapshot() throws Exception {
        store.put("match.events", "[local]");
        assertTrue(BackupActions.saveUndo(store, "cloud restore"));
        JSONObject snapshot = store.snapshot();
        assertFalse(snapshot.optJSONObject("data").has(BackupActions.KEY_UNDO));
        // And a restore must not wipe the undo snapshot it may need afterwards.
        store.restore(new JSONObject().put("app", "Trequo").put("version", 1)
                .put("exported", 6_000)
                .put("data", new JSONObject().put("match.events", "[other]")));
        assertTrue(BackupActions.canUndo(store));
    }

    // ------------------------------------------------------------ corrupt blob

    @Test public void corruptCloudBlobIsRefusedAndTouchesNothing() throws Exception {
        store.put("match.events", "[kept]");
        assertTrue(BackupActions.saveUndo(store, "import"));
        String undoBefore = store.get(BackupActions.KEY_UNDO, null);

        String[] corrupt = {
                "{\"app\":\"SomethingElse\",\"data\":{}}",
                "{\"app\":\"Trequo\"}",
                "{\"app\":\"Trequo\",\"data\":\"not-an-object\"}",
                "{\"app\":null,\"data\":{}}",
                "{\"app\":\"Trequo\",\"exported\":\"yesterday\",\"data\":{}}",
                "{\"app\":\"Trequo\",\"exported\":-5,\"data\":{}}",
        };
        for (String blob : corrupt) {
            JSONObject parsed = new JSONObject(blob);
            assertFalse(blob, CloudSyncSafety.isValidBackup(parsed));
            try {
                CloudSyncSafety.restoreCloudBackup(store, parsed);
                fail("corrupt blob must be refused: " + blob);
            } catch (org.json.JSONException expected) {
                // refused
            }
            assertEquals("a refused restore must not touch local data",
                    "[kept]", store.get("match.events", null));
            assertEquals("a refused restore must not clobber the earlier undo snapshot",
                    undoBefore, store.get(BackupActions.KEY_UNDO, null));
        }
        assertFalse(CloudSyncSafety.isValidBackup(null));
    }

    @Test public void validBlobWithoutExportedTimeIsAcceptedButAgeUnknown() throws Exception {
        JSONObject legacy = new JSONObject("{\"app\":\"PitchCraft\",\"data\":{\"a\":\"b\"}}");
        assertTrue(CloudSyncSafety.isValidBackup(legacy));
        assertEquals(0, CloudSyncSafety.exportedAt(legacy));
    }
}
