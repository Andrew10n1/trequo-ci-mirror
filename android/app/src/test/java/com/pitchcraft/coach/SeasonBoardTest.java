package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Lane S5: board reviews judge process and results separately. */
public class SeasonBoardTest {

    private SeasonBoard.Indicators indicators(int position, double xgFor, double xgAgainst) {
        SeasonBoard.Indicators in = new SeasonBoard.Indicators();
        in.position = position;
        in.clubsInLeague = 12;
        in.matchweek = 12;
        in.matchweeksTotal = 22;
        in.xgForPerMatch = xgFor;
        in.xgAgainstPerMatch = xgAgainst;
        in.youthMinutesShare = 0.22;
        in.budgetHealth = 62;
        in.points = 18;
        in.pointsPerMatch = 1.5;
        return in;
    }

    @Test public void goodProcessProtectsAgainstBadTable() {
        SeasonBoard.Objectives obj = new SeasonBoard.Objectives(5, "Cup QF", 0.18, 45);
        // 9th in the table but out-creating everyone: no ultimatum, board says so.
        SeasonBoard.Review r = SeasonBoard.review(obj, indicators(9, 1.9, 0.9), 0);
        assertTrue(r.processScore > r.resultsScore);
        assertFalse(r.verdict == SeasonBoard.Verdict.ULTIMATUM);
        boolean noted = false;
        for (String line : r.lines) if (line.contains("process is ahead")) noted = true;
        assertTrue(noted);
    }

    @Test public void winningWhileOutCreatedIsWarnedNotFlattered() {
        SeasonBoard.Objectives obj = new SeasonBoard.Objectives(5, "Cup QF", 0.18, 45);
        SeasonBoard.Review r = SeasonBoard.review(obj, indicators(3, 0.8, 1.8), 0);
        boolean warned = false;
        for (String line : r.lines) if (line.contains("fragile")) warned = true;
        assertTrue(warned);
        assertTrue(r.processScore < 5.0);
    }

    @Test public void ultimatumNeedsBothScoresPoorAndFlagsNewTypeOnce() {
        SeasonBoard.Objectives obj = new SeasonBoard.Objectives(5, "Cup QF", 0.18, 45);
        SeasonBoard.Indicators bad = indicators(12, 0.6, 2.1);
        bad.pointsPerMatch = 0.5;
        bad.youthMinutesShare = 0.02;
        bad.budgetHealth = 20;
        SeasonBoard.Review first = SeasonBoard.review(obj, bad, 0);
        assertEquals(SeasonBoard.Verdict.ULTIMATUM, first.verdict);
        assertTrue(first.newDecisionType);
        SeasonBoard.Review second = SeasonBoard.review(obj, bad, 1);
        assertEquals(SeasonBoard.Verdict.ULTIMATUM, second.verdict);
        assertFalse(second.newDecisionType);
        // No guilt mechanics in the consequence copy.
        for (String c : first.consequences) {
            assertFalse(c.toLowerCase().contains("shame"));
            assertFalse(c.toLowerCase().contains("streak"));
        }
    }

    @Test public void earlySeasonNoiseCannotTriggerUltimatum() {
        SeasonBoard.Objectives obj = new SeasonBoard.Objectives(5, "Cup QF", 0.18, 45);
        SeasonBoard.Indicators bad = indicators(12, 0.6, 2.1);
        bad.matchweek = 4;
        bad.pointsPerMatch = 0.25;
        SeasonBoard.Review r = SeasonBoard.review(obj, bad, 0);
        assertFalse(r.verdict == SeasonBoard.Verdict.ULTIMATUM);
    }

    @Test public void reviewCadence() {
        assertFalse(SeasonBoard.reviewDue(5, 22, 0));
        assertTrue(SeasonBoard.reviewDue(6, 22, 0));
        assertFalse(SeasonBoard.reviewDue(8, 22, 6));
        assertTrue(SeasonBoard.reviewDue(12, 22, 6));
        assertTrue(SeasonBoard.reviewDue(22, 22, 18));
        assertFalse(SeasonBoard.reviewDue(22, 22, 22));
    }

    @Test public void objectivesScaleToStrengthRank() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        SeasonBoard.Objectives obj = SeasonBoard.objectivesFor(s);
        // Learner strength 71: five clubs stronger -> expected 6th, target 5th.
        assertEquals(5, obj.targetPosition);
        assertTrue(obj.youthMinutesShareTarget > 0);
    }
}
