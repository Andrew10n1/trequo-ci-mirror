package com.pitchcraft.coach;

/* D-8 (2026-12-05): misconception bank lookup. MisconceptionBank loads the authored bank
   and returns the named misconception plus the routing payload (principle, retrieval set,
   transfer item) that P0-3/P0-6 will wire into the trainer/review paths.
   Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class MisconceptionBankTest {
    private static JSONObject bank() throws Exception {
        JSONObject m1 = new JSONObject()
                .put("id", "m1")
                .put("misconception", "Possession equals dominance")
                .put("principle", "possession-vs-threat")
                .put("retrievalSet", new JSONArray().put("xG as a quantity (S16 rung 2)"))
                .put("transferItem", "Judge dominance from the shot map, not the possession share.")
                .put("de", new JSONObject()
                        .put("misconception", "Ballbesitz ist gleich Dominanz")
                        .put("principle", "Ballbesitz gegen Gefahr")
                        .put("retrievalSet", new JSONArray().put("xG als Größe (S16 Stufe 2)"))
                        .put("transferItem", "Beurteile Dominanz an Schussbild und xG."));
        JSONObject m2 = new JSONObject()
                .put("id", "m2")
                .put("misconception", "xG equals performance")
                .put("principle", "possession-vs-threat")
                .put("retrievalSet", new JSONArray().put("game state and xG"))
                .put("transferItem", "Compare two matches with identical xG but different game state.");
        JSONObject m3 = new JSONObject()
                .put("id", "m3")
                .put("misconception", "A high press is always brave")
                .put("principle", "pressing-situational")
                .put("retrievalSet", new JSONArray().put("pressing triggers (S4 C)"))
                .put("transferItem", "0-1 up at minute 75: do you press?");
        JSONObject arr = new JSONObject().put("misconceptions", new JSONArray());
        arr.getJSONArray("misconceptions").put(m1);
        arr.getJSONArray("misconceptions").put(m2);
        arr.getJSONArray("misconceptions").put(m3);
        return arr;
    }

    @Test public void namesTheTriggeredMisconception() throws Exception {
        assertEquals("Possession equals dominance", MisconceptionBank.name(bank(), "m1"));
        assertEquals("xG equals performance", MisconceptionBank.name(bank(), "m2"));
        assertTrue("unknown id returns empty", MisconceptionBank.name(bank(), "nope").isEmpty());
    }

    @Test public void routingReturnsPrincipleAndPayload() throws Exception {
        JSONObject r = MisconceptionBank.routing(bank(), "m1");
        assertEquals("m1", r.optString("id"));
        assertEquals("possession-vs-threat", r.optString("principle"));
        assertEquals(1, r.optJSONArray("retrievalSet").length());
        assertFalse(r.optString("transferItem").isEmpty());
        // unknown id: empty principle, empty retrieval set
        JSONObject empty = MisconceptionBank.routing(bank(), "nope");
        assertTrue(empty.optString("principle").isEmpty());
        assertEquals(0, empty.optJSONArray("retrievalSet").length());
    }

    @Test public void germanRoutesDeCopyWithEnglishFallback() throws Exception {
        // Chrome-language routing: DE name/routing read the de object...
        assertEquals("Ballbesitz ist gleich Dominanz",
                MisconceptionBank.name(bank(), "m1", true));
        JSONObject de = MisconceptionBank.routing(bank(), "m1", true);
        assertEquals("Ballbesitz gegen Gefahr", de.optString("principle"));
        assertEquals("xG als Größe (S16 Stufe 2)",
                de.optJSONArray("retrievalSet").optString(0));
        assertEquals("Beurteile Dominanz an Schussbild und xG.", de.optString("transferItem"));
        // ...EN routing is unchanged (principle stays the storage slug)...
        assertEquals("possession-vs-threat",
                MisconceptionBank.routing(bank(), "m1", false).optString("principle"));
        // ...and an entry without de copy falls back to English, never blank.
        assertEquals("xG equals performance", MisconceptionBank.name(bank(), "m2", true));
        assertEquals("Compare two matches with identical xG but different game state.",
                MisconceptionBank.routing(bank(), "m2", true).optString("transferItem"));
        assertEquals("", MisconceptionBank.name(bank(), "nope", true));
    }

    @Test public void byPrincipleGroupsEntries() throws Exception {
        List<String> pvt = MisconceptionBank.byPrinciple(bank(), "possession-vs-threat");
        assertEquals(2, pvt.size());
        assertTrue(pvt.contains("m1") && pvt.contains("m2"));
        List<String> press = MisconceptionBank.byPrinciple(bank(), "pressing-situational");
        assertEquals(1, press.size());
        assertTrue(press.contains("m3"));
        assertTrue(MisconceptionBank.byPrinciple(bank(), "nope").isEmpty());
    }

    @Test public void getReturnsNullForMissing() throws Exception {
        assertNull(MisconceptionBank.get(bank(), "missing"));
        assertNotNull(MisconceptionBank.get(bank(), "m2"));
    }
}
