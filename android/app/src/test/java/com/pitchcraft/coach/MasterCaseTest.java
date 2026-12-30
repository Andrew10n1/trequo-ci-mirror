package com.pitchcraft.coach;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MasterCaseTest {

    private static JSONObject valid() throws Exception {
        return new JSONObject()
                .put("id", "mc-1")
                .put("matchId", 8658L)
                .put("minute", 64)
                .put("second", 36)
                .put("eventId", "event-1")
                .put("title", "The fourth goal")
                .put("prompt", "What happened next?")
                .put("options", new org.json.JSONArray().put("Shot").put("Cross").put("Recycle"))
                .put("correctIndex", 0)
                .put("actualOutcome", "A shot from 26 metres.")
                .put("locator", "StatsBomb match 8658, event event-1 (64:36)")
                .put("transferTask", "Judge the decision, not the result.")
                .put("xg", 0.0449);
    }

    @Test public void aCompleteCaseParsesAndKeepsItsEvidence() throws Exception {
        MasterCase.Case c = MasterCase.parse(valid());
        assertNotNull(c);
        assertTrue(c.shippable());
        assertTrue(c.isCorrect(0));
        assertFalse(c.isCorrect(1));
        assertTrue(c.outcomeLine().contains("0.045"));
        assertTrue(c.outcomeLine().contains("8658"));
    }

    @Test public void aCaseWithoutAnActualOutcomeIsNotShippable() throws Exception {
        assertNull(MasterCase.parse(valid().put("actualOutcome", "")));
        assertNull(MasterCase.parse(valid().put("eventId", " ")));
        assertNull(MasterCase.parse(valid().put("locator", "Somewhere in the final")));
        assertNull(MasterCase.parse(valid().put("correctIndex", 7)));
        assertNull(MasterCase.parse(valid().put("transferTask", "")));
        assertNull(MasterCase.parse(valid().put("options", new org.json.JSONArray().put("Only one"))));
        assertNull(MasterCase.parse(null));
    }

    @Test public void loadingSkipsBadCasesInsteadOfPatchingThem() throws Exception {
        JSONObject good = valid();
        JSONObject bad = valid().put("id", "mc-2").put("actualOutcome", "");
        JSONObject file = new JSONObject().put("cases", new org.json.JSONArray().put(good).put(bad));
        List<MasterCase.Case> cases = MasterCase.load(file.toString());
        assertEquals(1, cases.size());
        assertEquals("mc-1", cases.get(0).id);

        assertTrue(MasterCase.load("not json").isEmpty());
        assertTrue(MasterCase.load("{}").isEmpty());
        assertTrue(MasterCase.load(null).isEmpty());
    }

    @Test public void theBundledCaseFileIsShippable() throws Exception {
        String json = new String(readAll(org.robolectric.RuntimeEnvironment.getApplication()
                .getAssets().open("master-cases.json")), java.nio.charset.StandardCharsets.UTF_8);
        List<MasterCase.Case> cases = MasterCase.load(json);
        assertEquals(1, cases.size());
        MasterCase.Case c = cases.get(0);
        assertEquals(8658L, c.matchId);
        assertEquals("aa64cb60-6e81-4def-8972-1d013adf5091", c.eventId);
        assertEquals(64, c.minute);
        assertNotNull(c.xg);
        assertTrue(c.locator.contains("8658"));
    }

    private static byte[] readAll(java.io.InputStream in) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        in.close();
        return out.toByteArray();
    }
    @Test
    public void keepsTheLearnersCallPerCaseWithoutTouchingOtherKeys() {
        Map<String, String> backing = new HashMap<>();
        KeyValueStore kv = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = backing.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) { backing.put(key, value); }
        };
        assertEquals(-1, MasterCase.choice(kv, "mc-1"));
        MasterCase.setChoice(kv, "mc-1", 1);
        MasterCase.setChoice(kv, "mc-2", 0);
        assertEquals(1, MasterCase.choice(kv, "mc-1"));
        assertEquals(0, MasterCase.choice(kv, "mc-2"));
        assertEquals(1, backing.size());
        assertTrue(backing.get("decision.mastercase.v1").contains("mc-1"));
        assertEquals("decision.mastercase.v1", MasterCase.CHOICE_STORE);
    }

    @Test
    public void anUnreadableStoreDoesNotThrowOrInventACall() {
        KeyValueStore broken = new KeyValueStore() {
            @Override public String get(String key, String fallback) { return "not json"; }
            @Override public void put(String key, String value) { }
        };
        assertEquals(-1, MasterCase.choice(broken, "mc-1"));
        MasterCase.setChoice(broken, "mc-1", 2);
    }
}
