package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Session debrief: aggregation, comparison vs the previous session, weakest-first focus,
 * JSON shape, and the portfolio round-trip (qualifications and self-audit must survive
 * unchanged). The Android view itself is not executed here; only logic and persistence.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDebriefTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_800_000_000_000L;

    private static SessionDebrief.LoopResult scored(String id, String domain,
                                                    int o, int i, int f, int p) {
        return new SessionDebrief.LoopResult(id, domain, o, i, f, p, "confirmed", "", false);
    }

    private static SessionDebrief firstSession() {
        return SessionDebrief.build("lesson-1",
                Arrays.asList(scored("ex-1", "observation", 5, 5, 5, 5)), null, NOW);
    }

    private static SessionDebrief secondSession(SessionDebrief previous) {
        return SessionDebrief.build("lesson-2", Arrays.asList(
                scored("ex-1", "observation", 7, 5, 3, 5),
                scored("ex-2", "falsification", 7, 5, 3, 5)), previous, NOW + 1000);
    }

    @Test
    public void aggregationMeansArePerDomain() {
        SessionDebrief d = SessionDebrief.build("s1", Arrays.asList(
                scored("ex-1", "observation", 8, 6, 4, 6),
                scored("ex-2", "interpretation", 6, 8, 6, 4)), null, NOW);
        assertEquals(2, d.exercises);
        assertEquals(2, d.rubricResults);
        assertEquals(7.0, d.domainMean[0], 0.001);
        assertEquals(7.0, d.domainMean[1], 0.001);
        assertEquals(5.0, d.domainMean[2], 0.001);
        assertEquals(5.0, d.domainMean[3], 0.001);
        assertEquals(6, d.overallScore());
        assertEquals("Session 6/10 · 2 exercises", d.headline());
        assertEquals("Data · 2 confirmed · 0 challenged · 0 unavailable", d.verdictLine());
    }

    @Test
    public void rubricScoresAreClamped() {
        SessionDebrief.LoopResult r =
                new SessionDebrief.LoopResult("ex-1", "observation", 11, -2, 10, 0, "confirmed", "", false);
        assertEquals(10, r.observation);
        assertEquals(0, r.interpretation);
    }

    @Test
    public void emptySessionHasNoMeanAndNoFocus() {
        SessionDebrief d = SessionDebrief.build("s1", new ArrayList<SessionDebrief.LoopResult>(), null, NOW);
        assertEquals(-1, d.overallScore());
        assertEquals(0, d.weakestDomains(null).length);
        assertTrue(d.focus.isEmpty());
        assertEquals("No rubric scores · 0 exercises", d.headline());
        assertNull(d.deltaVs(null));
    }

    @Test
    public void unscoredResultsCountAsExercisesNotZeroes() {
        SessionDebrief d = SessionDebrief.build("s1", Arrays.asList(
                scored("ex-1", "observation", 6, 6, 6, 6),
                SessionDebrief.LoopResult.unscored("ex-2", "observation", "unavailable", "", true)),
                null, NOW);
        assertEquals(2, d.exercises);
        assertEquals(1, d.rubricResults);
        assertEquals(6.0, d.domainMean[0], 0.001);
        assertEquals(1, d.dataUnavailable);
    }

    @Test
    public void deltaVsPreviousSession() {
        SessionDebrief first = firstSession();
        SessionDebrief second = secondSession(first);
        double[] delta = second.deltaVs(first);
        assertNotNull(delta);
        assertEquals(2.0, delta[0], 0.001);
        assertEquals(0.0, delta[1], 0.001);
        assertEquals(-2.0, delta[2], 0.001);
        assertEquals("improved", SessionDebrief.trend(delta[0], true));
        assertEquals("declined", SessionDebrief.trend(delta[2], true));
        assertEquals("steady", SessionDebrief.trend(delta[1], true));
        assertEquals("first session", SessionDebrief.trend(delta[1], false));
        assertEquals("Test 3/10 · -2 vs last session", second.domainLine(2, first));
        assertEquals("Observe 5/10 · first session", first.domainLine(0, null));
    }

    @Test
    public void weakestDomainsOrderedWeakestFirstWithDeltaTieBreak() {
        SessionDebrief second = secondSession(firstSession());
        int[] weakest = second.weakestDomains(firstSession());
        assertArrayEquals(new int[]{2, 1, 3, 0}, weakest);
    }

    @Test
    public void nextFocusMapsWeakestDomainsToExerciseTypes() {
        SessionDebrief second = secondSession(firstSession());
        assertEquals(Arrays.asList("falsification", "interpretation"), second.focus.domains);
        assertEquals(Arrays.asList(
                "Coach K challenge - test the claim",
                "Decision Trainer - find the counter-example",
                "Decision Trainer - explain the choice",
                "Match Review - why it happened"), second.focus.exerciseTypes);
        List<String> lines = second.focus.lines(second);
        assertEquals("Test · 3/10 · Test the claim next", lines.get(0));
    }

    @Test
    public void nextFocusEndsWithAConcretePracticeTask() throws Exception {
        SessionDebrief second = secondSession(firstSession());
        assertNotNull(second.focus.practiceTask);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, second.focus.practiceTask.kind);
        assertTrue(second.focus.practiceTask.title.contains("falsification"));
        assertTrue(second.focus.practiceTask.instruction.contains("Next session"));
        assertTrue(second.focus.practiceTask.check.contains("Strong verdict"));
        List<String> lines = second.focus.lines(second);
        assertTrue(lines.get(lines.size() - 1).startsWith("Practice task: "));
        // The task survives the JSON round-trip.
        SessionDebrief back = SessionDebrief.fromJson(second.toJson().toString());
        assertNotNull(back.focus.practiceTask);
        assertEquals(second.focus.practiceTask.title, back.focus.practiceTask.title);
        assertEquals(second.focus.practiceTask.check, back.focus.practiceTask.check);
    }

    @Test
    public void loopResultFromJsonReadsNestedAndFlatRubric() throws Exception {
        SessionDebrief.LoopResult nested = SessionDebrief.LoopResult.fromJson(new JSONObject(
                "{\"exerciseId\":\"ex-1\",\"domain\":\"falsification\","
                + "\"rubric\":{\"observation\":7,\"interpretation\":6,\"falsification\":4,\"principle\":8},"
                + "\"dataVerdict\":\"challenged\",\"challenge\":\"What would prove this wrong?\"}"));
        assertNotNull(nested);
        assertEquals(7, nested.observation);
        assertEquals(4, nested.falsification);
        assertEquals("falsification", nested.domain);
        assertEquals("challenged", nested.dataVerdict);
        assertEquals("What would prove this wrong?", nested.challenge);
        assertTrue(nested.hasRubric);

        SessionDebrief.LoopResult flat = SessionDebrief.LoopResult.fromJson(new JSONObject(
                "{\"exerciseId\":\"ex-2\",\"observation\":5,\"interpretation\":5,"
                + "\"falsification\":5,\"principle\":5}"));
        assertNotNull(flat);
        assertTrue(flat.hasRubric);
        assertEquals("unavailable", flat.dataVerdict);
    }

    @Test
    public void loopResultFromJsonToleratesMissingFields() throws Exception {
        SessionDebrief.LoopResult r = SessionDebrief.LoopResult.fromJson(
                new JSONObject("{\"exerciseId\":\"ex-3\"}"));
        assertNotNull(r);
        assertFalse(r.hasRubric);
        assertEquals("unavailable", r.dataVerdict);
        assertNull(SessionDebrief.LoopResult.fromJson(new JSONObject("{\"domain\":\"observation\"}")));
        assertNull(SessionDebrief.LoopResult.fromJson(null));
    }

    @Test
    public void jsonRoundTripPreservesDebrief() throws Exception {
        SessionDebrief original = secondSession(firstSession());
        SessionDebrief back = SessionDebrief.fromJson(original.toJson().toString());
        assertNotNull(back);
        assertEquals("lesson-2", back.sessionId);
        assertEquals(original.overallScore(), back.overallScore());
        assertEquals(2, back.rubricResults);
        assertEquals(2, back.exercises);
        assertEquals(Arrays.asList("falsification", "interpretation"), back.focus.domains);
        assertEquals(0, back.dataChallenged);
    }

    @Test
    public void fromJsonReturnsNullWithoutSessionId() {
        assertNull(SessionDebrief.fromJson("{\"v\":1}"));
        assertNull(SessionDebrief.fromJson("not json"));
        assertNull(SessionDebrief.fromJson(""));
        assertNull(SessionDebrief.fromJson((String) null));
    }

    @Test
    public void storeRoundTripKeepsQualificationsAuditDebriefsAndFocus() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "FA Level 2";
        q.awardingBody = "The FA";
        p.qualifications.add(q);
        p.selfAudit.ratings[0] = 4;
        SessionDebrief.record(p, secondSession(firstSession()));
        assertTrue(new PracticalPortfolioStore(store).save(p));

        PracticalPortfolio loaded = new PracticalPortfolioStore(store).load();
        assertEquals(1, loaded.qualifications.size());
        assertEquals("FA Level 2", loaded.qualifications.get(0).name);
        assertEquals(4, loaded.selfAudit.ratings[0]);
        assertEquals(1, loaded.debriefs.size());
        assertEquals("lesson-2", loaded.latestDebrief().sessionId);
        // (7+5+3+5)/4 = 5.0, not 6: the in-memory debrief already scores 5, and
        // the round-trip preserves it exactly (means [7,5,3,5], exercises 2).
        assertEquals(5, loaded.latestDebrief().overallScore());
        assertNotNull(loaded.nextFocus);
        assertEquals(Arrays.asList("falsification", "interpretation"), loaded.nextFocus.domains);
    }

    @Test
    public void storeSkipsDebriefEntriesWithoutSessionId() {
        String raw = "{\"v\":1,\"qualifications\":[],\"audit\":{},\"auditNote\":\"\","
                + "\"debriefs\":[{\"sessionId\":\"good\",\"finishedAt\":1,\"exercises\":[],"
                + "\"means\":{\"observation\":5,\"interpretation\":5,\"falsification\":5,\"principle\":5},"
                + "\"rubricResults\":1},{\"nope\":1},\"junk\"]}";
        PracticalPortfolio loaded = PracticalPortfolioStore.parse(raw);
        assertEquals(1, loaded.debriefs.size());
        assertEquals("good", loaded.debriefs.get(0).sessionId);
    }

    @Test
    public void recordCapsAtThirtyAndKeepsLatestFocus() {
        PracticalPortfolio p = new PracticalPortfolio();
        for (int i = 0; i < 31; i++) {
            SessionDebrief d = SessionDebrief.build("s" + i,
                    Arrays.asList(scored("ex-1", "observation", 5, 5, 5, 5)), null, NOW + i);
            SessionDebrief.record(p, d);
        }
        assertEquals(30, p.debriefs.size());
        assertEquals("s1", p.debriefs.get(0).sessionId);
        assertEquals("s30", p.latestDebrief().sessionId);
        assertEquals("s30", p.nextFocus.fromSessionId);
    }

    private static PracticalPortfolio.RubricExercise rubricRecord(String id, long at,
                                                                  int o, int i, int f, int p) {
        PracticalPortfolio.RubricExercise e = new PracticalPortfolio.RubricExercise();
        e.exerciseId = id;
        e.domain = "observation";
        e.at = at;
        e.observation = o;
        e.interpretation = i;
        e.falsification = f;
        e.principle = p;
        e.passed = o >= 7 && i >= 7 && p >= 6 && f >= 6;
        return e;
    }

    @Test
    public void collectPrefersLatestPortfolioRubricRecord() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        p.rubricExercises.add(rubricRecord("ex-1", NOW, 5, 5, 5, 5));
        p.rubricExercises.add(rubricRecord("ex-1", NOW + 1000, 8, 6, 4, 6));
        p.rubricExercises.add(rubricRecord("ex-2", NOW + 1000, 6, 6, 6, 6));
        assertTrue(new PracticalPortfolioStore(store).save(p));

        List<SessionDebrief.LoopResult> results =
                SessionDebrief.collect(store, Arrays.asList("ex-1", "ex-2", "ex-3"));
        assertEquals(3, results.size());
        assertEquals(8, results.get(0).observation);
        assertEquals(4, results.get(0).falsification);
        assertEquals(NOW + 1000, results.get(0).at);
        assertEquals(6, results.get(1).observation);
        assertFalse(results.get(2).hasRubric);
        assertEquals("ex-3", results.get(2).exerciseId);

        SessionDebrief d = SessionDebrief.buildFromStore(store, "lesson-1",
                Arrays.asList("ex-1", "ex-2"), 0L, NOW + 2000);
        assertEquals(7.0, d.domainMean[0], 0.001);
        assertEquals(5.0, d.domainMean[2], 0.001);
        assertEquals(2, d.rubricResults);
        // buildFromStore was called with ex-1/ex-2 only, so exercises is 2: the 3
        // above is the collect() size, which also counts the unscored ex-3.
        assertEquals(2, d.exercises);
    }

    @Test
    public void collectFallsBackToSubmissionWithMappedKeys() throws Exception {
        MapStore store = new MapStore();
        org.json.JSONArray attempts = new org.json.JSONArray();
        org.json.JSONObject submission = new org.json.JSONObject();
        submission.put("module", "Training methodology");
        org.json.JSONObject rubric = new org.json.JSONObject();
        rubric.put("application", 6);
        rubric.put("specificity", 5);
        rubric.put("evidence", 8);
        rubric.put("reflection", 4);
        submission.put("rubric", rubric);
        submission.put("passed", true);
        submission.put("assessedAt", NOW);
        attempts.put(submission);
        store.put("practice.submissions.ex-2", attempts.toString());

        List<SessionDebrief.LoopResult> results =
                SessionDebrief.collect(store, Arrays.asList("ex-2"));
        assertEquals(1, results.size());
        assertEquals(8, results.get(0).observation);
        assertEquals(6, results.get(0).interpretation);
        assertEquals(4, results.get(0).falsification);
        assertEquals(5, results.get(0).principle);
        assertTrue(results.get(0).passed);
        assertEquals(NOW, results.get(0).at);
    }

    @Test
    public void collectSinceIgnoresStaleRecordFromAnEarlierSession() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        p.rubricExercises.add(rubricRecord("ex-1", NOW - 10_000, 9, 9, 9, 9));
        assertTrue(new PracticalPortfolioStore(store).save(p));

        SessionDebrief d = SessionDebrief.buildFromStore(store, "lesson-2",
                Arrays.asList("ex-1"), NOW, NOW + 1000);
        assertEquals(-1, d.overallScore());
        assertEquals("No rubric scores · 1 exercise", d.headline());
        assertTrue(d.focus.isEmpty());
    }

    @Test
    public void fromJsonReadsLaneDResultVerdictChallengeAndTime() throws Exception {
        SessionDebrief.LoopResult supports = SessionDebrief.LoopResult.fromJson(new JSONObject(
                "{\"exerciseId\":\"ex-1\",\"domain\":\"observation\",\"ranAt\":12345,"
                + "\"verdict\":\"SUPPORTS\","
                + "\"rubric\":{\"observation\":8,\"interpretation\":7,\"falsification\":6,\"principle\":6},"
                + "\"challenge\":{\"text\":\"What would prove this wrong?\",\"anchor\":\"pitch\"}}"));
        assertNotNull(supports);
        assertEquals("confirmed", supports.dataVerdict);
        assertEquals("What would prove this wrong?", supports.challenge);
        assertEquals(12345L, supports.at);
        assertFalse(supports.dataUnavailable);

        SessionDebrief.LoopResult contradicts = SessionDebrief.LoopResult.fromJson(new JSONObject(
                "{\"exerciseId\":\"ex-2\",\"verdict\":\"CONTRADICTS\","
                + "\"rubric\":{\"observation\":5,\"interpretation\":5,\"falsification\":5,\"principle\":5}}"));
        assertEquals("challenged", contradicts.dataVerdict);

        SessionDebrief.LoopResult thin = SessionDebrief.LoopResult.fromJson(new JSONObject(
                "{\"exerciseId\":\"ex-3\",\"verdict\":\"TOO_THIN\","
                + "\"challengeUnavailable\":\"Coach K is unavailable\"}"));
        assertEquals("unavailable", thin.dataVerdict);
        assertTrue(thin.dataUnavailable);
        assertFalse(thin.hasRubric);
    }

    @Test
    public void closeSessionFromStoreRecordsAndFocus() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        p.rubricExercises.add(rubricRecord("ex-1", NOW, 8, 6, 4, 6));
        p.rubricExercises.add(rubricRecord("ex-2", NOW, 8, 6, 4, 6));
        assertTrue(new PracticalPortfolioStore(store).save(p));

        SessionDebrief d = SessionDebrief.closeSessionFromStore(store, "lesson-1",
                Arrays.asList("ex-1", "ex-2"), NOW - 1000, NOW);
        assertEquals("lesson-1", d.sessionId);
        assertEquals(8.0, d.domainMean[0], 0.001);
        assertEquals(4.0, d.domainMean[2], 0.001);
        assertEquals(1, SessionDebrief.history(store).size());
        SessionDebrief.NextSessionFocus focus = SessionDebrief.nextFocus(store);
        assertNotNull(focus);
        assertEquals(Arrays.asList("falsification", "interpretation"), focus.domains);
    }

    @Test
    public void storeRoundTripKeepsRubricExercises() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        p.rubricExercises.add(rubricRecord("ex-1", NOW, 8, 7, 6, 6));
        assertTrue(new PracticalPortfolioStore(store).save(p));
        PracticalPortfolio loaded = new PracticalPortfolioStore(store).load();
        assertEquals(1, loaded.scoredExerciseCount());
        assertEquals(8, loaded.rubricExercises.get(0).observation);
        assertTrue(loaded.rubricExercises.get(0).passed);
    }

    @Test
    public void storedRoundTripKeepsVerdictAndChallenge() {
        MapStore store = new MapStore();
        FeedbackRubric rubric = new FeedbackRubric(store);
        FeedbackRubric.RubricResult result = rubric.score(
                "12 turnovers at minute 23, our midfield",
                "This suggests we lose the ball in midfield",
                "If turnovers are equal with the pivot open, this reading is wrong",
                "Our principle is rest defence 3+1 at all times");
        FeedbackDataCheck.Result check = new FeedbackDataCheck.Result(
                FeedbackDataCheck.Verdict.SUPPORTS,
                Arrays.asList("You said turnovers are in midfield — the log shows 12 turnovers, "
                        + "15% in the defensive third, 69% in the middle third, 15% in the attacking third.",
                        "That matches what the log shows."),
                true, Arrays.asList("turnover"), 1, "us");
        rubric.record(result, "ex-1", "decision", check);
        long at = new PracticalPortfolioStore(store).load().rubricExercises.get(0).at;
        assertTrue(at > 0);
        rubric.recordChallenge("ex-1", at,
                new Challenger.Challenge("What would prove this wrong?", "pitch-zone:middle-third"), null);

        List<SessionDebrief.LoopResult> results = SessionDebrief.collect(store, Arrays.asList("ex-1"));
        assertEquals(1, results.size());
        assertEquals("confirmed", results.get(0).dataVerdict);
        assertEquals("What would prove this wrong?", results.get(0).challenge);
        assertFalse(results.get(0).dataUnavailable);

        SessionDebrief d = SessionDebrief.buildFromStore(store, "lesson-1",
                Arrays.asList("ex-1"), 0L, at + 1000);
        assertEquals("Data · 1 confirmed · 0 challenged · 0 unavailable", d.verdictLine());
        assertEquals(Arrays.asList("What would prove this wrong?"), d.challenges);
    }

    @Test
    public void storedRecordWrittenBeforeVerdictStorageReadsUnavailable() {
        MapStore store = new MapStore();
        PracticalPortfolio p = new PracticalPortfolio();
        p.rubricExercises.add(rubricRecord("ex-old", NOW, 8, 7, 6, 6));
        assertTrue(new PracticalPortfolioStore(store).save(p));

        List<SessionDebrief.LoopResult> results = SessionDebrief.collect(store, Arrays.asList("ex-old"));
        assertEquals(1, results.size());
        assertEquals("unavailable", results.get(0).dataVerdict);
        assertEquals("", results.get(0).challenge);
        assertTrue(results.get(0).dataUnavailable);

        SessionDebrief d = SessionDebrief.buildFromStore(store, "lesson-1",
                Arrays.asList("ex-old"), 0L, NOW + 1000);
        assertEquals("Data · 0 confirmed · 0 challenged · 1 unavailable", d.verdictLine());
        assertTrue(d.challenges.isEmpty());
    }

    @Test
    public void closeSessionRecordsAndNextFocusSelectorReadsIt() {
        MapStore store = new MapStore();
        SessionDebrief d = SessionDebrief.closeSession(store, "lesson-1",
                Arrays.asList(scored("ex-1", "observation", 8, 6, 4, 6)), NOW);
        assertEquals("lesson-1", d.sessionId);
        assertEquals(1, SessionDebrief.history(store).size());
        SessionDebrief.NextSessionFocus focus = SessionDebrief.nextFocus(store);
        assertNotNull(focus);
        assertEquals("lesson-1", focus.fromSessionId);
        assertEquals("falsification", focus.domains.get(0));
    }
}
