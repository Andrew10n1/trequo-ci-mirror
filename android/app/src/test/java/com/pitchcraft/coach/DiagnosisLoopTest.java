package com.pitchcraft.coach;

/* DiagnosisLoop (I-1, I-2, I-5; 5 Dec 2026): first-attempt split, theme verdicts, cross-surface
   triangulation, retrieval-log aggregation, the weakest-theme line and nextPractice pointers.
   The honesty guards are the point of most tests: a single first attempt never diagnoses, one
   surface is a hint with its n, a diagnosis needs >=2 surfaces each with n>=2, and a missing
   GameLab store contributes nothing instead of invented evidence. */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
public class DiagnosisLoopTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static final long T = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;

    private static JSONObject scenario(String id, String theme) throws Exception {
        return scenario(id, theme, null);
    }

    private static JSONObject scenario(String id, String theme, JSONObject nextPractice) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("theme", theme);
        s.put("title", "Scenario " + id);
        if (nextPractice != null) s.put("nextPractice", nextPractice);
        return s;
    }

    private static JSONObject nextPractice(String kind, String id, String label) throws Exception {
        return new JSONObject().put("kind", kind).put("id", id).put("label", label);
    }

    private static JSONArray scenarios(JSONObject... items) {
        JSONArray a = new JSONArray();
        for (JSONObject s : items) a.put(s);
        return a;
    }

    private static JSONArray tracks(Object... nameAndLessons) throws Exception {
        JSONArray out = new JSONArray();
        for (int i = 0; i + 1 < nameAndLessons.length; i += 2) {
            JSONObject t = new JSONObject();
            t.put("name", nameAndLessons[i]);
            JSONArray lessons = new JSONArray();
            for (String id : (String[]) nameAndLessons[i + 1]) {
                lessons.put(new JSONObject().put("id", id).put("name", id));
            }
            t.put("lessons", lessons);
            out.put(t);
        }
        return out;
    }

    private static JSONObject attempt(String scenarioId, String verdict, String cueReading,
                                      long at, long due) throws Exception {
        return new JSONObject().put("scenarioId", scenarioId).put("verdict", verdict)
                .put("cueReading", cueReading).put("at", at).put("due", due).put("box", 0);
    }

    private static void putAttempts(MapKv kv, JSONObject... attempts) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject x : attempts) a.put(x);
        kv.put("decision.v1", new JSONObject().put("attempts", a).toString());
    }

    /** Retrieval log for one lesson: {@code misses} wrong then the rest right, all at {@code at}. */
    private static String retrievalLog(String lessonId, int misses, int total, long at) throws Exception {
        JSONArray log = new JSONArray();
        for (int i = 0; i < total; i++) {
            log.put(new JSONObject().put("lessonId", lessonId).put("q", i)
                    .put("correct", i >= misses).put("at", at + i));
        }
        return log.toString();
    }

    private static DiagnosisLoop.ThemeVerdict verdict(List<DiagnosisLoop.ThemeVerdict> vs, String theme) {
        for (DiagnosisLoop.ThemeVerdict v : vs) if (theme.equals(v.theme)) return v;
        return null;
    }

    @Test public void firstAttemptSplitSeparatesSkillFromPractice() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "risky", "thin", T, T + DAY),
                attempt("s1", "strong", "complete", T + 2 * DAY, T + 3 * DAY),
                attempt("s1", "strong", "complete", T + 2 * DAY + 5 * 60_000L, T + 3 * DAY));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing")), null, null, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Pressing");
        assertNotNull(v);
        assertEquals(2, v.firstN);
        assertEquals(1, v.firstStrong);
        assertEquals(1, v.repeatN);
        assertEquals(1, v.repeatStrong);
        assertEquals(DiagnosisLoop.Status.NONE, v.status);
    }

    @Test public void storedFirstFlagWinsOverSequence() throws Exception {
        JSONArray attempts = new JSONArray();
        JSONObject a1 = attempt("s1", "strong", "complete", T, T + DAY).put("first", true);
        // Sequence alone would call this a first attempt (due passed); the stored flag says repeat.
        JSONObject a2 = attempt("s1", "strong", "complete", T + 2 * DAY, T + 3 * DAY).put("first", false);
        attempts.put(a1);
        attempts.put(a2);
        List<Boolean> flags = DiagnosisLoop.firstFlags(attempts);
        assertEquals(2, flags.size());
        assertTrue(flags.get(0));
        assertFalse(flags.get(1));
    }

    @Test public void singleFirstAttemptNeverDiagnoses() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv, attempt("s1", "risky", "thin", T, T + DAY));
        kv.put("quiz.l1", "4/5"); // one miss only
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing")), tracks("Pressing", new String[]{"l1"}), null, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Pressing");
        assertNotNull(v);
        assertEquals(1, v.firstN);
        assertEquals(DiagnosisLoop.Status.NONE, v.status);
        assertEquals("", DiagnosisLoop.weakestThemeLine(vs));
    }

    @Test public void twoSurfacesAgreeingIsADiagnosis() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "risky", "thin", T, T + DAY),
                attempt("s1", "risky", "partial", T + 2 * DAY, T + 3 * DAY));
        kv.put("retrieval.log.v1", retrievalLog("l1", 3, 5, T));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing", nextPractice("gamelab", "pos-press",
                        "Game Lab: Defending against a patient possession team"))),
                tracks("Pressing", new String[]{"l1"}), null, kv, T + DAY);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Pressing");
        assertNotNull(v);
        assertEquals(DiagnosisLoop.Status.DIAGNOSIS, v.status);
        assertEquals(2, v.signals().size());
        assertNotNull(v.nextPractice);
        assertEquals("pos-press", v.nextPractice.id);
        String line = DiagnosisLoop.weakestThemeLine(vs);
        assertTrue(line, line.contains("Weakest theme: Pressing"));
        assertTrue(line, line.contains("0 of 2 first attempts strong"));
        assertTrue(line, line.contains("Practise next: Game Lab: Defending against a patient possession team."));
    }

    @Test public void oneSurfaceIsAHintShownWithItsN() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "risky", "thin", T, T + DAY),
                attempt("s1", "defensible", "partial", T + 2 * DAY, T + 3 * DAY));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing")), null, null, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Pressing");
        assertEquals(DiagnosisLoop.Status.HINT, v.status);
        String line = DiagnosisLoop.weakestThemeLine(vs);
        assertTrue(line, line.contains("Possible weak spot: Pressing"));
        assertTrue(line, line.contains("One surface only, not a diagnosis yet."));
        assertTrue(line, line.contains("0 of 2 first attempts strong"));
    }

    @Test public void quizSurfaceAggregatesMissesPerTheme() throws Exception {
        MapKv kv = new MapKv();
        kv.put("quiz.l1", "1/5");
        kv.put("quiz.l2", "3/3");
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Pressing", new String[]{"l1", "l2"}), null, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Pressing");
        assertNotNull(v);
        assertEquals(1, v.surfaces.size());
        assertEquals("Quiz", v.surfaces.get(0).name);
        assertEquals("surface n is the denominator, not the miss count", 8, v.surfaces.get(0).n);
        assertTrue(v.surfaces.get(0).detail,
                v.surfaces.get(0).detail.contains("4 of 8 missed (50% missed, 2 lessons)"));
        assertEquals(DiagnosisLoop.Status.HINT, v.status);
    }

    @Test public void quizSurfaceNeedsMissRateAndMinimumN() throws Exception {
        // Audit Area 3 (12 Dec 2026): denominator-aware. 1 of 5 missed (20%) is not a signal.
        MapKv kv = new MapKv();
        kv.put("quiz.l1", "4/5");
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Pressing", new String[]{"l1"}), null, kv);
        assertTrue("20% missed is below the miss-rate gate", vs.isEmpty());
        // 2 misses of 100 must not read like 2 of 2.
        MapKv big = new MapKv();
        big.put("quiz.l1", "98/100");
        assertTrue("2 of 100 missed is not weakness", DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Pressing", new String[]{"l1"}), null, big).isEmpty());
        // 2 of 2 missed is 100% but below the minimum n.
        MapKv small = new MapKv();
        small.put("quiz.l1", "0/2");
        assertTrue("n=2 is below the minimum denominator", DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Pressing", new String[]{"l1"}), null, small).isEmpty());
        // Exactly at the gate: 2 of 5 missed = 40%, n=5 signals.
        MapKv gate = new MapKv();
        gate.put("quiz.l1", "3/5");
        DiagnosisLoop.ThemeVerdict v = verdict(DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Pressing", new String[]{"l1"}), null, gate), "Pressing");
        assertNotNull(v);
        assertEquals(DiagnosisLoop.Status.HINT, v.status);
        assertEquals(5, v.surfaces.get(0).n);
    }

    @Test public void retrievalLogAggregationIsNewWork() throws Exception {
        MapKv kv = new MapKv();
        JSONArray log = new JSONArray(retrievalLog("b1", 3, 5, T));
        log.put(new JSONObject().put("lessonId", "unknown-lesson").put("q", 0)
                .put("correct", false).put("at", T + 9));
        kv.put("retrieval.log.v1", log.toString());
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(), tracks("Build-up", new String[]{"b1"}), null, kv, T + DAY);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Build-up");
        assertNotNull(v);
        assertEquals(1, v.surfaces.size());
        assertEquals("Retrieval", v.surfaces.get(0).name);
        assertEquals("surface n is the denominator", 5, v.surfaces.get(0).n);
        assertTrue(v.surfaces.get(0).detail,
                v.surfaces.get(0).detail.contains("2 of 5 recalled (3 missed, 60% missed)"));
    }

    @Test public void gameLabSurfaceAbsentWhenStoreDoesNotExist() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "risky", "thin", T, T + DAY),
                attempt("s1", "risky", "partial", T + 2 * DAY, T + 3 * DAY));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing")), null, null, kv);
        for (DiagnosisLoop.Surface s : verdict(vs, "Pressing").surfaces) {
            assertNotEquals("no GameLab store on main, so no GameLab surface may appear",
                    "GameLab", s.name);
        }
    }

    @Test public void gameLabSurfaceReadsThePersistenceContract() throws Exception {
        MapKv kv = new MapKv();
        kv.put("gamelab.evidence.v1", new JSONObject().put("results", new JSONArray()
                .put(new JSONObject().put("scenarioId", "hp-buildup").put("status", "exposed").put("at", T))
                .put(new JSONObject().put("scenarioId", "hp-buildup").put("status", "exposed").put("at", T + 1))
                .put(new JSONObject().put("scenarioId", "hp-buildup").put("status", "partial").put("at", T + 2))
                .put(new JSONObject().put("scenarioId", "lead-80").put("status", "exposed").put("at", T + 3))
                ).toString());
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(scenarios(), null, null, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Build-up");
        assertNotNull(v);
        assertEquals(1, v.surfaces.size());
        assertEquals("GameLab", v.surfaces.get(0).name);
        assertEquals(2, v.surfaces.get(0).n);
        // "partial" is not weakness, and one exposed lead-80 is below the n>=2 bar.
        assertNull(verdict(vs, "Game management"));
    }

    @Test public void reviewSurfaceCountsSelfMarkedProblems() throws Exception {
        MapKv kv = new MapKv();
        kv.put("matchreview.v1", new JSONObject().put("reviews", new JSONArray()
                .put(new JSONObject().put("problemId", "turnovers"))
                .put(new JSONObject().put("problemId", "rest-defence"))
                ).toString());
        JSONArray problems = new JSONArray()
                .put(new JSONObject().put("id", "turnovers").put("principleHint", "transition"))
                .put(new JSONObject().put("id", "rest-defence").put("principleHint", "transition"))
                .put(new JSONObject().put("id", "press-no-win").put("principleHint", "defence"));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(scenarios(), null, problems, kv);
        DiagnosisLoop.ThemeVerdict v = verdict(vs, "Transition");
        assertNotNull(v);
        assertEquals("Match Review", v.surfaces.get(0).name);
        assertEquals(2, v.surfaces.get(0).n);
    }

    @Test public void reviewSurfaceNeedsTwoReviews() throws Exception {
        MapKv kv = new MapKv();
        kv.put("matchreview.v1", new JSONObject().put("reviews", new JSONArray()
                .put(new JSONObject().put("problemId", "turnovers"))).toString());
        JSONArray problems = new JSONArray()
                .put(new JSONObject().put("id", "turnovers").put("principleHint", "transition"));
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(scenarios(), null, problems, kv);
        assertTrue(vs.isEmpty());
    }

    @Test public void nextPracticeParsing() throws Exception {
        assertNull(DiagnosisLoop.nextPracticeFor(null));
        assertNull(DiagnosisLoop.nextPracticeFor(scenario("s1", "Pressing")));
        assertNull("an incomplete pointer is no pointer",
                DiagnosisLoop.nextPracticeFor(scenario("s1", "Pressing",
                        new JSONObject().put("kind", "gamelab").put("id", "pos-press"))));
        DiagnosisLoop.NextPractice np = DiagnosisLoop.nextPracticeFor(
                scenario("s1", "Pressing", nextPractice("gamelab", "pos-press", "Game Lab: press")));
        assertEquals("gamelab", np.kind);
        assertEquals("pos-press", np.id);
        assertEquals("Game Lab: press", np.label);
    }

    @Test public void weakestPicksLowestFirstAttemptRate() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "risky", "thin", T, T + DAY),
                attempt("s1", "risky", "partial", T + 2 * DAY, T + 3 * DAY),
                attempt("s2", "strong", "complete", T, T + DAY),
                attempt("s2", "risky", "thin", T + 2 * DAY, T + 3 * DAY),
                attempt("s2", "risky", "thin", T + 4 * DAY, T + 5 * DAY));
        JSONArray log = new JSONArray(retrievalLog("l1", 3, 5, T));
        JSONArray log2 = new JSONArray(retrievalLog("l2", 3, 5, T));
        for (int i = 0; i < log2.length(); i++) log.put(log2.optJSONObject(i));
        kv.put("retrieval.log.v1", log.toString());
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing"), scenario("s2", "Transition")),
                tracks("Pressing", new String[]{"l1"}, "Transition", new String[]{"l2"}), null, kv, T + DAY);
        assertEquals(DiagnosisLoop.Status.DIAGNOSIS, verdict(vs, "Pressing").status);
        assertEquals(DiagnosisLoop.Status.DIAGNOSIS, verdict(vs, "Transition").status);
        assertEquals("Pressing", DiagnosisLoop.weakest(vs).theme);
    }

    @Test public void decisionTotalsSplitFirstFromRepeat() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "strong", "complete", T, T + DAY),
                attempt("s1", "strong", "complete", T + 60_000L, T + DAY),
                attempt("s1", "risky", "thin", T + 2 * DAY, T + 3 * DAY));
        int[] totals = DiagnosisLoop.decisionTotals(scenarios(scenario("s1", "Pressing")), kv);
        assertArrayEquals(new int[]{1, 2, 1, 1}, totals);
    }

    @Test public void retrievalEvidenceOlderThan90DaysNoLongerSignals() throws Exception {
        // Audit Area 3 (12 Dec 2026): recency. Same log, read 91 days later: no signal.
        MapKv kv = new MapKv();
        kv.put("retrieval.log.v1", retrievalLog("l1", 4, 5, T));
        assertTrue(DiagnosisLoop.themeVerdicts(scenarios(),
                tracks("Pressing", new String[]{"l1"}), null, kv, T + 91 * DAY).isEmpty());
        DiagnosisLoop.ThemeVerdict recent = verdict(DiagnosisLoop.themeVerdicts(scenarios(),
                tracks("Pressing", new String[]{"l1"}), null, kv, T + 89 * DAY), "Pressing");
        assertNotNull(recent);
        assertEquals(DiagnosisLoop.Status.HINT, recent.status);
        // Entries without a timestamp cannot be aged and are kept.
        MapKv legacy = new MapKv();
        JSONArray log = new JSONArray();
        for (int i = 0; i < 5; i++) {
            log.put(new JSONObject().put("lessonId", "l1").put("q", i).put("correct", i >= 3));
        }
        legacy.put("retrieval.log.v1", log.toString());
        assertNotNull(verdict(DiagnosisLoop.themeVerdicts(scenarios(),
                tracks("Pressing", new String[]{"l1"}), null, legacy, T + 365 * DAY), "Pressing"));
    }

    @Test public void weakestRanksDiagnosisWithoutFirstAttemptsOnMissRate() throws Exception {
        // Audit Area 3: a quiz+retrieval diagnosis has no decision first attempts; it must
        // still rank, by its worst miss rate, instead of never winning weakest().
        MapKv kv = new MapKv();
        kv.put("quiz.l1", "1/5"); // Pressing: 80% missed
        kv.put("quiz.l2", "3/5"); // Transition: 40% missed
        JSONArray log = new JSONArray(retrievalLog("l1", 4, 5, T));
        JSONArray log2 = new JSONArray(retrievalLog("l2", 2, 5, T));
        for (int i = 0; i < log2.length(); i++) log.put(log2.optJSONObject(i));
        kv.put("retrieval.log.v1", log.toString());
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(scenarios(),
                tracks("Pressing", new String[]{"l1"}, "Transition", new String[]{"l2"}),
                null, kv, T + DAY);
        assertEquals(DiagnosisLoop.Status.DIAGNOSIS, verdict(vs, "Pressing").status);
        assertEquals(DiagnosisLoop.Status.DIAGNOSIS, verdict(vs, "Transition").status);
        assertEquals(0, verdict(vs, "Pressing").firstN);
        assertEquals("Pressing", DiagnosisLoop.weakest(vs).theme);
    }

    @Test public void corruptStoresNeverCrashAggregation() throws Exception {
        MapKv kv = new MapKv();
        kv.put("decision.v1", "not json at all");
        kv.put("retrieval.log.v1", "{broken");
        kv.put("gamelab.evidence.v1", "[]");
        kv.put("matchreview.v1", "[]");
        List<DiagnosisLoop.ThemeVerdict> vs = DiagnosisLoop.themeVerdicts(
                scenarios(scenario("s1", "Pressing")), tracks("Pressing", new String[]{"l1"}), null, kv);
        assertTrue(vs.isEmpty());
    }
}
