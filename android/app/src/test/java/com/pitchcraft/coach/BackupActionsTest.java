package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class BackupActionsTest {

    private static final Uri DOC = Uri.parse("content://docs/backup");

    private Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private ByteArrayOutputStream out(Activity a) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Shadows.shadowOf(a.getContentResolver()).registerOutputStream(DOC, out);
        return out;
    }

    private void in(Activity a, byte[] bytes) {
        Shadows.shadowOf(a.getContentResolver()).registerInputStream(DOC, new ByteArrayInputStream(bytes));
    }

    /** Confirms the import preview the way a user does: press "Import and replace". */
    private void confirmPreview() {
        assertNotNull("the import must be previewed before anything is applied",
                HubSmokeSupport.latestSheet());
        HubSmokeSupport.tapSheet("Import and replace");
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test public void exportWritesTheSnapshotAndNeverTheSyncToken() {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore store = new PitchCraftStore(c);
        store.put("sync.token", "s3cret");
        store.put("match.events", "[]");
        Activity a = activity();
        ByteArrayOutputStream written = out(a);
        String saved = BackupActions.write(a, store, DOC);
        assertTrue(saved, saved.startsWith("Backup saved"));
        assertTrue("the export must name the restore test that proves the file",
                saved.contains("restore test"));
        String json = written.toString();
        assertFalse("a backup must never carry the sync token", json.contains("s3cret"));
        assertTrue(json.contains("match.events"));
    }

    @Test public void importRefusesSomethingThatIsNotATrequoBackup() {
        PitchCraftStore store = new PitchCraftStore(RuntimeEnvironment.getApplication());
        store.put("match.events", "[kept]");
        Activity a = activity();
        in(a, "{\"app\":\"SomethingElse\"}".getBytes());
        String message = BackupActions.read(a, store, DOC);
        assertTrue(message, message.contains("not a Trequo backup"));
        assertEquals("a refused import must not touch local data", "[kept]", store.get("match.events", null));
    }

    @Test public void importReplacesLocalDataFromAValidBackup() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore source = new PitchCraftStore(c);
        source.put("match.events", "[one]");
        byte[] snapshot = source.snapshot().toString().getBytes("UTF-8");

        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        PitchCraftStore target = new PitchCraftStore(c);
        Activity a = activity();
        in(a, snapshot);
        assertNull("a previewed import must not report as already applied",
                BackupActions.read(a, target, DOC));
        assertNull("nothing may change locally until the preview is confirmed",
                target.get("match.events", null));
        confirmPreview();
        assertEquals("[one]", target.get("match.events", null));
    }

    @Test public void importRefusesAnUnsupportedOrMissingBackupVersion() throws Exception {
        // FP-15: restore() validates the version snapshot() stamps. A future
        // format (or a file with no version at all) must fail loudly and leave
        // local data untouched, never be silently misread.
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        PitchCraftStore store = new PitchCraftStore(c);
        store.put("match.events", "[kept]");
        Activity future = activity();
        in(future, ("{\"app\":\"Trequo\",\"version\":2,\"exported\":0,"
                + "\"data\":{\"match.events\":\"[future]\"}}").getBytes("UTF-8"));
        String message = BackupActions.read(future, store, DOC);
        assertTrue(message, message.contains("newer format (version 2)"));
        assertEquals("[kept]", store.get("match.events", null));

        Activity unversioned = activity();
        in(unversioned, ("{\"app\":\"Trequo\",\"exported\":0,"
                + "\"data\":{\"match.events\":\"[unversioned]\"}}").getBytes("UTF-8"));
        assertTrue(BackupActions.read(unversioned, store, DOC).contains("not a Trequo backup"));
        assertEquals("[kept]", store.get("match.events", null));
    }

    @Test public void importRefusesAnEmptyOrOversizedFile() {
        PitchCraftStore store = new PitchCraftStore(RuntimeEnvironment.getApplication());
        Activity empty = activity();
        in(empty, new byte[0]);
        assertTrue(BackupActions.read(empty, store, DOC).contains("empty"));

        Activity big = activity();
        in(big, new byte[9 * 1024 * 1024]);
        assertTrue(BackupActions.read(big, store, DOC).contains("too large"));
    }

    @Test public void importSkipsNullAndNonScalarValuesAndKeepsTheirLocalCopy() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        PitchCraftStore store = new PitchCraftStore(c);
        store.put("quiz.l1", "taken");
        store.put("keep.me", "local");
        store.put("gone.key", "local");
        Activity a = activity();
        String backup = "{\"app\":\"Trequo\",\"version\":1,\"exported\":0,\"data\":{"
                + "\"quiz.l1\":null,"
                + "\"keep.me\":\"from-backup\","
                + "\"nested\":{\"a\":1},"
                + "\"list\":[1,2],"
                + "\"good.key\":\"good\"}}";
        in(a, backup.getBytes("UTF-8"));
        assertNull(BackupActions.read(a, store, DOC));
        assertEquals("a preview must not touch local data", "taken", store.get("quiz.l1", null));
        confirmPreview();
        assertEquals("a null backup value must not overwrite the local value with the literal string \"null\"",
                "taken", store.get("quiz.l1", null));
        assertEquals("from-backup", store.get("keep.me", null));
        assertEquals("good", store.get("good.key", null));
        assertNull("an object backup value for a key with no local copy must stay absent",
                store.get("nested", null));
        assertNull("an array backup value for a key with no local copy must stay absent",
                store.get("list", null));
        assertNull("keys absent from the backup are still removed by a restore",
                store.get("gone.key", null));
    }

    @Test public void importSkipsNullForAnIntKeyAndKeepsTheLocalNumber() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        PitchCraftStore store = new PitchCraftStore(c);
        store.putInt("mastery.press", 3);
        Activity a = activity();
        String backup = "{\"app\":\"Trequo\",\"version\":1,\"exported\":0,\"data\":{\"mastery.press\":null}}";
        in(a, backup.getBytes("UTF-8"));
        assertNull(BackupActions.read(a, store, DOC));
        assertEquals("a preview must not touch local data", 3, store.getInt("mastery.press", 0));
        confirmPreview();
        assertEquals("a null backup value must not turn a stored number into the string \"null\"",
                3, store.getInt("mastery.press", 0));
    }
}
