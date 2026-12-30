package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Gap lane A1: misconceptionId activated in feedback — wrong answer ->
    named misconception + correct account + status-honest counterexample +
    targeted follow-up queued. Fixture mirrors the real bank's statuses
    (m2 verified, m13 illustrative, m8 unverified; W3, 12 Dec 2026). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MisconceptionFeedbackTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONObject entry(String id, String name, String status) throws Exception {
        return new JSONObject()
                .put("id", id)
                .put("misconception", name)
                .put("correctAccount", "Account for " + id + ".")
                .put("counterexample", "Counterexample text for " + id + ".")
                .put("counterexampleMatch", "8658")
                .put("counterexampleStatus", status)
                .put("principle", "principle-" + id)
                .put("retrievalSet", new JSONArray().put("retrieval " + id))
                .put("transferItem", "Transfer item for " + id + ".");
    }

    private static JSONObject bank() throws Exception {
        return new JSONObject().put("misconceptions", new JSONArray()
                .put(entry("m2", "xG equals performance", "verified"))
                .put(entry("m13", "Pressing high all game is the way to play", "illustrative"))
                .put(entry("m8", "A drill that looks good is a drill that teaches", "unverified")));
    }

    private static JSONObject question() throws Exception {
        return new JSONObject()
                .put("q", "Who performed better?")
                .put("opts", new JSONArray().put("Higher xG, always").put("It depends"))
                .put("correct", 1)
                .put("why", "xG needs context.")
                .put("misconceptionIds", new JSONArray().put("m2").put(JSONObject.NULL));
    }

    private static String joined(MisconceptionFeedback.Feedback f) {
        return String.join("\n", f.lines);
    }

    @Test
    public void verifiedEntryIsNamedWithVerifiedCounterexampleAndFollowUp() throws Exception {
        MisconceptionFeedback.Feedback f = MisconceptionFeedback.feedbackFor(bank(), "m2");
        assertNotNull(f);
        assertEquals("xG equals performance", f.name);
        assertTrue(f.counterexampleVerified());
        assertTrue(joined(f), joined(f).contains("Named misconception: xG equals performance"));
        assertTrue(joined(f), joined(f).contains("verified against match data"));
        assertTrue(joined(f), joined(f).contains("Targeted follow-up"));
        assertEquals("Transfer item for m2.", f.followUpItem);
    }

    @Test
    public void germanFeedbackReadsDeCopyAndLabels() throws Exception {
        JSONObject de = new JSONObject()
                .put("misconception", "xG ist gleich Leistung")
                .put("correctAccount", "xG misst die Chancenqualität, nicht die Leistung.")
                .put("counterexample", "Gegenbeispiel auf Deutsch.")
                .put("retrievalSet", new JSONArray().put("Spielstand und xG"))
                .put("transferItem", "Vergleiche zwei Spiele.");
        JSONObject bank = bank();
        bank.getJSONArray("misconceptions").getJSONObject(0).put("de", de);
        MisconceptionFeedback.Feedback f =
                MisconceptionFeedback.feedbackFor(bank, "m2", true);
        assertNotNull(f);
        assertEquals("xG ist gleich Leistung", f.name);
        assertEquals("Benannter Irrtum: xG ist gleich Leistung.", f.lines.get(0));
        assertEquals("Abrufset: Spielstand und xG.", f.lines.get(f.lines.size() - 1));
        assertEquals("Vergleiche zwei Spiele.", f.followUpItem);
        // English route is unchanged by the presence of German copy.
        MisconceptionFeedback.Feedback en = MisconceptionFeedback.feedbackFor(bank, "m2");
        assertEquals("xG equals performance", en.name);
        // Missing German copy falls back to English, never blank.
        MisconceptionFeedback.Feedback fallback =
                MisconceptionFeedback.feedbackFor(bank, "m13", true);
        assertEquals("Pressing high all game is the way to play", fallback.name);
    }

    @Test
    public void illustrativeIsNeverPresentedAsVerified() throws Exception {
        MisconceptionFeedback.Feedback f = MisconceptionFeedback.feedbackFor(bank(), "m13");
        assertNotNull(f);
        assertFalse(f.counterexampleVerified());
        assertTrue(joined(f), joined(f).contains("Illustration, not proof"));
        assertFalse(joined(f), joined(f).contains("verified against match data"));
        assertTrue(joined(f), joined(f).contains("Counterexample text for m13."));
    }

    @Test
    public void unverifiedCounterexampleIsWithheldNotShownAsEvidence() throws Exception {
        MisconceptionFeedback.Feedback f = MisconceptionFeedback.feedbackFor(bank(), "m8");
        assertNotNull(f);
        assertFalse(f.counterexampleVerified());
        assertEquals("", f.counterexample);
        assertFalse(joined(f), joined(f).contains("Counterexample text for m8."));
        assertTrue(joined(f), joined(f).contains("No verified counterexample"));
        // Correct account and follow-up still land.
        assertTrue(joined(f), joined(f).contains("Account for m8."));
        assertTrue(joined(f), joined(f).contains("Targeted follow-up"));
    }

    @Test
    public void missingStatusIsUnverifiedEvenWithCitedMatch() throws Exception {
        JSONObject legacy = entry("m99", "Legacy entry", "verified");
        legacy.remove("counterexampleStatus");
        JSONObject bank = new JSONObject().put("misconceptions", new JSONArray().put(legacy));
        MisconceptionFeedback.Feedback f = MisconceptionFeedback.feedbackFor(bank, "m99");
        assertNotNull(f);
        assertEquals(MisconceptionFeedback.STATUS_UNVERIFIED, f.counterexampleStatus);
        assertEquals("", f.counterexample);
    }

    @Test
    public void unresolvedIdOrNullBankProducesNoInventedFeedback() throws Exception {
        assertNull(MisconceptionFeedback.feedbackFor(bank(), "m404"));
        assertNull(MisconceptionFeedback.feedbackFor(null, "m2"));
        assertNull(MisconceptionFeedback.forWrongAnswer(question(), 0, null));
    }

    @Test
    public void idShapesResolvePerOption() throws Exception {
        assertEquals("m2", MisconceptionFeedback.misconceptionIdFor(question(), 0));
        assertEquals("", MisconceptionFeedback.misconceptionIdFor(question(), 1));
        JSONObject single = question().put("misconceptionId", "m13");
        single.remove("misconceptionIds");
        assertEquals("m13", MisconceptionFeedback.misconceptionIdFor(single, 0));
        JSONObject nested = new JSONObject()
                .put("distractorNotes", new JSONArray()
                        .put(new JSONObject().put("misconceptionId", "m8"))
                        .put(JSONObject.NULL));
        assertEquals("m8", MisconceptionFeedback.misconceptionIdFor(nested, 0));
    }

    @Test
    public void retriggerRefreshesOnePendingFollowUpPerId() throws Exception {
        MapStore store = new MapStore();
        long now = 1_700_000_000_000L;
        MisconceptionFeedback.Feedback f = MisconceptionFeedback.feedbackFor(bank(), "m13");
        MisconceptionFeedback.queueFollowUp(store, f, now);
        MisconceptionFeedback.queueFollowUp(store, f, now + 1_000L);
        assertEquals(1, MisconceptionFeedback.pending(store).size());
        assertEquals(now + 1_000L + MisconceptionFeedback.FOLLOW_UP_GAP_MS,
                MisconceptionFeedback.pending(store).get(0).dueAtMs);
    }

    @Test
    public void diagnosticMappingIsConservative() {
        assertEquals("m2", MisconceptionFeedback.diagnosticBankId(
                "diag-xg-read", "xG as a deservedness verdict"));
        assertEquals("m8", MisconceptionFeedback.diagnosticBankId(
                "diag-progression", "Unopposed success = mastery"));
        assertEquals("", MisconceptionFeedback.diagnosticBankId(
                "diag-press-trigger", "Safety first, always"));
        assertEquals("", MisconceptionFeedback.diagnosticBankId(null, null));
    }

    @Test
    public void corruptFollowUpQueueDegradesToEmpty() {
        MapStore store = new MapStore();
        store.put(MisconceptionFeedback.KEY, "{not json");
        assertTrue(MisconceptionFeedback.pending(store).isEmpty());
        assertNull(MisconceptionFeedback.nextDue(store, Long.MAX_VALUE));
    }
}
