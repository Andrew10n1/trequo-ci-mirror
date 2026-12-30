package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Robolectric (JVM, not a device). The endpoint lives in the "pitchcraft" prefs file and survives a new store instance.
 *  The Keystore-backed token path is NOT covered here: Robolectric has no AndroidKeyStore. */
@RunWith(RobolectricTestRunner.class)
public class CoachConfigPersistenceTest {
    @Test
    public void endpointSurvivesNewStoreAndKeepsLegacyPrefsFile() {
        Context c = ApplicationProvider.getApplicationContext();
        new PitchCraftStore(c).put("coach.endpoint", "https://trequo-coach.vercel.app/api/tutor");
        assertEquals("https://trequo-coach.vercel.app/api/tutor", new PitchCraftStore(c).get("coach.endpoint", ""));
        assertEquals("https://trequo-coach.vercel.app/api/tutor",
                c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).getString("coach.endpoint", ""));
    }

    @Test
    public void emptyTokenStoresNothingSecret() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        PitchCraftStore s = new PitchCraftStore(c);
        new SecureSecretStore(c, s).put("coach.token", "");
        assertFalse("an empty token must not leave a secret in the backup-eligible store",
                s.contains("secret.coach.token"));
        assertEquals("", new SecureSecretStore(c, s).get("coach.token"));
    }

    @Test
    public void restoreKeepsEveryKeyInTheTypeTheAppReadsItAs() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        PitchCraftStore s = new PitchCraftStore(c);
        s.putInt("streak", 4);
        s.putInt("mastery.l4-28", 1);
        // A backup serialises numbers as JSON, so an int can come back as a Double.
        org.json.JSONObject data = new org.json.JSONObject();
        data.put("streak", 2.0);
        data.put("mastery.l4-28", 3.0);
        data.put("pace", 1.5);
        s.restore(new org.json.JSONObject().put("app", "Trequo").put("version", 1).put("data", data));
        // These were getInt keys: a stored Double made every later launch throw ClassCastException.
        assertEquals(2, s.getInt("streak", -1));
        assertEquals(3, s.getInt("mastery.l4-28", -1));
        assertEquals(1.5f, c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).getFloat("pace", -1f), 0.0001f);
    }
}
