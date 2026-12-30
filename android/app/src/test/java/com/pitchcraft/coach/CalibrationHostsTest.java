package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/** A2 end-to-end: every host flow commit → settle → feedback → G1 mirror,
 * plus the no-double-counting guards. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CalibrationHostsTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static int assessmentRows(KeyValueStore kv) {
        return CalibrationHosts.settledCount(kv, null);
    }

    @Test
    public void analysisCommitSettleMirrorOnceWithHonesty() {
        MapStore kv = new MapStore();
        String id = CalibrationHosts.analysisId("s1");
        assertNull("post-hoc settle refused",
                CalibrationHosts.settleRubric10(kv, id, 7.0, 1000));
        assertTrue(AssessmentCalibration.commit(kv, AssessmentCalibration.TASK_ANALYSIS,
                id, "Pressing", 80, 3, 1000));
        assertFalse("locked: no re-commit", AssessmentCalibration.commit(kv,
                AssessmentCalibration.TASK_ANALYSIS, id, "Pressing", 50, 0, 1001));
        AssessmentCalibration.Entry e = CalibrationHosts.settleRubric10(kv, id, 5.4, 2000);
        assertNotNull(e);
        assertEquals(54, e.measured);
        assertNull("settle once", CalibrationHosts.settleRubric10(kv, id, 9.0, 3000));
        assertEquals("G1 mirror exactly once", 1, assessmentRows(kv));
        // Replay of the settle (reinstall/re-settle) dedupes by task id: the
        // shipped store keeps exactly one assessment row for it.
        assertNull("replay settle refused", CalibrationHosts.settleRubric10(kv, id, 54.0, 4000));
        assertEquals(1, assessmentRows(kv));
        String fb = CalibrationHosts.feedbackLine(kv, id);
        assertTrue(fb.contains("predicted 80%"));
        assertTrue(fb.contains("uncalibrated"));
        assertTrue(fb.contains("n=1"));
        // Mirror never moves G1 fits or its Brier: claim owned once.
        EngineCalibration.Params p = EngineCalibration.fitted(kv);
        assertEquals(EngineCalibration.PRIOR_INTERVAL_MULTIPLIER, p.intervalMultiplier, 0.0);
        assertEquals(-1.0, EngineCalibration.brier(EngineCalibration.outcomes(kv)), 0.0);
        assertEquals(0, EngineCalibration.brierN(EngineCalibration.outcomes(kv)));
    }

    @Test
    public void teachBackUnmeasurableDiscardsThenCoverageSettles() {
        MapStore kv = new MapStore();
        String id = CalibrationHosts.teachBackId("l1", 0);
        assertTrue(AssessmentCalibration.commit(kv, AssessmentCalibration.TASK_TEACH_BACK,
                id, "", 70, 0, 1000));
        assertNull(CalibrationHosts.settleCoverage(kv, id, 0, 0, 2000));
        assertNull("pending discarded, not settled as 0",
                AssessmentCalibration.pending(kv, id));
        assertEquals(0, CalibrationHosts.settledCount(kv, AssessmentCalibration.TASK_TEACH_BACK));
        String id2 = CalibrationHosts.teachBackId("l1", 1);
        assertTrue(AssessmentCalibration.commit(kv, AssessmentCalibration.TASK_TEACH_BACK,
                id2, "", 70, 0, 3000));
        AssessmentCalibration.Entry e = CalibrationHosts.settleCoverage(kv, id2, 3, 4, 4000);
        assertNotNull(e);
        assertEquals(75, e.measured);
        assertFalse("settled evidence cannot be discarded",
                CalibrationHosts.discard(kv, id2));
    }

    @Test
    public void simulatorSupersedesLegacyAndOvershootStreak() {
        MapStore kv = new MapStore();
        Calibration.Store legacy = new Calibration.Store(kv);
        legacy.predict(Calibration.KIND_MATCH, "", 75, "2026-12-12");
        legacy.discardPending(Calibration.KIND_MATCH);
        assertNull(legacy.pending(Calibration.KIND_MATCH));
        for (int i = 0; i < 2; i++) {
            String id = CalibrationHosts.simulatorId("opp-" + i);
            assertTrue(AssessmentCalibration.commit(kv,
                    AssessmentCalibration.TASK_SIMULATOR, id, "", 90, 0, 1000 + i));
            assertNotNull(CalibrationHosts.settlePercent(kv, id, 50, 2000 + i));
        }
        assertTrue(CalibrationHosts.simulatorOvershootStreak(kv));
        assertEquals("legacy history not double-counted", 2,
                CalibrationHosts.settledCount(kv, AssessmentCalibration.TASK_SIMULATOR));
        assertEquals(2, assessmentRows(kv));
    }

    @Test
    public void lessonQuizRevealCountsPredictionOnce() {
        MapStore kv = new MapStore();
        String id = CalibrationHosts.lessonQuizId("l9", "2026-12-12");
        assertTrue(AssessmentCalibration.commit(kv,
                AssessmentCalibration.TASK_LESSON_QUIZ, id, "", 80, 0, 1000));
        String reveal = CalibrationHosts.lessonQuizReveal(kv, "l9", "2026-12-12", 0.5, 2000);
        assertTrue(reveal.contains("predicted 80%"));
        assertTrue(reveal.contains("uncalibrated"));
        // Same-day retake: no re-settle, no second mirror row, and the
        // ReviewLog learner-prediction store was never written.
        CalibrationHosts.lessonQuizReveal(kv, "l9", "2026-12-12", 1.0, 3000);
        assertEquals(1, CalibrationHosts.settledCount(kv,
                AssessmentCalibration.TASK_LESSON_QUIZ));
        assertEquals(1, assessmentRows(kv));
        assertEquals(-1, ReviewLog.recordedPrediction(kv, "l9"));
    }

    @Test
    public void bonusCapScaffoldAndCorruptFollowUp() {
        assertEquals(AssessmentCalibration.BONUS_COMBINED_CAP,
                CalibrationHosts.combinedBonus(0.003, 0.002, 0.002), 1e-9);
        assertEquals(0.002, CalibrationHosts.combinedBonus(0, 0,
                CalibrationHosts.VIVA_FOLLOWUP_BONUS), 1e-9);
        MapStore kv = new MapStore();
        assertTrue(CalibrationHosts.scaffoldLine(kv, "viva").startsWith("Guided"));
        assertTrue(CalibrationHosts.honestyLine(kv).contains("n=0"));
    }
}
