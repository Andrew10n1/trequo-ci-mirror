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
 * Import preview, corrupt/incompatible refusal and restore dry run
 * (12 Dec 2026, Wave 3 W8). The preview must mirror restore semantics:
 * replace (never merge), protected keys refused, non-scalar values skipped
 * with the local value kept. Preview/dry-run must never mutate the store,
 * so cancelling leaves state untouched.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BackupPreviewTest {

    private PitchCraftStore store;

    @Before public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        store = new PitchCraftStore(context);
    }

    private static JSONObject backup(String dataJson) throws Exception {
        return new JSONObject("{\"app\":\"Trequo\",\"version\":1,\"exported\":1700000000000,"
                + "\"data\":" + dataJson + "}");
    }

    @Test public void previewCountsReplacedNewRemovedUnchangedAndPerStore() throws Exception {
        JSONObject current = new JSONObject()
                .put("match.events", "[1,2,3]")
                .put("match.note", "old")
                .put("plan.week", "[1]")
                .put("mastery.press", 3);
        JSONObject incoming = backup("{\"match.events\":\"[1,2]\",\"match.note\":\"old\","
                + "\"mastery.press\":4,\"board.shape\":\"4-3-3\"}");
        BackupPreview.Preview p = BackupPreview.compute(current, incoming);
        assertEquals("match.events and mastery.press differ", 2, p.overwritten);
        assertEquals(1, p.unchanged);            // match.note
        assertEquals(1, p.added);                // board.shape
        assertEquals(1, p.removed);              // plan.week absent -> deleted by restore
        assertEquals(1700000000000L, p.exportedAt);
        for (BackupPreview.StoreLine line : p.stores) {
            if (line.store.equals("match")) {
                assertEquals(4, line.before);    // 3 events + 1 note
                assertEquals(3, line.after);     // 2 events + 1 note
            }
            if (line.store.equals("plan")) {
                assertEquals(1, line.before);
                assertEquals(0, line.after);
            }
        }
        String text = BackupPreview.describeText(p, "This backup");
        assertTrue(text.contains("Nothing is merged"));
        assertTrue(text.contains("Cancelling changes nothing"));
    }

    @Test public void previewRefusesProtectedAndNonScalarEntries() throws Exception {
        JSONObject current = new JSONObject().put("match.note", "keep me");
        JSONObject incoming = backup("{\"secret.token\":\"x\",\"sync.endpoint\":\"https://e\","
                + "\"draft.note\":\"d\",\"backup.undo\":\"u\","
                + "\"match.note\":{\"nested\":true},\"plan.week\":null}");
        BackupPreview.Preview p = BackupPreview.compute(current, incoming);
        assertEquals(4, p.refusedProtected);
        assertEquals(2, p.refusedNonScalar);     // object + JSON null
        assertEquals(1, p.keptLocalForRefused);  // match.note kept
        assertEquals(0, p.overwritten);
        assertEquals(0, p.removed);
        assertFalse(p.changesAnything());
    }

    @Test public void corruptAndIncompatibleBackupsRefusedWithReason() throws Exception {
        assertNotNull(BackupPreview.refusalReason(null));
        assertTrue(BackupPreview.refusalReason(new JSONObject("{\"app\":\"Other\",\"data\":{}}"))
                .contains("not a Trequo backup"));
        // JSON-null app: optString would read "null" on Android; must still refuse.
        assertNotNull(BackupPreview.refusalReason(
                new JSONObject("{\"app\":null,\"data\":{}}")));
        assertTrue(BackupPreview.refusalReason(new JSONObject("{\"app\":\"Trequo\"}"))
                .contains("damaged"));
        assertTrue(BackupPreview.refusalReason(new JSONObject(
                "{\"app\":\"Trequo\",\"data\":[],\"exported\":1}")).contains("damaged"));
        assertTrue(BackupPreview.refusalReason(new JSONObject(
                "{\"app\":\"Trequo\",\"data\":{},\"exported\":\"yesterday\"}"))
                .contains("export time"));
        assertTrue(BackupPreview.refusalReason(new JSONObject(
                "{\"app\":\"Trequo\",\"data\":{},\"exported\":-5}")).contains("export time"));
        String newer = BackupPreview.refusalReason(new JSONObject(
                "{\"app\":\"Trequo\",\"version\":99,\"data\":{}}"));
        assertTrue(newer.contains("newer format"));
        assertTrue(newer.contains("nothing was imported"));
        assertNull(BackupPreview.refusalReason(backup("{}")));
        // Legacy backup without version/exported is still acceptable.
        assertNull(BackupPreview.refusalReason(
                new JSONObject("{\"app\":\"PitchCraft\",\"data\":{}}")));
    }

    @Test public void dryRunValidatesWithoutMutatingStore() throws Exception {
        store.put("match.note", "before");
        store.put("sync.endpoint", "https://sync.example/trequo");
        String fingerprintBefore = CloudSyncSafety.fingerprint(
                store.snapshot().optJSONObject("data"));
        JSONObject incoming = backup("{\"match.note\":\"after\",\"plan.week\":\"[1,2]\"}");
        BackupPreview.DryRun result = BackupPreview.dryRun(
                store.snapshot().optJSONObject("data"), incoming);
        assertTrue(result.detail, result.ok);
        assertFalse(result.fingerprint.isEmpty());
        assertEquals("dry run must not mutate", "before", store.get("match.note", null));
        assertEquals(fingerprintBefore, CloudSyncSafety.fingerprint(
                store.snapshot().optJSONObject("data")));
        assertFalse("no undo snapshot created by a dry run", BackupActions.canUndo(store));
    }

    @Test public void dryRunRefusesCorruptBackupWithoutMutating() throws Exception {
        store.put("match.note", "before");
        BackupPreview.DryRun result = BackupPreview.dryRun(
                store.snapshot().optJSONObject("data"),
                new JSONObject("{\"app\":\"Trequo\",\"version\":99,\"data\":{}}"));
        assertFalse(result.ok);
        assertEquals("before", store.get("match.note", null));
    }

    @Test public void applyImportRefusesCorruptAndKeepsUndoIntact() throws Exception {
        store.put("match.note", "current");
        assertTrue(BackupActions.saveUndo(store, "import"));
        String undoBefore = store.get(BackupActions.KEY_UNDO, "");
        String message = BackupActions.applyImport(store,
                new JSONObject("{\"app\":\"Other\",\"data\":{}}"));
        assertTrue(message.contains("nothing was imported"));
        assertEquals("current", store.get("match.note", null));
        assertEquals("refused import must not clobber undo",
                undoBefore, store.get(BackupActions.KEY_UNDO, ""));
    }

    @Test public void applyImportReplacesAndRecordsImport() throws Exception {
        store.put("match.note", "old");
        store.put("plan.week", "[1]");
        String message = BackupActions.applyImport(store,
                backup("{\"match.note\":\"new\"}"));
        assertTrue(message, message.startsWith("Backup imported"));
        assertEquals("new", store.get("match.note", null));
        assertNull("absent key removed by replace", store.get("plan.week", null));
        assertTrue(BackupActions.canUndo(store));
        assertFalse(store.get(BackupHealth.KEY_LAST_IMPORT_AT, "").isEmpty());
    }
}
