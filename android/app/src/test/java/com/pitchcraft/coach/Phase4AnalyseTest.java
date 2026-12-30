package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Phase 4 Analyse hub (23 Dec 2026, Batch 4): saved-finding lifecycle,
 * graded feedback loop, worked-example depth audit, and explainer
 * completeness for the six previously one-line metrics. Split from the
 * lane-G Phase45EliteTest: the grouped VAEP transfer validation and
 * engine insight envelope tests are Phase 5 and land with Batch 5, not
 * here. Synthetic fixtures are labelled synthetic; no real-match claim
 * rests on them.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Phase4AnalyseTest {

    private static final class MapKv implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
        public void remove(String key) { map.remove(key); }
    }

    private static void assertSixParts(MetricExplainer.Explanation e) {
        assertEquals(6, e.linesEn().length);
        assertEquals(6, e.linesDe().length);
        assertTrue(e.textEn().contains("Does not prove: "));
        assertTrue(e.textEn().contains("Sample & uncertainty: "));
        assertTrue(e.textEn().contains("Provenance: "));
        assertTrue(e.textDe().contains("Beweist nicht: "));
        assertTrue(e.textDe().contains("Herkunft: "));
    }

    @Test
    public void explainerRegistryCoversAnalyseMetrics() {
        List<String> ids = MetricExplainer.metricIds();
        assertEquals(17, ids.size());
        for (String id : new String[]{"xg", "xa", "ppda", "progression",
                "benchmark", "xt", "vaep", "field-tilt", "tracking-speed",
                "counts", "network", "sequences", "xpass",
                "win-probability", "per-90", "set-piece-value",
                "load-ratio"}) {
            assertTrue(id, ids.contains(id));
        }
    }

    @Test
    public void extraExplainersCarrySixPartsAndRefuseThin() {
        assertSixParts(MetricExplainer.xpass("A", 200, 170, 160, false, 0,
                0, 0, "synthetic", MetricExplainer.DataKind.EVENT));
        assertTrue(MetricExplainer.xpass("A", 10, 9, 8, false, 0, 0, 0,
                "synthetic", MetricExplainer.DataKind.EVENT).refused);
        MetricExplainer.Explanation win = MetricExplainer.winProbability(
                "A", "B", 0.5, 0.25, 0.25, 20, 20, 0, 0, 0,
                "synthetic", MetricExplainer.DataKind.EVENT);
        assertSixParts(win);
        assertTrue(win.sampleEn.contains("transfer ASSUMED"));
        assertTrue(MetricExplainer.winProbability("A", "B", 0, 0, 0, 2, 20,
                0, 0, 0, "synthetic", MetricExplainer.DataKind.EVENT).refused);
        assertSixParts(MetricExplainer.per90("P", "xG", "xG", 4, 900, 0.30,
                20, "synthetic", MetricExplainer.DataKind.EVENT));
        assertTrue(MetricExplainer.per90("P", "xG", "xG", 4, 900, 0.30, 3,
                "synthetic", MetricExplainer.DataKind.EVENT).refused);
        assertSixParts(MetricExplainer.setPieceValue("A", 20, 1.2, 6, 100,
                0.04, "synthetic", MetricExplainer.DataKind.EVENT));
        assertTrue(MetricExplainer.setPieceValue("A", 3, 0.5, 1, 100, 0.04,
                "synthetic", MetricExplainer.DataKind.EVENT).refused);
        assertSixParts(MetricExplainer.sequences("A", 100, 40, 15, 12,
                "synthetic", MetricExplainer.DataKind.EVENT));
        assertTrue(MetricExplainer.sequences("A", 5, 2, 1, 1,
                "synthetic", MetricExplainer.DataKind.EVENT).refused);
        MetricExplainer.Explanation load = MetricExplainer.loadRatio("P",
                1.45, 28, "synthetic log", MetricExplainer.DataKind.USER_LOG);
        assertSixParts(load);
        assertTrue(load.doesNotProveEn.contains("injury"));
        assertTrue(MetricExplainer.loadRatio("P", 1.45, 5, "synthetic",
                MetricExplainer.DataKind.USER_LOG).refused);
    }

    @Test
    public void vaepExplainerNamesFittedLabelNotAssumed() {
        MetricExplainer.Explanation e = MetricExplainer.vaep(null, "synthetic",
                MetricExplainer.DataKind.EVENT);
        assertTrue(e.provenanceEn.contains("FITTED (StatsBomb open data, 422 matches"));
        assertTrue(e.provenanceEn.contains("fitting minimum, not validation"));
        assertFalse(e.provenanceEn.contains("ASSUMED/UNCALIBRATED"));
    }

    @Test
    public void savedFindingLifecycleRevisitAndExport() throws Exception {
        MapKv kv = new MapKv();
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        long t0 = 1_700_000_000_000L;
        SavedAnalysisStore.Saved a = store.add(t0, "A v B", "events", "62'",
                "Pressing trap on the left.", Arrays.asList("Measured: PPDA 6.0"),
                "Check next match left-side build-up.", "ppda");
        SavedAnalysisStore.Saved b = store.add(t0, "C v D", "link", "",
                "Second finding same millisecond.", null);
        assertNotNull(a);
        assertNotNull(b);
        assertFalse(a.id.equals(b.id));
        assertEquals(2, store.openCount());
        // Not due immediately; due after 7 days, oldest first.
        assertTrue(store.revisitQueue(t0).isEmpty());
        assertEquals(2, store.revisitQueue(
                t0 + SavedAnalysisStore.REVISIT_AFTER_MS).size());
        assertTrue(store.setStatus(a.id, SavedAnalysisStore.STATUS_CONFIRMED,
                t0 + SavedAnalysisStore.REVISIT_AFTER_MS));
        List<SavedAnalysisStore.Saved> queue = store.revisitQueue(
                t0 + SavedAnalysisStore.REVISIT_AFTER_MS);
        assertEquals(1, queue.size());
        assertEquals(b.id, queue.get(0).id);
        assertFalse(store.setStatus("nope", "confirmed", t0));
        // Persisted + exported with labels.
        SavedAnalysisStore reopened = new SavedAnalysisStore(kv);
        assertEquals("confirmed", reopened.all().get(1).status);
        String md = reopened.exportMarkdown(false);
        assertTrue(md.contains("Pressing trap"));
        assertTrue(md.contains("Measured: PPDA 6.0"));
        assertTrue(md.contains("Next check: Check next match"));
        assertTrue(md.contains("does not confirm it"));
        // Parse rather than pin raw text: org.json escapes "/" in the
        // schema tag, so a substring pin would test the escaper, not us.
        org.json.JSONObject exported =
                new org.json.JSONObject(reopened.exportJson());
        assertEquals("trequo.saved-findings/1", exported.getString("schema"));
        org.json.JSONArray findings = exported.getJSONArray("findings");
        assertEquals(2, findings.length());
        boolean sawPpda = false;
        for (int i = 0; i < findings.length(); i++) {
            if ("ppda".equals(findings.getJSONObject(i).optString("metricId"))) {
                sawPpda = true;
            }
        }
        assertTrue(sawPpda);
    }

    @Test
    public void oldSavedRecordReadsAsOpenFinding() {
        MapKv kv = new MapKv();
        kv.put(SavedAnalysisStore.KEY,
                "[{\"id\":\"a1\",\"at\":1,\"title\":\"Old\",\"basis\":\"events\","
                        + "\"moment\":\"\",\"note\":\"legacy\",\"evidence\":[]}]");
        SavedAnalysisStore.Saved s = new SavedAnalysisStore(kv).all().get(0);
        assertEquals(SavedAnalysisStore.STATUS_OPEN, s.status);
        assertEquals("", s.nextCheck);
    }

    @Test
    public void gradedFeedbackLoopHistoryWeakestAndMasteryGuard() {
        MapKv kv = new MapKv();
        GradedAssignment.Submission sub = new GradedAssignment.Submission();
        sub.artefact = repeat("evidence ", 40);
        sub.scores[0] = 2; sub.scores[1] = 1; sub.scores[2] = 2; sub.scores[3] = 2;
        assertEquals(1, sub.weakestCriterion());
        assertTrue(sub.nextAction(false).contains("Reasoning"));
        assertFalse(sub.masteryTrend());
        sub.history.add(sub.percent());
        sub.scores[1] = 3;
        sub.history.add(sub.percent());
        assertTrue(sub.deltaVsPrevious() > 0);
        assertTrue(sub.masteryTrend());
        assertTrue(GradedAssignment.save(kv, "t1", sub));
        GradedAssignment.Submission loaded = GradedAssignment.load(kv, "t1");
        assertEquals(2, loaded.history.size());
        assertTrue(loaded.nextAction(true).contains("Nächster Schritt"));
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    @Test
    public void workedExampleDepthAuditNamesThinParts() {
        GuidedExample.LessonData d = new GuidedExample.LessonData();
        d.id = "l1";
        d.title = "Synthetic lesson";
        d.outcome = "Read the press.";
        d.scenes.add(new GuidedExample.Beat("Scene", "Read it."));
        GuidedExample.Example thin = GuidedExample.fromLesson(d, false);
        List<String> missing = GuidedExample.missingDepth(thin, false);
        assertTrue(missing.toString(), missing.size() >= 3);
        assertTrue(GuidedExample.depthLine(thin, false).contains("Thin example"));

        GuidedExample.LessonData full = new GuidedExample.LessonData();
        full.id = "l2";
        full.title = "Synthetic full";
        full.stage = "Mastery";
        full.outcome = "Read the press.";
        full.professionalStandard = "Standard.";
        full.transferChallenge = "Transfer.";
        full.practicalTask = "Tag three moments.";
        full.nextLessonId = "l3";
        full.nextLessonTitle = "Next";
        full.teachingPoints.add("Point one.");
        full.critique.add(new String[]{"Trap A", "Fails because."});
        full.critique.add(new String[]{"Trap B", "Fails too."});
        for (int i = 0; i < 3; i++) {
            full.scenes.add(new GuidedExample.Beat("Scene " + i, "Read " + i));
        }
        GuidedExample.Example deep = GuidedExample.fromLesson(full, false);
        assertTrue(GuidedExample.missingDepth(deep, false).toString(),
                GuidedExample.missingDepth(deep, false).isEmpty());
        assertTrue(GuidedExample.depthLine(deep, false).contains("Full depth"));
    }
}
