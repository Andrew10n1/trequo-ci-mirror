package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Engine calibration machinery (Lane G1, 12 Dec 2026). Synthetic histories
 * with known ground truth prove: convergence toward the true parameter as n
 * grows, shrinkage toward the prior at small n, hard bounds and exact-prior
 * fallback with no data, predicted-vs-actual aggregation, and the outcome
 * log round-trip (including corrupt-blob refusal).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EngineCalibrationTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static EngineCalibration.Outcome outcome(String kind, String context,
                                                     int confidence, int difficulty,
                                                     double predicted, boolean success,
                                                     double score) {
        EngineCalibration.Outcome o = new EngineCalibration.Outcome();
        o.kind = kind;
        o.context = context;
        o.confidence = confidence;
        o.difficulty = difficulty;
        o.predicted = predicted;
        o.success = success;
        o.score = score;
        o.at = 1_700_000_000_000L;
        return o;
    }

    /** Due reviews predicted at 0.90 recall, actually scoring {@code actual}. */
    private static List<EngineCalibration.Outcome> reviews(int n, double actual) {
        List<EngineCalibration.Outcome> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(outcome(EngineCalibration.KIND_REVIEW, "due", 0, 0, 0.90,
                    actual >= 0.6, actual));
        }
        return out;
    }

    /** Decisions: {@code right} of {@code n} correct, all tapped certain. */
    private static List<EngineCalibration.Outcome> certainDecisions(int n, int right) {
        List<EngineCalibration.Outcome> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean ok = i < right;
            out.add(outcome(EngineCalibration.KIND_DECISION, "", 3, 2, 0.85, ok, ok ? 1 : 0));
        }
        return out;
    }

    @Test
    public void noDataIsExactlyThePriors() {
        EngineCalibration.Params p = EngineCalibration.fitted(new ArrayList<>());
        assertEquals(1.0, p.intervalMultiplier, 0.0);
        assertEquals(3, p.promoteStreak);
        assertEquals(2, p.demoteStreak);
        assertEquals(2.0, p.confidenceWeight, 0.0);
        assertEquals(1.0, p.plannerDue, 0.0);
        assertEquals(1.0, p.plannerRetrieval, 0.0);
        assertEquals(1.0, p.plannerDecision, 0.0);
        assertEquals(1.0, p.plannerLesson, 0.0);
        assertEquals("prior only — no outcomes logged yet", p.label(0, EngineCalibration.K_INTERVAL));
    }

    @Test
    public void intervalMultiplierConvergesToKnownTruth() {
        // Truth: recall is 0.63 where 0.90 was predicted -> true multiplier 0.70.
        double small = EngineCalibration.fitted(reviews(10, 0.63)).intervalMultiplier;
        double medium = EngineCalibration.fitted(reviews(100, 0.63)).intervalMultiplier;
        double large = EngineCalibration.fitted(reviews(2000, 0.63)).intervalMultiplier;
        assertTrue("small n stays near prior: " + small, small > 0.85 && small < 1.0);
        assertTrue("medium n moves toward truth: " + medium, medium < small && medium > 0.70);
        assertEquals("large n converges on 0.70", 0.70, large, 0.02);
    }

    @Test
    public void intervalMultiplierShrinksAndIsBounded() {
        // Two total failures must not slash intervals: shrinkage holds it near 1.
        double thin = EngineCalibration.fitted(reviews(2, 0.0)).intervalMultiplier;
        assertTrue("n=2 failures shrink: " + thin, thin > 0.88);
        // Even an extreme history cannot leave the bounds.
        assertEquals(EngineCalibration.MIN_INTERVAL_MULTIPLIER,
                EngineCalibration.fitted(reviews(10000, 0.0)).intervalMultiplier, 0.0);
        // Perfect recall against a 0.90 prediction lengthens by at most the
        // 1.0/0.90 ratio; the 1.5 bound bites when predictions were low.
        assertEquals(1.0 / 0.90,
                EngineCalibration.fitted(reviews(10000, 1.0)).intervalMultiplier, 0.01);
        List<EngineCalibration.Outcome> lowPredicted = new ArrayList<>();
        for (int i = 0; i < 10000; i++) {
            lowPredicted.add(outcome(EngineCalibration.KIND_REVIEW, "due", 0, 0, 0.5, true, 1.0));
        }
        assertEquals(EngineCalibration.MAX_INTERVAL_MULTIPLIER,
                EngineCalibration.fitted(lowPredicted).intervalMultiplier, 0.0);
        // Recalling exactly as predicted keeps 1.0 at any n.
        assertEquals(1.0, EngineCalibration.fitted(reviews(500, 0.90)).intervalMultiplier, 0.001);
    }

    @Test
    public void confidenceWeightFitsCertainReliability() {
        // Certain always right -> weight falls toward 1 as n grows.
        double reliable = EngineCalibration.fitted(certainDecisions(200, 200)).confidenceWeight;
        assertTrue("reliable certainty: " + reliable, reliable < 1.2);
        // Certain always wrong -> weight rises toward 3.
        double unreliable = EngineCalibration.fitted(certainDecisions(200, 0)).confidenceWeight;
        assertTrue("unreliable certainty: " + unreliable, unreliable > 2.8);
        // Thin data shrinks to the prior.
        double thin = EngineCalibration.fitted(certainDecisions(2, 0)).confidenceWeight;
        assertTrue("n=2 shrinks: " + thin, thin > 2.0 && thin < 2.2);
        // Bounded under extremes.
        assertTrue(EngineCalibration.fitted(certainDecisions(10000, 0)).confidenceWeight <= 3.0);
        assertTrue(EngineCalibration.fitted(certainDecisions(10000, 10000)).confidenceWeight >= 1.0);
    }

    @Test
    public void ladderStreaksNeedEvidenceAndStayBounded() {
        // Below the minimum n the priors stand, however extreme the record.
        EngineCalibration.Params thin = EngineCalibration.fitted(certainDecisions(9, 9));
        assertEquals(3, thin.promoteStreak);
        assertEquals(2, thin.demoteStreak);
        // Thriving: promote faster, demote slower.
        EngineCalibration.Params thriving = EngineCalibration.fitted(certainDecisions(100, 95));
        assertEquals(2, thriving.promoteStreak);
        assertEquals(3, thriving.demoteStreak);
        // Struggling: promote slower, demote faster.
        EngineCalibration.Params struggling = EngineCalibration.fitted(certainDecisions(100, 20));
        assertEquals(4, struggling.promoteStreak);
        assertEquals(1, struggling.demoteStreak);
        // Middling record keeps the priors.
        EngineCalibration.Params middling = EngineCalibration.fitted(certainDecisions(100, 65));
        assertEquals(3, middling.promoteStreak);
        assertEquals(2, middling.demoteStreak);
    }

    @Test
    public void plannerMultipliersBoostFailingKindsWithinBounds() {
        List<EngineCalibration.Outcome> out = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            out.add(outcome(EngineCalibration.KIND_RETRIEVAL, "", 0, 0, -1, false, 0));
            out.add(outcome(EngineCalibration.KIND_DECISION, "", 0, 2, -1, true, 1));
        }
        EngineCalibration.Params p = EngineCalibration.fitted(out);
        assertTrue("failing retrieval earns session value: " + p.plannerRetrieval,
                p.plannerRetrieval > 1.3 && p.plannerRetrieval <= EngineCalibration.MAX_PLANNER_MULTIPLIER);
        assertTrue("mastered decisions yield value: " + p.plannerDecision,
                p.plannerDecision < 0.75 && p.plannerDecision >= EngineCalibration.MIN_PLANNER_MULTIPLIER);
        // Untouched kinds stay at the prior; unknown kinds too.
        assertEquals(1.0, p.plannerDue, 0.0);
        assertEquals(1.0, p.plannerMultiplier("nonsense"), 0.0);
        assertEquals(p.plannerRetrieval, p.plannerMultiplier("retrieval"), 0.0);
        // Thin data shrinks.
        List<EngineCalibration.Outcome> thin = new ArrayList<>();
        thin.add(outcome(EngineCalibration.KIND_RETRIEVAL, "", 0, 0, -1, false, 0));
        double thinFit = EngineCalibration.fitted(thin).plannerRetrieval;
        assertTrue("one failure barely moves the planner: " + thinFit,
                thinFit > 1.0 && thinFit < 1.05);
    }

    @Test
    public void labelsStateSampleSizeAndShrinkage() {
        EngineCalibration.Params p = EngineCalibration.fitted(reviews(12, 0.5));
        String label = p.label(p.intervalN, EngineCalibration.K_INTERVAL);
        assertTrue(label, label.contains("n=12") && label.contains("mostly prior"));
        String strong = p.label(400, EngineCalibration.K_INTERVAL);
        assertTrue(strong, strong.contains("n=400") && strong.contains("mostly your data"));
    }

    @Test
    public void aggregationBandsAndBrier() {
        List<EngineCalibration.Outcome> out = new ArrayList<>();
        out.addAll(certainDecisions(10, 5)); // certain: predicted 85%, actual 50%
        for (int i = 0; i < 4; i++) {
            out.add(outcome(EngineCalibration.KIND_DECISION, "", 1, 4, 0.40, true, 1));
        }
        out.addAll(reviews(5, 0.8)); // predicted 0.90, actual 0.80

        List<EngineCalibration.Band> confidence = EngineCalibration.confidenceBands(out);
        assertEquals(3, confidence.size());
        assertEquals(10, confidence.get(2).n);
        assertEquals(0.85, confidence.get(2).predicted, 0.0);
        assertEquals(0.5, confidence.get(2).actual, 0.0);
        assertEquals(4, confidence.get(0).n);
        assertEquals(1.0, confidence.get(0).actual, 0.0);
        assertEquals(0, confidence.get(1).n);
        assertTrue(confidence.get(1).line().contains("no outcomes yet"));

        List<EngineCalibration.Band> difficulty = EngineCalibration.difficultyBands(out);
        assertEquals(10, difficulty.get(0).n); // level 2
        assertEquals(4, difficulty.get(2).n);  // level 4
        assertEquals(1.0, difficulty.get(2).actual, 0.0);

        List<EngineCalibration.Band> recall = EngineCalibration.retrievabilityBands(out);
        assertEquals(5, recall.get(2).n); // 85-95% bin
        assertEquals(0.90, recall.get(2).predicted, 0.001);
        assertEquals(0.80, recall.get(2).actual, 0.001);

        // Brier: 10 certain (5 right: (0.85-1)^2, 5 wrong: 0.85^2),
        // 4 guessing right ((0.4-1)^2), 5 reviews ((0.9-0.8)^2).
        double expected = (5 * 0.0225 + 5 * 0.7225 + 4 * 0.36 + 5 * 0.01) / 19.0;
        assertEquals(expected, EngineCalibration.brier(out), 0.0001);
        assertEquals(19, EngineCalibration.brierN(out));
        assertEquals(-1.0, EngineCalibration.brier(new ArrayList<>()), 0.0);
    }

    @Test
    public void loggingRoundTripAndCorruptRefusal() {
        MapStore store = new MapStore();
        assertTrue(EngineCalibration.recordDecision(store, "sc-1", "pressing", 3, 2, false, 1000L));
        assertTrue(EngineCalibration.recordPrediction(store, "NEXT_EVENT", true, 2000L));
        assertTrue(EngineCalibration.recordReview(store, "a-01", true, 0.9, 0.5, 3000L));
        assertTrue(EngineCalibration.recordRetrieval(store, "a-01", true, 4000L));

        List<EngineCalibration.Outcome> logged = EngineCalibration.outcomes(store);
        assertEquals(4, logged.size());
        assertEquals(EngineCalibration.KIND_DECISION, logged.get(0).kind);
        assertEquals("sc-1", logged.get(0).id);
        assertEquals(3, logged.get(0).confidence);
        assertEquals(2, logged.get(0).difficulty);
        assertEquals(0.85, logged.get(0).predicted, 0.0);
        assertFalse(logged.get(0).success);
        assertEquals(0.5, logged.get(2).score, 0.0);
        assertEquals("due", logged.get(2).context);
        assertEquals(4000L, logged.get(3).at);

        // Corrupt blob: record refuses, blob untouched, reads as empty.
        MapStore corrupt = new MapStore();
        corrupt.put(EngineCalibration.KEY, "{not json");
        assertFalse(EngineCalibration.recordDecision(corrupt, "sc-2", "", 3, 2, true, 5000L));
        assertEquals("{not json", corrupt.get(EngineCalibration.KEY, ""));
        assertEquals(0, EngineCalibration.outcomes(corrupt).size());
        assertEquals(1.0, EngineCalibration.fitted(corrupt).intervalMultiplier, 0.0);

        // Blank kind / no store never throw, never write.
        assertFalse(EngineCalibration.record(store, " ", "x", "", 0, 0, -1, true, 1, 0L));
        assertFalse(EngineCalibration.recordDecision(null, "x", "", 3, 2, true, 0L));
    }

    @Test
    public void verdictNeedsEvidenceAndReadingFadesScaffolding() {
        MapStore store = new MapStore();
        assertEquals(EngineCalibration.VERDICT_NOT_ENOUGH,
                EngineCalibration.verdict(EngineCalibration.outcomes(store)));
        assertTrue(EngineCalibration.guidedStage(store));

        // The honest reading on thin data is "not enough data".
        EngineCalibration.Reading first = EngineCalibration.recordReading(
                store, EngineCalibration.VERDICT_NOT_ENOUGH, 1000L);
        assertTrue(first.correct);
        assertTrue(first.feedback.contains("Not enough data"));
        assertTrue(EngineCalibration.guidedStage(store)); // one pass is not solo yet

        EngineCalibration.Reading second = EngineCalibration.recordReading(
                store, EngineCalibration.VERDICT_NOT_ENOUGH, 2000L);
        assertTrue(second.correct);
        assertFalse("scaffolding fades after two correct readings",
                EngineCalibration.guidedStage(store));
        int[] counts = EngineCalibration.lessonCounts(store);
        assertEquals(2, counts[0]);
        assertEquals(2, counts[1]);

        // Overconfidence verdict once certain taps are plentiful and wrong.
        List<EngineCalibration.Outcome> over = certainDecisions(20, 8);
        assertEquals(EngineCalibration.VERDICT_OVERCONFIDENT, EngineCalibration.verdict(over));
        assertTrue(EngineCalibration.verdictLine(
                EngineCalibration.VERDICT_OVERCONFIDENT, over).contains("40%"));
        assertEquals(EngineCalibration.VERDICT_WELL_CALIBRATED,
                EngineCalibration.verdict(certainDecisions(20, 17)));
        assertEquals(EngineCalibration.VERDICT_UNDERCONFIDENT,
                EngineCalibration.verdict(certainDecisions(20, 20)));
    }

    @Test
    public void fittedMultiplierScalesReviewInterval() {
        int prior = AdaptiveReview.intervalDays(10.0, -1);
        int shortened = AdaptiveReview.intervalDays(10.0, -1, 0.6);
        int lengthened = AdaptiveReview.intervalDays(10.0, -1, 1.5);
        assertEquals(10, prior);
        assertEquals(6, shortened);
        assertEquals(15, lengthened);
        // Out-of-bound multipliers are clamped, never trusted.
        assertEquals(15, AdaptiveReview.intervalDays(10.0, -1, 99.0));
        assertEquals(6, AdaptiveReview.intervalDays(10.0, -1, 0.01));
        // Predicted retrievability decays from the state.
        AdaptiveReview.State state = new AdaptiveReview.State(10.0, 5.0, 3, 0, 0L);
        assertEquals(-1.0, AdaptiveReview.predictedRetrievability(state, 0L), 0.0);
        state.lastReviewedAt = 1_000_000L;
        double atStability = AdaptiveReview.predictedRetrievability(
                state, 1_000_000L + 10 * AdaptiveReview.DAY_MS);
        assertEquals(0.90, atStability, 0.001);
    }
}
