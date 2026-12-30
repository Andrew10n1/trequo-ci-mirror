package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** Lane S5: portfolio, calibration, dossier, and the shared fade rule. */
public class SeasonPortfolioScaffoldingTest {

    private SeasonPortfolio.Portfolio portfolioWith(
            SeasonPortfolio.DecisionType type, int scored, double rubric) {
        SeasonPortfolio.Portfolio p = new SeasonPortfolio.Portfolio();
        for (int i = 0; i < scored; i++) {
            SeasonPortfolio.Entry e = p.log(type, i + 1, "ctx", "call " + i, "pred", 0.7);
            e.rubricScore = rubric;
        }
        return p;
    }

    @Test public void fadeRuleMatchesSharedSpec() {
        SeasonPortfolio.DecisionType t = SeasonPortfolio.DecisionType.SELECTION;
        assertEquals(SeasonScaffolding.Stage.GUIDED,
                SeasonScaffolding.stageFor(portfolioWith(t, 2, 9), t));
        assertEquals(SeasonScaffolding.Stage.FADING,
                SeasonScaffolding.stageFor(portfolioWith(t, 3, 9), t));
        assertEquals(SeasonScaffolding.Stage.FADING,
                SeasonScaffolding.stageFor(portfolioWith(t, 9, 9), t));
        assertEquals(SeasonScaffolding.Stage.OWN,
                SeasonScaffolding.stageFor(portfolioWith(t, 10, 6.0), t));
        // 10 scored but below the stated rubric threshold: still fading.
        assertEquals(SeasonScaffolding.Stage.FADING,
                SeasonScaffolding.stageFor(portfolioWith(t, 10, 5.9), t));
    }

    @Test public void newDecisionTypeReturnsToGuidedForFirstTwo() {
        SeasonPortfolio.Portfolio p = portfolioWith(
                SeasonPortfolio.DecisionType.SELECTION, 20, 9);
        SeasonPortfolio.DecisionType cupFinal = SeasonPortfolio.DecisionType.CUP_FINAL;
        assertEquals(SeasonScaffolding.Stage.GUIDED, SeasonScaffolding.stageFor(p, cupFinal));
        SeasonPortfolio.Entry e = p.log(cupFinal, 30, "final", "strongest XI", "win", 0.6);
        e.rubricScore = 8;
        assertEquals(SeasonScaffolding.Stage.GUIDED, SeasonScaffolding.stageFor(p, cupFinal));
        SeasonPortfolio.Entry e2 = p.log(cupFinal, 31, "final", "rotate", "win", 0.6);
        e2.rubricScore = 8;
        // Two seen; scored count still <3 so guided by the base rule too.
        assertEquals(SeasonScaffolding.Stage.GUIDED, SeasonScaffolding.stageFor(p, cupFinal));
        SeasonPortfolio.Entry e3 = p.log(cupFinal, 32, "final", "press", "win", 0.6);
        e3.rubricScore = 8;
        assertEquals(SeasonScaffolding.Stage.FADING, SeasonScaffolding.stageFor(p, cupFinal));
        assertFalse(SeasonScaffolding.newTypeWalkthrough(cupFinal).isEmpty());
    }

    @Test public void calibrationIsHonestAboutOverconfidence() {
        SeasonPortfolio.Portfolio p = new SeasonPortfolio.Portfolio();
        for (int i = 0; i < 10; i++) {
            SeasonPortfolio.Entry e = p.log(SeasonPortfolio.DecisionType.IN_MATCH,
                    i + 1, "ctx", "call", "we score next", 0.9);
            e.predictionHeld = i < 5;
        }
        SeasonPortfolio.Calibration c = SeasonPortfolio.calibration(p);
        assertEquals(10, c.judged);
        assertEquals(0.9, c.meanPredicted, 0.001);
        assertEquals(0.5, c.heldRate, 0.001);
        assertTrue(c.line.contains("Overconfident"));
    }

    @Test public void seasonReviewReadsLikeADossier() {
        SeasonCodec.State st = SeasonCodec.newSeason("s1", "Test FC");
        SeasonPortfolio.Entry best = st.portfolio.log(
                SeasonPortfolio.DecisionType.SELECTION, 4,
                "cup week, two U21s ready", "Rotated: both U21s start",
                "We still create more", 0.65);
        best.outcome = "Won 2-0, xG 1.8-0.6";
        best.rubricScore = 8.5;
        best.predictionHeld = true;
        SeasonPortfolio.Entry hard = st.portfolio.log(
                SeasonPortfolio.DecisionType.IN_MATCH, 9,
                "1-1, title rival", "Three forwards on",
                "We find a winner", 0.55);
        hard.outcome = "Lost 1-3 on transitions";
        hard.rubricScore = 4.0;
        hard.predictionHeld = false;
        hard.coachKChallenge = "What was your rest-defence?";
        List<String> review = SeasonPortfolio.seasonReview(
                st.season, st.objectives, st.reviews, st.squad, st.portfolio);
        String joined = String.join("\n", review);
        assertTrue(joined.contains("SEASON REVIEW"));
        assertTrue(joined.contains("DECISION PORTFOLIO"));
        assertTrue(joined.contains("Strongest call"));
        assertTrue(joined.contains("Hardest lesson"));
        assertTrue(joined.contains("rest-defence"));
        assertTrue(joined.contains("fictional"));
        assertEquals(2, SeasonPortfolio.competencyEvidence(st.portfolio).size());
    }

    @Test public void guidedCopyExistsForEveryStageSurface() {
        SeasonCodec.State st = SeasonCodec.newSeason("s1", "Test FC");
        assertFalse(SeasonScaffolding.preSeasonWalkthrough(st.season, st.objectives).isEmpty());
        SeasonBoard.Indicators in = SeasonBoard.indicatorsFrom(st.season, -1, 60);
        assertFalse(SeasonScaffolding.boardObjectiveHints(st.objectives, in).isEmpty());
        assertFalse(SeasonScaffolding.workedExampleReview().isEmpty());
        SeasonPortfolio.Entry e = st.portfolio.log(
                SeasonPortfolio.DecisionType.BOARD_FACING, 1, "ctx", "accepted target", "", -1);
        assertTrue(SeasonScaffolding.debriefPrompt(e).contains("calibration"));
    }

    @Test public void dailyHookSuggestsFixturePrepAtSaneDifficulty() {
        SeasonCodec.State st = SeasonCodec.newSeason("s1", "Test FC");
        SeasonDailyHook.Task task = SeasonDailyHook.suggest(st);
        assertTrue(task != null);
        assertEquals("season.fixture-prep", task.id);
        assertTrue(task.difficulty >= 1 && task.difficulty <= 5);
        assertTrue(task.minutes > 0);
        assertEquals(SeasonScaffolding.Stage.GUIDED, task.stage);
    }
}
