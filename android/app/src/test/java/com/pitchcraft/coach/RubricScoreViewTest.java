package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/**
 * Lane E (3 Dec 2026). Plain JVM: RubricScoreView.average/summaryLine are pure logic and never
 * touch a View. Written, not run (no toolchain here).
 */
public class RubricScoreViewTest {
    private static AssessmentHistory.Entry scored(double application, double specificity,
                                                  double evidence, double reflection) {
        AssessmentHistory.Entry e = new AssessmentHistory.Entry();
        e.hasScores = true;
        e.application = application;
        e.specificity = specificity;
        e.evidence = evidence;
        e.reflection = reflection;
        return e;
    }

    @Test
    public void averageSkipsUnscoredEntriesInsteadOfZeroingThem() {
        AssessmentHistory.Entry unscored = new AssessmentHistory.Entry();
        unscored.hasScores = false;
        RubricScoreView.Averages avg = RubricScoreView.average(
                Arrays.asList(scored(8, 6, 7, 9), unscored, scored(6, 6, 5, 7)));
        assertTrue(avg.hasScores);
        assertEquals(2, avg.attempts);
        assertEquals(7.0, avg.mean[0], 0.001);
        assertEquals(6.0, avg.mean[1], 0.001);
        assertEquals(6.0, avg.mean[2], 0.001);
        assertEquals(8.0, avg.mean[3], 0.001);
    }

    @Test
    public void emptyHistoryHasNoScoresAndSaysSo() {
        RubricScoreView.Averages avg = RubricScoreView.average(Collections.emptyList());
        assertFalse(avg.hasScores);
        assertEquals(0, avg.attempts);
        assertTrue(RubricScoreView.summaryLine(avg).contains("No assessed practice scored yet"));
    }

    @Test
    public void summaryLineNamesTheWeakestAxis() {
        RubricScoreView.Averages avg = RubricScoreView.average(
                Arrays.asList(scored(8, 4, 7, 9), scored(8, 5, 7, 9)));
        String line = RubricScoreView.summaryLine(avg);
        assertTrue(line.contains("Specificity"));
        assertTrue(line.contains("4.5"));
        assertTrue(line.contains("AI estimate"));
    }

    @Test
    public void scoresAreClampedToTheTenScale() {
        RubricScoreView.Averages avg = RubricScoreView.average(
                Collections.singletonList(scored(99, -3, 7, 9)));
        assertEquals(10.0, avg.mean[0], 0.001);
        assertEquals(0.0, avg.mean[1], 0.001);
    }
}
