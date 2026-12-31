package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Data-loss fix 2026-12-31: corrupt JSON quarantine + complete local backup. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DataLossFixTest {

    private PitchCraftStore store() {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().clear().commit();
        c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().clear().commit();
        return new PitchCraftStore(c);
    }

    @Test public void corruptArrayIsQuarantinedBeforeOverwrite() {
        PitchCraftStore store = store();
        store.put("notebook.entries", "[{\"text\":\"keep me\"");
        assertEquals(0, store.getArray("notebook.entries").length());
        store.put("notebook.entries", "[]");
        boolean found = false;
        for (String key : store.keys()) {
            if (key.startsWith("backup.corrupt.notebook.entries.")
                    && store.get(key, "").contains("keep me")) found = true;
        }
        assertTrue("corrupt original must survive in quarantine", found);
        assertNotNull(store.getArrayStrict("notebook.entries"));
        store.put("chain.state", "{broken");
        assertNull("strict read refuses corrupt object", store.getObjectStrict("chain.state"));
    }

    @Test public void completeBackupCarriesJugendAndPlayerDataCloudDoesNot() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore store = store();
        store.put("djugend.observation.x", "note");
        store.put("draft.note", "unsent");
        store.put("sync.token", "secret-token");
        c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .edit().putString("data.v1", "{\"players\":[{\"alias\":\"Ben\"}]}").commit();

        JSONObject cloud = store.snapshot();
        assertFalse(cloud.toString().contains("Ben"));
        assertFalse(cloud.toString().contains("unsent"));

        JSONObject complete = store.snapshotComplete();
        assertTrue(complete.optBoolean("complete"));
        assertTrue(complete.toString().contains("Ben"));
        assertTrue(complete.toString().contains("unsent"));
        assertFalse("secrets never ride", complete.toString().contains("secret-token"));

        // Wipe and restore complete: player data returns.
        store.put("djugend.observation.x", "changed");
        c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .edit().clear().commit();
        store.restore(complete);
        assertEquals("note", store.get("djugend.observation.x", ""));
        assertTrue(c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .getString("data.v1", "").contains("Ben"));

        // Older/cloud backup must not wipe player data it does not carry.
        store.restore(cloud);
        assertTrue(c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .getString("data.v1", "").contains("Ben"));
    }

    @Test public void restoreQuarantinesCorruptLocalValuesBeforeWipe()
            throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore store = store();
        store.put("notebook.entries", "[{\"text\":\"only copy\"");
        c.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .edit().putString("data.v1", "{\"players\":[{\"alias\":\"Ben\"")
                .commit();
        JSONObject complete = new JSONObject()
                .put("app", "Trequo").put("version", 1)
                .put("complete", true)
                .put("data", new JSONObject().put("other", "x"))
                .put("playerData", new JSONObject());
        store.restore(complete);
        boolean mainKept = false;
        for (String key : store.keys()) {
            if (key.startsWith("backup.corrupt.notebook.entries.")
                    && store.get(key, "").contains("only copy")) {
                mainKept = true;
            }
        }
        assertTrue("restore wipe must quarantine corrupt main value",
                mainKept);
        boolean playerKept = false;
        for (java.util.Map.Entry<String, ?> e : c
                .getSharedPreferences("pitchcraft_playerdev",
                        Context.MODE_PRIVATE).getAll().entrySet()) {
            if (e.getKey().startsWith("backup.corrupt.data.v1.")
                    && String.valueOf(e.getValue()).contains("Ben")) {
                playerKept = true;
            }
        }
        assertTrue("restore wipe must quarantine corrupt player value",
                playerKept);
    }
}
