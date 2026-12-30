package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane B guidance: question carry-through (ordering/highlight/next
 * action), AnalysisLearn mastery/recommended-next, and explainer
 * completeness for the new metrics. Pure logic, map-backed store.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GuidanceCarryTest {

    private static Context ctx() {
        return ApplicationProvider.getApplicationContext();
    }

    private static KeyValueStore store() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }

            @Override public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    @Test public void everyQuestionHighlightsRealMetricsAndPhases() {
        for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
            assertFalse(q.id, AnalyseJourney.metricIds(q.id).isEmpty());
            assertFalse(q.id, AnalyseJourney.phaseIds(q.id).isEmpty());
            for (String metric : AnalyseJourney.metricIds(q.id)) {
                assertTrue(metric, MetricExplainer.metricIds().contains(metric));
                assertTrue(AnalyseJourney.highlightsMetric(q.id, metric));
            }
        }
        assertTrue(AnalyseJourney.metricIds(null).isEmpty());
        assertTrue(AnalyseJourney.metricIds("nope").isEmpty());
        assertFalse(AnalyseJourney.highlightsMetric(null, "xg"));
        assertFalse(AnalyseJourney.highlightsPhase("press", "setpieces"));
        assertTrue(AnalyseJourney.highlightsPhase("press", "pressing"));
    }

    @Test public void orderingPutsQuestionMetricsFirstAndHidesNothing() {
        List<String> cards = Arrays.asList(
                "xg", "xa", "ppda", "progression", "field-tilt", "xt", "vaep");
        List<String> ordered = AnalyseJourney.orderForQuestion(cards, "press", s -> s);
        assertEquals(cards.size(), ordered.size());
        assertEquals("ppda", ordered.get(0));
        assertTrue(ordered.containsAll(cards));
        // No question: order untouched.
        assertEquals(cards, AnalyseJourney.orderForQuestion(cards, null, s -> s));
        assertEquals(cards, AnalyseJourney.orderForQuestion(cards, "unknown", s -> s));
        assertTrue(AnalyseJourney.<String>orderForQuestion(null, "press", s -> s).isEmpty());
    }

    @Test public void phaseOrderingCarriesQuestionIntoGuidedMatch() {
        List<String> phases = Arrays.asList(
                "buildup", "pressing", "transitions", "finalthird", "setpieces", "gamestate");
        List<String> ordered = AnalyseJourney.orderPhasesForQuestion(phases, "concede", s -> s);
        assertEquals("transitions", ordered.get(0));
        assertEquals(phases.size(), ordered.size());
        assertTrue(ordered.containsAll(phases));
    }

    @Test public void nextAfterEvidenceAlwaysOneConcreteAction() {
        for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
            for (int reads : new int[]{0, 1, 4}) {
                for (boolean data : new boolean[]{true, false}) {
                    AnalyseJourney.Next next =
                            AnalyseJourney.nextAfterEvidence(ctx(), q.id, reads, data);
                    assertNotNull(next);
                    assertFalse(next.title.isEmpty());
                    assertFalse(next.actionLabel.isEmpty());
                    assertFalse(next.route.isEmpty());
                }
            }
        }
        assertEquals("guidedmatch",
                AnalyseJourney.nextAfterEvidence(ctx(), "press", 0, true).route);
        assertEquals("analysislearn",
                AnalyseJourney.nextAfterEvidence(ctx(), "press", 2, true).route);
        assertEquals("analysehome",
                AnalyseJourney.nextAfterEvidence(ctx(), null, 0, false).route);
    }

    @Test public void masteryAndRecommendedNextNeverDeadEnd() {
        KeyValueStore kv = store();
        assertEquals(AnalysisLearn.MASTERY_NOT_STARTED, AnalysisLearn.mastery(kv));
        assertEquals(0, AnalysisLearn.recommendedModule(kv));
        assertFalse(AnalysisLearn.recommendedIsRecheck(kv));
        assertEquals("analysislearn", AnalysisLearn.nextActionRoute(kv));

        AnalysisLearn.record(kv, "read-xg", false);
        assertEquals(AnalysisLearn.MASTERY_IN_PROGRESS, AnalysisLearn.mastery(kv));
        assertEquals(1, AnalysisLearn.recommendedModule(kv));

        for (AnalysisLearn.Module m : AnalysisLearn.modules()) {
            AnalysisLearn.record(kv, m.id, true);
        }
        // read-xg first answer was wrong: complete with gaps, re-check it.
        assertEquals(AnalysisLearn.MASTERY_COMPLETE_WITH_GAPS, AnalysisLearn.mastery(kv));
        assertEquals(0, AnalysisLearn.recommendedModule(kv));
        assertTrue(AnalysisLearn.recommendedIsRecheck(kv));
        assertEquals("analysislearn", AnalysisLearn.nextActionRoute(kv));

        AnalysisLearn.clear(kv, "read-xg");
        AnalysisLearn.record(kv, "read-xg", true);
        assertEquals(AnalysisLearn.MASTERY_MASTERED, AnalysisLearn.mastery(kv));
        assertEquals(-1, AnalysisLearn.recommendedModule(kv));
        assertEquals("guidedmatch", AnalysisLearn.nextActionRoute(kv));
    }

    @Test public void everyModuleEndsInAnApplyRoute() {
        for (AnalysisLearn.Module m : AnalysisLearn.modules()) {
            assertNotNull(m.id, m.applyRoute);
            assertFalse(m.id, m.applyRoute.isEmpty());
        }
        assertEquals("trackingclip", AnalysisLearn.module("reading-tracking").applyRoute);
        assertNull(AnalysisLearn.module("nope"));
        assertNull(AnalysisLearn.module(null));
    }

    @Test public void newExplainersAreSixPartBilingualAndRefuseWithCounts() {
        MetricExplainer.Explanation xtRefused = MetricExplainer.xt(
                "France", 0, 0, false, 120, 9, 1, "too few actions",
                "sample", MetricExplainer.DataKind.EVENT);
        assertTrue(xtRefused.refused);
        assertEquals(6, xtRefused.linesEn().length);
        assertEquals(6, xtRefused.linesDe().length);
        assertTrue(xtRefused.meansEn.contains("120 located actions"));
        assertTrue(xtRefused.meansDe.contains("120 verortete Aktionen"));

        MetricExplainer.Explanation xt = MetricExplainer.xt(
                "France", 1.25, 300, true, 20000, 900, 12, "",
                "imported", MetricExplainer.DataKind.EVENT);
        assertFalse(xt.refused);
        assertTrue(xt.meansEn.contains("1.25 xT"));
        assertTrue(xt.doesNotProveEn.contains("off-ball runs"));
        assertTrue(xt.textDe().contains("Beweist nicht:"));

        MetricExplainer.Explanation tilt = MetricExplainer.fieldTilt(
                "France", 68, 32, "imported", MetricExplainer.DataKind.EVENT);
        assertFalse(tilt.refused);
        assertTrue(tilt.meansEn.contains("68 of 100"));
        assertTrue(tilt.meansEn.contains("68%"));
        assertTrue(tilt.provenanceEn.contains("not tracking territory"));
        MetricExplainer.Explanation tiltRefused = MetricExplainer.fieldTilt(
                "France", 0, 0, "sample", MetricExplainer.DataKind.EVENT);
        assertTrue(tiltRefused.refused);
        assertTrue(tiltRefused.sampleEn.contains("refused, not shown as 50%"));

        MetricExplainer.Explanation speed = MetricExplainer.trackingSpeed(
                "Winger", 8.1, 420, 400, 1000, 25, "demo clip",
                MetricExplainer.DataKind.TRACKING);
        assertFalse(speed.refused);
        assertTrue(speed.meansEn.contains("8.1 m/s"));
        assertTrue(speed.sampleEn.contains("coverage 40%"));
        assertTrue(speed.sampleEn.contains("lower bound"));
        assertTrue(speed.doesNotProveDe.contains("Identitätswechsel"));
        MetricExplainer.Explanation speedRefused = MetricExplainer.trackingSpeed(
                "Winger", 0, 0, 0, 1000, 25, "demo clip",
                MetricExplainer.DataKind.TRACKING);
        assertTrue(speedRefused.refused);
        assertTrue(speedRefused.meansEn.contains("0 of 1000 frames"));
        assertTrue(speedRefused.doesNotProveEn.contains("absence of data"));

        MetricExplainer.Explanation vaepRefused = MetricExplainer.vaep(
                null, "sample", MetricExplainer.DataKind.EVENT);
        assertTrue(vaepRefused.refused);
        assertEquals(6, vaepRefused.linesDe().length);
        // Phase 4 honesty fix: shipped VAEP is FITTED on WC 2018, and
        // 6 pooled matches is a fitting minimum, not validation.
        assertTrue(vaepRefused.provenanceEn.contains("FITTED (StatsBomb open data, 422 matches"));
        assertTrue(vaepRefused.provenanceEn.contains("fitting minimum, not validation"));
    }

    @Test public void metricIdsCoverEveryCardSurface() {
        assertEquals(Arrays.asList("xg", "xa", "ppda", "progression", "benchmark",
                "xt", "vaep", "field-tilt", "tracking-speed",
                "counts", "network", "sequences", "xpass",
                "win-probability", "per-90", "set-piece-value",
                "load-ratio"),
                MetricExplainer.metricIds());
    }
}
