package com.pitchcraft.coach;

/* Reasoning rubric v2 (5 Dec 2026, item 3, on the grounded judge — PR #17):
   - The four checks carry a strength verdict: 4/4 strong, 2–3 partial, 0–1 thin.
   - A correct option choice with thin reasoning does not climb the revisit ladder and does
     not earn the transfer test — it never counts toward the theme's strength.
   - Two depth moves sit beside the four checks: counterfactual ("what single change flips
     your decision?") and second-order effect ("what does your decision give the opponent in
     the next 2 minutes?"), each with a per-scenario authored question and keyword set.
   - Match Review and Game Lab report the same four checks off their own structures. */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringReasoningRubricV2Test {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenario(String id, String principle) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("theme", "Pressing");
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        s.put("principle", principle);
        s.put("validated", false);
        JSONObject rk = new JSONObject();
        rk.put("cue", new JSONArray(Arrays.asList("side-on", "15m", "touchline")));
        rk.put("cost", new JSONArray(Arrays.asList("bypass", "escape", "stretched")));
        rk.put("change", new JSONArray(Arrays.asList("if", "instead", "when")));
        rk.put("opponent", new JSONArray(Arrays.asList("keeper", "full-back", "midfielder")));
        s.put("reasoningKeywords", rk);
        JSONObject dp = new JSONObject();
        dp.put("counterfactual", "What single change flips your decision?");
        dp.put("secondOrder", "What does your decision give the opponent in the next 2 minutes?");
        s.put("depthPrompts", dp);
        JSONObject dk = new JSONObject();
        dk.put("counterfactual", new JSONArray(Arrays.asList("would hold", "would wait", "drop off")));
        dk.put("secondOrder", new JSONArray(Arrays.asList("plays out", "switch play", "space behind")));
        s.put("depthKeywords", dk);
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

    private static final String FULL_REASONING =
            "The receiver is side-on with his back to the touchline, so the press cuts the keeper pass; "
            + "if it fails we are stretched and the keeper plays out past us, so we switch instead.";
    private static final String THIN_REASONING =
            "We hold our shape as a unit and stay compact behind the ball while keeping our distances for the next phase.";

    @Test public void strengthVerdictFollowsTheCheckCount() throws Exception {
        DecisionEngine e = engine(new MapKv(), scenario("s1", "pressing-triggers"));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        JSONObject full = e.review("s1", "o1", cues, FULL_REASONING);
        assertEquals(4, full.optInt("reasoningScore"));
        assertEquals("strong", full.optString("reasoningStrength"));
        JSONObject thin = e.review("s1", "o1", cues, THIN_REASONING);
        assertEquals(0, thin.optInt("reasoningScore"));
        assertEquals("thin", thin.optString("reasoningStrength"));
        assertTrue(thin.optJSONArray("prompts").toString(), thin.optJSONArray("prompts").toString().contains("does not yet"));
        // Two of four checks is partial, not thin and not strong.
        JSONObject partial = e.review("s1", "o1", cues,
                "The receiver is side-on and the press is on; a failed press leaves us stretched badly and we lose our shape completely.");
        assertEquals(2, partial.optInt("reasoningScore"));
        assertEquals("partial", partial.optString("reasoningStrength"));
        assertEquals("partial", DecisionEngine.reasoningStrength(3));
        assertEquals("thin", DecisionEngine.reasoningStrength(1));
    }

    @Test public void reasoningSummaryNamesTheMissingChecks() throws Exception {
        JSONObject checks = new JSONObject();
        checks.put("cue", true).put("cost", true).put("change", false).put("opponent", false);
        String line = DecisionEngine.reasoningSummary(checks);
        assertTrue(line, line.contains("partial (2 of 4 checks)"));
        assertTrue(line, line.contains("name what would change your decision"));
        assertTrue(line, line.contains("name the opponent's response"));
        assertFalse(line, line.contains("name a cue"));
    }

    @Test public void thinReasoningDoesNotClimbEvenWhenTheChoiceIsRight() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers"));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        JSONObject res = e.record("s1", "o1", cues, THIN_REASONING, 1000L);
        JSONObject attempt = res.optJSONObject("attempt");
        assertEquals("the option choice is still judged strong", "strong", attempt.optString("verdict"));
        assertEquals("thin", attempt.optString("reasoningStrength"));
        assertEquals("a thin-reasoning attempt must not climb the ladder", 0, attempt.optInt("box"));
        // A later strong attempt with real reasoning climbs from the same base.
        JSONObject res2 = e.record("s1", "o1", cues, FULL_REASONING, 2000L);
        assertEquals("strong", res2.optJSONObject("attempt").optString("reasoningStrength"));
        assertTrue(res2.optJSONObject("attempt").optInt("box") >= 1);
    }

    @Test public void depthMovesAreReportedBesideTheFourChecks() throws Exception {
        DecisionEngine e = engine(new MapKv(), scenario("s1", "pressing-triggers"));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        // FULL_REASONING names the second-order move ("plays out") but no counterfactual.
        JSONObject full = e.review("s1", "o1", cues, FULL_REASONING);
        JSONObject depth = full.optJSONObject("depthChecks");
        assertTrue(depth.optBoolean("secondOrder"));
        assertFalse(depth.optBoolean("counterfactual"));
        assertEquals("the depth moves never change the 0–4 score", 4, full.optInt("reasoningScore"));
        String prompts = full.optJSONArray("prompts").toString();
        assertTrue(prompts, prompts.contains("Go deeper"));
        assertTrue(prompts, prompts.contains("What single change flips your decision?"));
        assertFalse("a named depth move is not asked again", prompts.contains("next 2 minutes"));
        // A reasoning naming both depth moves asks neither.
        JSONObject deep = e.review("s1", "o1", cues, FULL_REASONING
                + " If their support arrives I would hold instead, and drop off to stay compact.");
        assertTrue(deep.optJSONObject("depthChecks").optBoolean("counterfactual"));
        assertTrue(deep.optJSONObject("depthChecks").optBoolean("secondOrder"));
        assertFalse(deep.optJSONArray("prompts").toString().contains("Go deeper"));
        // No authored depth set for a move fails that move — it must not silently pass.
        JSONObject bare = scenario("s2", "pressing-triggers");
        bare.remove("depthKeywords");
        DecisionEngine e2 = engine(new MapKv(), bare);
        JSONObject fb = e2.review("s2", "o1", cues, FULL_REASONING);
        assertFalse(fb.optJSONObject("depthChecks").optBoolean("counterfactual"));
        assertFalse(fb.optJSONObject("depthChecks").optBoolean("secondOrder"));
    }

    @Test public void attemptStoresStrengthAndDepthAndCoachSummaryAsksThem() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = engine(kv, scenario("s1", "pressing-triggers"));
        List<String> cues = new ArrayList<>();
        cues.add("c1");
        JSONObject res = e.record("s1", "o1", cues, FULL_REASONING, 1000L);
        JSONObject attempt = res.optJSONObject("attempt");
        assertEquals("strong", attempt.optString("reasoningStrength"));
        assertNotNull(attempt.optJSONObject("depthChecks"));
        String summary = e.coachSummary("s1");
        assertTrue(summary, summary.contains("What single change flips your decision?"));
        assertTrue(summary, summary.contains("next 2 minutes"));
        assertTrue(summary, summary.contains("Reasoning strength"));
    }

    @Test public void shippedScenariosAuthorDepthPromptsAndKeywords() throws Exception {
        String raw = new String(Files.readAllBytes(Paths.get("src/main/assets/decision_scenarios.json")), "UTF-8");
        JSONObject root = new JSONObject(raw);
        JSONArray scenarios = root.optJSONArray("scenarios");
        assertTrue(scenarios.length() >= 7);
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject s = scenarios.optJSONObject(i);
            String id = s.optString("id");
            JSONObject dp = s.optJSONObject("depthPrompts");
            assertNotNull("scenario " + id + " needs depthPrompts", dp);
            assertFalse("scenario " + id + " needs a counterfactual question", dp.optString("counterfactual").isEmpty());
            assertFalse("scenario " + id + " needs a second-order question", dp.optString("secondOrder").isEmpty());
            JSONObject dk = s.optJSONObject("depthKeywords");
            assertNotNull("scenario " + id + " needs depthKeywords", dk);
            assertTrue("scenario " + id + " needs >= 3 counterfactual phrases",
                    dk.optJSONArray("counterfactual").length() >= 3);
            assertTrue("scenario " + id + " needs >= 3 second-order phrases",
                    dk.optJSONArray("secondOrder").length() >= 3);
            // Every authored phrase must be matchable by the whole-word check: build a
            // reasoning naming the first phrase of each move and expect both to pass.
            String probe = "We choose this because the situation asks for it, and the cost is real if it fails; "
                    + "the single change is " + dk.optJSONArray("counterfactual").optString(0)
                    + ", and what it gives them next is " + dk.optJSONArray("secondOrder").optString(0)
                    + " in the minutes after the decision is made and played out on the pitch.";
            JSONObject depth = DecisionEngine.depthChecks(s, probe);
            assertTrue("scenario " + id + " counterfactual phrase must match", depth.optBoolean("counterfactual"));
            assertTrue("scenario " + id + " second-order phrase must match", depth.optBoolean("secondOrder"));
        }
    }

    private static JSONObject reviewInput(String problemId, String interpretation, String alternative, String disprove) throws Exception {
        return new JSONObject()
                .put("problemId", problemId)
                .put("principle", "Rest defence 3+1 at all times")
                .put("interpretation", interpretation)
                .put("alternative", alternative)
                .put("disprove", disprove)
                .put("facts", new JSONObject().put("n", 12).put("enough", true));
    }

    private static MatchReviewEngine reviewEngine() throws Exception {
        JSONArray problems = new JSONArray();
        for (String id : new String[]{"turnovers", "rest-defence", "press-no-win", "low-block", "unclear"}) {
            JSONObject p = new JSONObject();
            p.put("id", id);
            p.put("label", "Label " + id);
            p.put("principleHint", "transition");
            p.put("measure", "measure text");
            JSONObject session = new JSONObject();
            session.put("title", "Session " + id);
            session.put("constraint", "Keep it simple.");
            session.put("params", new JSONArray());
            session.put("steps", new JSONArray());
            p.put("session", session);
            problems.put(p);
        }
        return new MatchReviewEngine(problems, new MapKv());
    }

    @Test public void matchReviewReportsTheFourChecksOffItsOwnFields() throws Exception {
        MatchReviewEngine e = reviewEngine();
        JSONObject full = e.check(reviewInput("turnovers",
                "Turnovers keep costing us: we lose the ball in the middle and the risk is a shot against us.",
                "The opponent pressed unusually high this match.",
                "If turnovers happen equally with the pivot open."));
        JSONObject reasoning = full.optJSONObject("reasoning");
        assertNotNull(reasoning);
        assertEquals(4, reasoning.optInt("score"));
        assertEquals("strong", reasoning.optString("strength"));
        assertTrue(reasoning.optJSONObject("checks").optBoolean("cue"));
        assertTrue(reasoning.optJSONObject("checks").optBoolean("cost"));
        assertTrue(reasoning.optJSONObject("checks").optBoolean("change"));
        assertTrue(reasoning.optJSONObject("checks").optBoolean("opponent"));
        // The standard review names the rival and the disproof but no cue and no cost: partial.
        JSONObject partial = e.check(reviewInput("turnovers",
                "We lose the ball in the middle because the pivot is not offering an angle.",
                "The opponent pressed unusually high this match.",
                "If turnovers happen equally with the pivot open."));
        assertEquals(2, partial.optJSONObject("reasoning").optInt("score"));
        assertEquals("partial", partial.optJSONObject("reasoning").optString("strength"));
        // A review that only repeats the interpretation everywhere is thin — and still not blocked.
        JSONObject thin = e.check(reviewInput("turnovers",
                "We lose the ball in the middle of the pitch.",
                "We lose the ball in the middle of the pitch.",
                "We lose the ball in the middle of the pitch."));
        assertTrue(thin.optJSONObject("reasoning").optInt("score") <= 1);
        assertEquals("thin", thin.optJSONObject("reasoning").optString("strength"));
    }

    @Test public void matchReviewStoresReasoningWithTheReview() throws Exception {
        MatchReviewEngine e = reviewEngine();
        JSONObject built = e.build(reviewInput("turnovers",
                "Turnovers keep costing us: we lose the ball in the middle and the risk is a shot against us.",
                "The opponent pressed unusually high this match.",
                "If turnovers happen equally with the pivot open."), 1000L);
        assertEquals(4, built.optJSONObject("reasoning").optInt("score"));
    }

    @Test public void gameLabReportsTheFourChecksOffTheModel() throws Exception {
        // Full model: press tied to an opponent trigger, cover declared, two build-up ideas,
        // and the selected opponent's weakness (longBall) used — 4 of 4.
        GameLabEngine.Model full = new GameLabEngine.Model();
        full.add("defend", "backPass", "press");
        full.add("attack", "ballLoss", "restDefence");
        full.add("buildUp", "goalKick", "playThrough");
        full.add("buildUp", "ballWon", "longBall");
        JSONObject reasoning = GameLabEngine.reasoningChecks(full, 0);
        assertEquals(4, reasoning.optInt("score"));
        assertEquals("strong", reasoning.optString("strength"));
        // Empty model, no opponent selected: nothing named.
        JSONObject empty = GameLabEngine.reasoningChecks(new GameLabEngine.Model(), -1);
        assertEquals(0, empty.optInt("score"));
        assertEquals("thin", empty.optString("strength"));
        // A press with no opponent cue and no cover names neither the cue nor the cost.
        GameLabEngine.Model bare = new GameLabEngine.Model();
        bare.add("defend", "ballLoss", "press");
        JSONObject bareReasoning = GameLabEngine.reasoningChecks(bare, 0);
        assertFalse(bareReasoning.optJSONObject("checks").optBoolean("cue"));
        assertFalse(bareReasoning.optJSONObject("checks").optBoolean("cost"));
        assertFalse(bareReasoning.optJSONObject("checks").optBoolean("opponent"));
    }
}
