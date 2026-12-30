package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/* The bundled translations/djugend.json maps a real D-Jugend drill to the English fields the sheet shows. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendDrillAssetTest {

    @Test
    public void bundledFileMapsARealDrillToEnglishFields() {
        MainActivity a = HubSmokeSupport.boot();
        JSONObject root = TranslationAssets.load(a, DJugendLanguage.FILE);
        assertTrue("bundled file has the drills map", root.optJSONObject("drills") != null);
        JSONObject mapped = DJugendLanguage.drillTranslations(root, "wein-2v2-four-goals");
        JSONObject en = mapped.optJSONObject("wein-2v2-four-goals").optJSONObject("en");
        assertEquals("2 v 2 to four goals", en.optString("title"));
        assertFalse(en.optString("claim").isEmpty());
        assertFalse(en.optString("setup").isEmpty());
        assertTrue(en.optString("points").startsWith("\u2022 "));
    }
}
