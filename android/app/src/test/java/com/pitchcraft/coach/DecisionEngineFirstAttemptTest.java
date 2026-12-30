package com.pitchcraft.coach;

/* I-2 (2026-12-05): first-attempt metric. Stores a `first` flag on every attempt and exposes a
   first-attempt strong read. Written to match the DecisionEngine attempt format (record() writes
   id, scenarioId, optionId, cueIds, reasoning, verdict, cueReading, at, box, due, first).
   Top-5 item 2 (5 Dec 2026): also checks isFirstAttempt() and that the six canonical scenarios
   carry their transfer-protocol principle tag. The rule tests at the end use an in-memory
   scenario so they do not depend on the bundled asset.
   Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionEngineFirstAttemptTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONArray scenarios() throws Exception {
        InputStream in = DecisionEngineFirstAttemptTest.class.getResourceAsStream("/decision_scenarios.json");
        assertNotNull("bundled decision_scenarios.json must be on the test classpath", in);
        byte[] bytes = new byte[in.available()];
        int read = 0;
        while (read < bytes.length) {
            int n = in.read(bytes, read, bytes.length - read);
            if (n < 0) break;
            read += n;
        }
        in.close();
        return new JSONObject(new String(bytes, "UTF-8")).getJSONArray("scenarios");
    }

    private static JSONObject scenario(String id) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Space behind").put("key", true).put("why", "because"));
        cues.put(new JSONObject().put("id", "c2").put("t", "Crowd noise").put("key", false).put("why", "noise"));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press").put("v", "strong").put("why", "wins it").put("cost", "low"));
        options.put(new JSONObject().put("id", "o2").put("t", "Drop").put("v", "weak").put("why", "safe").put("cost", "high"));
        s.put("options", options);
        s.put("sources", new JSONArray());
        s.put("judgment", "judgment");
        return s;
    }

    private static List<String> cueC1() {
        List<String> ids = new ArrayList<>();
        ids.add("c1");
        return ids;
    }

    private static long DAY = 86_400_000L;

    @Test public void allSevenScenariosCarryPrincipleTags() throws Exception {
        JSONArray all = scenarios();
        assertEquals("the canonical six plus the StatsBomb chance-reading scenario", 7, all.length());
        String[] ids = {"press-trigger", "two-v-one", "build-vs-press", "counterpress", "protect-lead", "corner-def"};
        String[] principles = {"pressing-trigger", "overload-2v1", "build-up-vs-press",
                "counterpress-rest-defence", "protect-lead", "set-piece-defence"};
        for (int i = 0; i < ids.length; i++) {
            JSONObject found = null;
            for (int j = 0; j < all.length(); j++) {
                if (ids[i].equals(all.getJSONObject(j).optString("id"))) found = all.getJSONObject(j);
            }
            assertNotNull("scenario " + ids[i] + " must exist", found);
            assertEquals("scenario " + ids[i] + " needs its principle tag",
                    principles[i], found.optString("principle"));
        }
        for (int j = 0; j < all.length(); j++) {
            JSONObject s = all.getJSONObject(j);
            assertFalse("scenario " + s.optString("id") + " needs a principle tag",
                    s.optString("principle").trim().isEmpty());
        }
    }

    @Test public void firstRecordIsFirstAndReattemptIsNot() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = new DecisionEngine(scenarios(), store);
        assertTrue(engine.isFirstAttempt("press-trigger"));
        JSONObject first = engine.record("press-trigger", "press-curve",
                Arrays.asList("back", "dist", "cover"),
                "The receiver is side-on and isolated, so we press on a curved run together.", 1000L);
        assertTrue(first.optJSONObject("attempt").optBoolean("first"));
        assertFalse(engine.isFirstAttempt("press-trigger"));
        JSONObject second = engine.record("press-trigger", "hold",
                Arrays.asList("back"),
                "Holding the mid-block keeps us compact and safe here, with the far post covered.", 2000L);
        assertFalse(second.optJSONObject("attempt").optBoolean("first"));
        assertEquals("hold", second.optJSONObject("attempt").optString("optionId"));
        assertEquals("hold", engine.last("press-trigger").optString("optionId"));
        // The flag survives a reload: the stored first attempt still carries first=true,
        // and a fresh engine over the same store knows the scenario was already tried.
        DecisionEngine reloaded = new DecisionEngine(scenarios(), store);
        assertFalse(reloaded.isFirstAttempt("press-trigger"));
        assertTrue(reloaded.isFirstAttempt("two-v-one"));
        JSONObject stored = new JSONObject(store.get(DecisionEngine.KEY, "{}"));
        JSONArray attempts = stored.getJSONArray("attempts");
        JSONObject firstStored = null;
        for (int i = 0; i < attempts.length(); i++) {
            if ("dt-1000".equals(attempts.getJSONObject(i).optString("id"))) {
                firstStored = attempts.getJSONObject(i);
            }
        }
        assertNotNull(firstStored);
        assertTrue(firstStored.optBoolean("first"));
    }

    @Test public void firstAttemptEverIsFlaggedFirst() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        JSONObject recorded = e.record("s1", "o1", cueC1(), "We press because the trigger is on and cover is set behind the ball", now);
        JSONObject attempt = recorded.optJSONObject("attempt");
        assertTrue("the very first attempt must be flagged first", attempt.optBoolean("first"));
    }

    @Test public void sameSittingRetryIsNotFirst() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        e.record("s1", "o1", cueC1(), "We press because the trigger is on and cover is set behind the ball", now);
        // Same day: five minutes after the feedback is practice, not a fresh cycle.
        JSONObject retry = e.record("s1", "o2", cueC1(), "We drop because we are exposed here and the far post is left open", now + 5 * 60 * 1000);
        assertFalse("a same-sitting retry must not count as a first attempt", retry.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void freshCycleAfterFeedbackIsFirst() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        e.record("s1", "o1", cueC1(), "We press because the trigger is on and cover is set behind the ball", now);
        // Two days later is more than 24 hours on, so it starts a new Leitner cycle.
        JSONObject fresh = e.record("s1", "o2", cueC1(), "We drop because we are exposed here and the far post is left open", now + 2 * DAY);
        assertTrue("an attempt in a new sitting must be flagged first", fresh.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void firstAttemptStatsCountsOnlyFirstAttempts() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        scenarios.put(scenario("s2"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        // s1: one strong first attempt.
        e.record("s1", "o1", cueC1(), "We press because the trigger is on and cover is set behind the ball", now);
        // s2: one weak first attempt, then a same-sitting repeat (not counted).
        e.record("s2", "o2", cueC1(), "We drop because we are exposed here and the far post is left open", now);
        e.record("s2", "o1", cueC1(), "We press because the trigger is on and cover is set behind the ball", now + 5 * 60 * 1000);

        JSONArray attempts = new JSONObject(kv.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
        JSONObject stats = DecisionEngine.firstAttemptStats(attempts);
        assertEquals(2, stats.optInt("total")); // one first attempt per scenario
        assertEquals(1, stats.optInt("strong")); // only s1's first attempt was strong
    }

    /* P2 confidence calibration (6 Dec 2026): the pre-verdict tap must reach the stored attempt.
       A certain-then-risky answer is weighted 2 and records its weak axis twice; an untapped
       answer keeps the old payload and the old single axis record. */
    @Test public void overconfidentWrongAnswerCountsDoubleAndUntappedKeepsOne() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;

        JSONObject untapped = e.record("s1", "o2", cueC1(),
                "We drop because we are exposed here and the far post is left open", now);
        JSONObject plain = untapped.optJSONObject("attempt");
        assertEquals("weak", plain.optString("verdict"));
        assertFalse("an untapped answer stores no confidence", plain.has("confidence"));

        JSONObject confident = e.record("s1", "o2", cueC1(),
                "We drop because we are exposed here and the far post is left open", now + DAY,
                ConfidenceCalibration.CERTAIN);
        JSONObject attempt = confident.optJSONObject("attempt");
        assertEquals("weak", attempt.optString("verdict"));
        assertEquals(ConfidenceCalibration.CERTAIN, attempt.optInt("confidence"));
        assertEquals("a certain wrong answer weighs double", 2, attempt.optInt("confidenceWeight"));

        // One weak axis per answer, doubled by the certain miss: the same axis, counted three times.
        WeakestAxisTracker.Summary twice = WeakestAxisTracker.read(kv);
        assertEquals("untapped miss (1) + certain miss (2)", 3, twice.runs);
        assertEquals("both runs miss the same axis", twice.weakestCount, twice.runs);
        assertEquals("the pre-verdict tap is recorded by the screen, never by the engine",
                0, ConfidenceCalibration.entries(kv).length());
    }

    // ---- Rule tests from top5-diagnosis-gamelab (kept verbatim in behaviour) ----

    private static final long T = 1_700_000_000_000L;

    private static JSONArray localScenarios() throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", "s1");
        s.put("title", "Press or drop");
        s.put("theme", "Pressing");
        s.put("setup", "Opponent builds from the back.");
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Back pass to the full-back").put("key", true)
                .put("why", "A trigger."));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press high").put("v", "strong")
                .put("why", "Forces a long ball.").put("cost", "Space behind."));
        options.put(new JSONObject().put("id", "o2").put("t", "Drop off").put("v", "risky")
                .put("why", "Gives them time.").put("cost", "No pressure."));
        s.put("options", options);
        JSONArray a = new JSONArray();
        a.put(s);
        return a;
    }

    private static DecisionEngine localEngine(MapKv kv) throws Exception {
        return new DecisionEngine(localScenarios(), kv);
    }

    @Test public void firstAttemptIsStoredAsFirst() throws Exception {
        MapKv kv = new MapKv();
        JSONObject r = localEngine(kv).record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T);
        assertTrue(r.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void immediateRetryIsARepeatNotAFirst() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = localEngine(kv);
        e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T);
        JSONObject r = e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T + 5 * 60_000L);
        assertFalse("a re-try five minutes after the feedback is a repeat",
                r.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void attemptAfterTheRevisitIsDueIsAFirstAgain() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = localEngine(kv);
        // Strong first attempt: box 1, due in 1 day.
        e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T);
        JSONObject r = e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T + 2 * DAY);
        assertTrue(r.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void weakFirstAttemptLeavesBoxZeroAndOnlyTheDayGapMakesItFirst() throws Exception {
        MapKv kv = new MapKv();
        DecisionEngine e = localEngine(kv);
        JSONObject r1 = e.record("s1", "o2", Collections.emptyList(),
                "We drop off because pressing here would leave the far post open and cost us a clear chance", T);
        assertTrue(r1.optJSONObject("attempt").optBoolean("first"));
        assertEquals(0, r1.optJSONObject("attempt").optInt("box"));
        // A box-0 attempt is stored due at the moment it was made: that is "practise straight away",
        // not a scheduled review, so an attempt an hour later is still not a first attempt. Only the
        // 24-hour gap (or an arrived review time) starts a new cycle.
        JSONObject r2 = e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T + 60 * 60_000L);
        assertFalse(r2.optJSONObject("attempt").optBoolean("first"));
        JSONObject r3 = e.record("s1", "o1", Collections.singletonList("c1"),
                "We press high because the trigger is there and the cost is covered", T + 2 * DAY);
        assertTrue("more than a day after a weak attempt starts a new cycle",
                r3.optJSONObject("attempt").optBoolean("first"));
    }

    @Test public void isFirstAttemptRule() throws Exception {
        assertTrue(DecisionEngine.isFirstAttempt(null, T));
        JSONObject prev = new JSONObject().put("due", T + DAY);
        assertFalse(DecisionEngine.isFirstAttempt(prev, T));
        assertTrue(DecisionEngine.isFirstAttempt(prev, T + DAY));
    }
}
