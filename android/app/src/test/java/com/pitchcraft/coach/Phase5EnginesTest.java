package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Phase 5 engines/VAEP (23 Dec 2026, Batch 5): grouped VAEP transfer
 * validation harness and the five-engine insight envelope. Restored
 * verbatim from the lane-G Phase45EliteTest tests split out of Batch 4
 * (vaepValidationRefusesThinAndReadsGrouped,
 * engineInsightRefusesIncompleteAndAuditsClean, plus their synthetic
 * helper); assertions not weakened. Synthetic fixtures are labelled
 * synthetic; no real-match or transfer claim rests on them — broader
 * than WC 2018 validation is blocked on a non-WC-2018 corpus.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Phase5EnginesTest {

    private static List<VaepModel.Action> syntheticMatch(int goalsEvery) {
        List<VaepModel.Action> out = new ArrayList<>();
        for (int i = 0; i < 1200; i++) {
            boolean goal = goalsEvery > 0 && i % goalsEvery == goalsEvery - 1;
            out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0,
                    i % 2 == 0 ? "A" : "B", "P", "Pass",
                    goal ? VaepModel.Type.SHOT : VaepModel.Type.PASS,
                    goal ? VaepModel.Result.GOAL : VaepModel.Result.SUCCESS,
                    60, 40, goal ? 115 : 70, 40, false, false));
        }
        return out;
    }

    @Test
    public void vaepValidationRefusesThinAndReadsGrouped() {
        VaepValidation.Report empty = VaepValidation.evaluate(
                new ArrayList<>(), "StatsBomb WC 2018");
        assertFalse(empty.transferReadable);
        assertTrue(empty.reading(false).contains("no transfer claim"));

        List<VaepValidation.Group> groups = Arrays.asList(
                // Thin match is distinct evidence (190): a copy of
                // group A's first match is duplicate evidence and
                // is dropped by the honesty guard, by design.
                new VaepValidation.Group("synthetic-thin",
                        Arrays.asList(syntheticMatch(190))),
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(syntheticMatch(200), syntheticMatch(240))),
                new VaepValidation.Group("synthetic-b",
                        Arrays.asList(syntheticMatch(180), syntheticMatch(220))));
        VaepValidation.Report r = VaepValidation.evaluate(groups,
                "StatsBomb WC 2018");
        assertEquals(2, r.readableGroups);
        assertTrue(r.transferReadable);
        assertFalse(r.groups.get(0).readable);
        assertTrue(r.groups.get(1).score.logLoss > 0);
        assertTrue(r.groups.get(1).score.auc >= 0
                && r.groups.get(1).score.auc <= 1);
        assertTrue(r.reading(false).contains("fitting minimum, not validation"));
        // AUC known answer: perfect separation = 1, reversed = 0.
        assertEquals(1.0, VaepValidation.auc(
                Arrays.asList(0.1, 0.9), Arrays.asList(0, 1)), 1e-9);
        assertEquals(0.0, VaepValidation.auc(
                Arrays.asList(0.9, 0.1), Arrays.asList(0, 1)), 1e-9);
    }

    @Test
    public void engineInsightRefusesIncompleteAndAuditsClean() {
        EngineInsight bad = EngineInsight.of(EngineInsight.Engine.MATCH,
                "x", "Headline", "Schlagzeile", "", "", "src", "Quelle",
                "check", "prüfen");
        assertTrue(bad.refused);
        assertTrue(bad.headlineEn.contains("uncertainty"));
        EngineInsight good = EngineInsight.of(EngineInsight.Engine.PLAYER,
                "y", "Headline", "Schlagzeile", "n=10, thin", "n=10, dünn",
                "event data", "Ereignisdaten", "watch video", "Video ansehen");
        assertFalse(good.refused);
        assertEquals(4, good.lines(false).length);
        assertTrue(EngineInsight.audit(Arrays.asList(bad, good)).isEmpty());
        CoachingEngine.Recommendation rec =
                CoachingEngine.nextSteps(new CoachingEngine.Signal()).get(0);
        EngineInsight fromRec = EngineInsight.fromRecommendation(rec);
        assertFalse(fromRec.refused);
        assertTrue(fromRec.uncertaintyEn.contains("ASSUMED"));
        PredictiveEngine.LoadRead load = new PredictiveEngine.LoadRead();
        assertTrue(EngineInsight.fromLoadRead(load).refused);
    }
}
