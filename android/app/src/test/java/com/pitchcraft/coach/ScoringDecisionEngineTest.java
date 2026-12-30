package com.pitchcraft.coach;

/* Scoring lane (4 Dec 2026): the Decision Trainer measures reasoning, not just the pick.
   - review() requires a full sentence (>= 60 chars) and returns the four reasoning checks
     (cue / cost / change / opponent) against the per-scenario keyword sets, plus the
     scenario's validated flag.
   - record() flags first attempts, stores the reasoning checks, and feeds the weakest
     reasoning axis into WeakestAxisTracker.
   - transferCheck() serves an unseen scenario sharing the first's principle tag, and falls back
     to the shipped transfer bank when no authored scenario shares it. */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringDecisionEngineTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenario(String id, String principle, boolean validated) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("theme", "Pressing");
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        s.put("principle", principle);
        s.put("validated", validated);
        JSONObject rk = new JSONObject();
        rk.put("cue", new JSONArray(Arrays.asList("side-on", "15m", "touchline")));
        rk.put("cost", new JSONArray(Arrays.asList("bypass", "escape", "stretched")));
        rk.put("change", new JSONArray(Arrays.asList("if", "instead", "when")));
        rk.put("opponent", new JSONArray(Arrays.asList("keeper", "full-back", "midfielder")));
        s.put("reasoningKeywords", rk);
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Space behind").put("key", true).put("why", "because"));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press").put("v", "strong").put("why", "wins it").put("cost", "low"));
        options.put(new JSONObject().put("id", "o2").put("t", "Drop").put("v", "weak").put("why", "safe").put("cost", "high"));
        s.put("options", options);
        s.put("sources", new JSONArray());
        s.put("judgment", "judgment");
        return s;
    }

    private static DecisionEngine engine(MapKv kv, JSONObject... scenarios) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject s : scenarios) a.put(s);
        return new DecisionEngine(a, kv);
    }

    @Test public void reasoningFloorIsAFullSentence() throws Exception {
        DecisionEngine e = engine(new MapKv(), scenario("s1", "pressing-triggers", false));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        try {
            e.review("s1", "o1", cues, "but I press");
            fail("a 15-character fragment must not pass the reasoning floor");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("60"));
        }
        JSONObject fb = e.review("s1", "o1", cues,
                "We press because the trigger is on, the receiver is side-on and cover is set behind the ball");
        assertEquals("strong", fb.optString("verdict"));
    }

    @Test public void reasoningChecksScoreTheFourNamedMoves() throws Exception {
        DecisionEngine e = engine(new MapKv(), scenario("s1", "pressing-triggers", false));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        JSONObject full = e.review("s1", "o1", cues,
                "The receiver is side-on with his back to the touchline, so the press cuts the keeper pass; "
                + "if it fails we are stretched and the keeper plays out past us, so we switch instead.");
        assertEquals(4, full.optInt("reasoningScore"));
        assertTrue(full.optJSONObject("reasoningChecks").optBoolean("cue"));
        assertTrue(full.optJSONObject("reasoningChecks").optBoolean("cost"));
        assertTrue(full.optJSONObject("reasoningChecks").optBoolean("change"));
        assertTrue(full.optJSONObject("reasoningChecks").optBoolean("opponent"));
        JSONObject thin = e.review("s1", "o1", cues,
                "We hold our shape as a unit and stay compact behind the ball while keeping our distances for the next phase.");
        assertEquals(0, thin.optInt("reasoningScore"));
        String prompts = thin.optJSONArray("prompts").toString();
        assertTrue(prompts, prompts.contains("does not yet"));
        assertTrue(prompts, prompts.contains("name a cue"));
        assertTrue(prompts, prompts.contains("name the cost"));
    }

    @Test public void validatedFlagSurfacesInFeedback() throws Exception {
        DecisionEngine e = engine(new MapKv(), scenario("s1", "pressing-triggers", true),
                scenario("s2", "game-management", false));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        String reasoning = "We press because the trigger is on, the receiver is side-on and cover is set behind the ball";
        JSONObject v = e.review("s1", "o1", cues, reasoning);
        assertTrue(v.optBoolean("validated"));
        assertTrue(v.optString("limits"), v.optString("limits").contains("expert-validated"));
        JSONObject unvalidated = e.review("s2", "o1", cues, reasoning);
        assertFalse(unvalidated.optBoolean("validated"));
        assertTrue(unvalidated.optString("limits"), unvalidated.optString("limits").contains("not validated"));
    }

    @Test public void groundedScenarioNamesItsRealMatchInTheLimits() throws Exception {
        JSONObject groundedScenario = scenario("sb", "data-use-xg", false);
        groundedScenario.put("grounded", true);
        groundedScenario.put("groundedNote", "Drawn from real StatsBomb Open Data events — France v Croatia, World Cup final 2018.");
        DecisionEngine e = engine(new MapKv(), groundedScenario, scenario("s2", "game-management", false));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        String reasoning = "We press because the trigger is on, the receiver is side-on and cover is set behind the ball";
        JSONObject g = e.review("sb", "o1", cues, reasoning);
        assertTrue(g.optBoolean("grounded"));
        assertTrue(g.optString("limits"), g.optString("limits").contains("France v Croatia"));
        assertTrue(g.optString("limits"), g.optString("limits").contains("not validated"));
        JSONObject plain = e.review("s2", "o1", cues, reasoning);
        assertFalse(plain.optBoolean("grounded"));
        assertFalse(plain.optString("limits"), plain.optString("limits").contains("France v Croatia"));
    }

    @Test public void firstFlagSeparatesFirstDecisionsFromRetries() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers", false));
        String reasoning = "We press because the trigger is on, the receiver is side-on and cover is set behind the ball";
        JSONObject first = e.record("s1", "o1", new ArrayList<String>(), reasoning, 1000L);
        assertTrue(first.optJSONObject("attempt").optBoolean("first"));
        assertEquals("strong", e.firstVerdict("s1"));
        JSONObject second = e.record("s1", "o2", new ArrayList<String>(), reasoning, 1000L + 31 * 60 * 1000);
        assertFalse(second.optJSONObject("attempt").optBoolean("first"));
        assertEquals("the first verdict stays the first attempt's", "strong", e.firstVerdict("s1"));
        assertTrue(second.optJSONObject("attempt").has("reasoningChecks"));
    }

    @Test public void transferCheckServesAnUnseenScenarioWithTheSamePrinciple() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers", false),
                scenario("s2", "pressing-triggers", false), scenario("s3", "game-management", false));
        String reasoning = "We press because the trigger is on, the receiver is side-on and cover is set behind the ball";
        e.record("s1", "o1", new ArrayList<String>(), reasoning, 1000L);
        JSONObject transfer = e.transferCheck("s1", null);
        assertNotNull("s2 shares the principle and is unseen", transfer);
        assertEquals("s2", transfer.optString("id"));
        assertNull("s3 has a different principle", e.transferCheck("s3", null));
        e.record("s2", "o1", new ArrayList<String>(), reasoning, 2000L);
        assertNull("no unseen scenario shares the principle any more", e.transferCheck("s1", null));
    }

    /** The shipped map, not a fixture: since the scenario families (12 Dec 2026) each
     * principle is shared by its family's rungs, so an unseen sibling is the first route and
     * the bank serves once every sibling has been seen. Without that fallback a learner who
     * met the whole family would get no transfer card on real data. */
    @Test public void transferCheckFallsBackToTheShippedTransferBank() throws Exception {
        String dir = "src/main/assets/";
        JSONArray asset = new JSONObject(new String(Files.readAllBytes(
                Paths.get(dir + "decision_scenarios.json")), StandardCharsets.UTF_8))
                .getJSONArray("scenarios");
        JSONObject bank = new JSONObject(new String(Files.readAllBytes(
                Paths.get(dir + "transfer_bank.json")), StandardCharsets.UTF_8));
        TransferProtocol.resetForTests();
        CanonicalLibrary.resetForTests();
        TransferProtocol.load(bank);

        DecisionEngine e = new DecisionEngine(asset, new MapKv());
        JSONObject sibling = e.transferCheck("press-trigger", null);
        assertNotNull("an unseen sibling is the first route", sibling);
        assertEquals("pressing-trigger", sibling.optString("principle"));
        assertTrue("never a worked example: its reasoning is shown", sibling.optInt("rung", 0) != 1);
        assertTrue("the sibling is an authored scenario, not a bank item",
                sibling.optString("source").isEmpty());

        long at = markSeen(asset, e, "pressing-trigger", 1000L);
        JSONObject transfer = e.transferCheck("press-trigger", new TransferProtocol(new MapKv()));
        assertNotNull("the bank holds an unseen pressing-trigger item", transfer);
        assertEquals("transfer-bank", transfer.optString("source"));
        assertEquals("pressing-trigger", transfer.optString("principle"));
        assertFalse("the card names where the situation is", transfer.optString("title").isEmpty());
        assertFalse("the card states the instruction", transfer.optString("instruction").isEmpty());

        JSONObject reading = e.transferCheck("sb-best-chance", new TransferProtocol(new MapKv()));
        assertNotNull("the data-use-xg family has its own unseen sibling", reading);
        assertEquals("data-use-xg", reading.optString("principle"));
        assertTrue("that sibling is authored, not a bank item", reading.optString("source").isEmpty());
        markSeen(asset, e, "data-use-xg", at);
        JSONObject bankReading = e.transferCheck("sb-best-chance", new TransferProtocol(new MapKv()));
        assertNotNull("Lane E ships a bank item for data-use-xg", bankReading);
        assertEquals("transfer-bank", bankReading.optString("source"));
        assertEquals("data-use-xg", bankReading.optString("principle"));
        assertFalse("the card names where the situation is", bankReading.optString("title").isEmpty());
        assertFalse("the card states the instruction", bankReading.optString("instruction").isEmpty());
    }

    /** Records the first option of every non-worked sibling of {@code principle}, so the next
     * transfer check has no unseen sibling left and must go to the bank. */
    private static long markSeen(JSONArray asset, DecisionEngine e, String principle, long at) {
        for (int i = 0; i < asset.length(); i++) {
            JSONObject s = asset.optJSONObject(i);
            if (s == null || !principle.equals(s.optString("principle"))) continue;
            if (s.optInt("rung", 0) == 1 || e.last(s.optString("id")) != null) continue;
            JSONArray opts = s.optJSONArray("options");
            String opt = opts == null || opts.length() == 0 ? "" : opts.optJSONObject(0).optString("id");
            assertNotNull(e.record(s.optString("id"), opt, new ArrayList<String>(),
                    "We press now because the trigger is on and cover is set behind the ball", at += 1000));
        }
        return at;
    }

    @Test public void coachReplyIsStoredOnTheAttempt() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers", false));
        String reasoning = "We press because the trigger is on, the receiver is side-on and cover is set behind the ball";
        e.record("s1", "o1", new ArrayList<String>(), reasoning, 1000L);
        e.storeCoachReply("s1", "What if the keeper goes long instead?");
        assertEquals("What if the keeper goes long instead?", e.last("s1").optString("coachReply"));
        DecisionEngine reopened = engine(kv, scenario("s1", "pressing-triggers", false));
        assertEquals("the reply survives a reload", "What if the keeper goes long instead?",
                reopened.last("s1").optString("coachReply"));
    }

    @Test public void failedReasoningCheckFeedsTheWeakestAxisTracker() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers", false));
        e.record("s1", "o1", new ArrayList<String>(),
                "We hold our shape as a unit and stay compact behind the ball while keeping our distances for the next phase.",
                1000L);
        WeakestAxisTracker.Summary summary = WeakestAxisTracker.read(kv);
        assertEquals("the first failed check is the cue check, mapped to observation",
                "observation", summary.weakestAxis);
        assertEquals(1, summary.runs);
    }
}
