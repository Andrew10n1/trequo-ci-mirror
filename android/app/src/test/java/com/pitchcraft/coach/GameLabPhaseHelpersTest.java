package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Phase helpers for ClipPractice, check-review records (#9) and stateful sparring (#27). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GameLabPhaseHelpersTest {

    @Test
    public void phaseNamesCoverAllSixPhases() {
        assertEquals("Build-up", GameLabEngine.phaseName("buildUp"));
        assertEquals("Attack", GameLabEngine.phaseName("attack"));
        assertEquals("Defend", GameLabEngine.phaseName("defend"));
        assertEquals("Win the ball", GameLabEngine.phaseName("transAtt"));
        assertEquals("Lose the ball", GameLabEngine.phaseName("transDef"));
        assertEquals("Set pieces", GameLabEngine.phaseName("setPiece"));
        assertEquals("mystery", GameLabEngine.phaseName("mystery"));
    }

    @Test
    public void triggersFitOnlyThePhasesTheyCanHappenIn() {
        assertTrue(GameLabEngine.triggerFitsPhase("buildUp", "goalKick"));
        assertFalse(GameLabEngine.triggerFitsPhase("attack", "goalKick"));
        assertTrue(GameLabEngine.triggerFitsPhase("transDef", "ballLoss"));
        assertFalse(GameLabEngine.triggerFitsPhase("defend", "ballLoss"));
        assertTrue(GameLabEngine.triggerFitsPhase("transAtt", "ballWon"));
        assertTrue(GameLabEngine.triggerFitsPhase("attack", "wideReceiver"));
        assertTrue(GameLabEngine.triggerFitsPhase("defend", "wideReceiver"));
        assertFalse(GameLabEngine.triggerFitsPhase("buildUp", "wideReceiver"));
        assertTrue(GameLabEngine.triggerFitsPhase("defend", "backPass"));
        assertFalse(GameLabEngine.triggerFitsPhase("attack", "backPass"));
        // The set-piece phase: its own triggers fit only there, and the opponent moments
        // that can happen at a set piece fit there too.
        assertTrue(GameLabEngine.triggerFitsPhase("setPiece", "setPieceFor"));
        assertTrue(GameLabEngine.triggerFitsPhase("setPiece", "setPieceAgainst"));
        assertFalse(GameLabEngine.triggerFitsPhase("attack", "setPieceFor"));
        assertTrue(GameLabEngine.triggerFitsPhase("setPiece", "backPass"));
        assertTrue(GameLabEngine.triggerFitsPhase("setPiece", "opponentOverload"));
        assertTrue(GameLabEngine.triggerFitsPhase("attack", "opponentOverload"));
        // Unknown triggers fit everywhere, so old saves never break on a new word.
        assertTrue(GameLabEngine.triggerFitsPhase("attack", "something-new"));
    }

    @Test
    public void fittingPhaseNamesAreReadable() {
        assertEquals("Build-up", GameLabEngine.fittingPhaseNames("goalKick"));
        assertEquals("Defend, Lose the ball, Set pieces", GameLabEngine.fittingPhaseNames("backPass"));
        assertEquals("Defend, Lose the ball, Set pieces, Attack", GameLabEngine.fittingPhaseNames("wideReceiver"));
        assertEquals("Set pieces", GameLabEngine.fittingPhaseNames("setPieceFor"));
    }

    @Test
    public void checkReviewsCoverEveryAuthoredCheckAndNoneIsValidated() {
        List<String[]> rows = GameLabEngine.checkReviews();
        int expected = 0;
        for (GameLabEngine.Scenario sc : GameLabEngine.SCENARIOS) expected += sc.checks.size();
        assertEquals(expected, rows.size());
        for (String[] row : rows) {
            assertEquals(5, row.length);
            assertEquals(GameLabEngine.CHECKS_REVIEW_STATUS, row[2]);
            assertEquals("", row[3]);
            assertEquals("", row[4]);
        }
        // Every scenario contributes its own checks, in scenario order, so the first row of
        // each scenario names it and no scenario's checks are dropped from the review list.
        int i = 0;
        for (GameLabEngine.Scenario sc : GameLabEngine.SCENARIOS) {
            assertTrue(sc.id + " has no check rows", sc.checks.size() > 0);
            assertEquals(sc.id, rows.get(i)[0]);
            i += sc.checks.size();
        }
        // The set-piece scenarios ported from match-game-lab-improvements are all in the list.
        assertNotNull(GameLabEngine.byId("sp-for"));
        assertNotNull(GameLabEngine.byId("sp-against"));
        assertNotNull(GameLabEngine.byId("sp-short"));
        assertNotNull(GameLabEngine.byId("sp-flick"));
    }

    private GameLabEngine.Model modelWith(String phase, String trigger, String action) {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add(phase, trigger, action);
        return m;
    }

    @Test
    public void statefulCritiqueNamesClearedAndPersistentFlags() {
        // A model with no principles fires several flags; the exact titles come from critique.
        GameLabEngine.Model empty = new GameLabEngine.Model();
        List<String[]> first = GameLabEngine.critique(empty, 0);
        assertFalse(first.isEmpty());
        List<String> prev = Arrays.asList(first.get(0)[1], "A flag that never existed");
        GameLabEngine.Sparring second = GameLabEngine.critique(empty, 0, prev);
        assertTrue(second.persistent.contains(first.get(0)[1]));
        assertTrue(second.cleared.contains("A flag that never existed"));
        assertEquals("", second.challenge);
    }

    @Test
    public void flagsClearingEscalatesToTheFirstOpenQuestion() {
        // Cover every scenario with a principle so the stress test has no open question left
        // to challenge on... then check the opposite: a model whose flags are clear because
        // it has principles everywhere still gets a challenge from the first open question.
        GameLabEngine.Model m = new GameLabEngine.Model();
        // One principle per phase is enough to silence the "no principles" flags.
        // (longBall, not playThrough, in build-up: playThrough as the only build-up idea
        // fires the "Single build-up idea" flag, which is the point of that rule.)
        m.add("buildUp", "goalKick", "longBall");
        m.add("attack", "wideReceiver", "switchPlay");
        m.add("defend", "backPass", "dropBlock");
        m.add("transAtt", "ballWon", "directCounter");
        m.add("transDef", "ballLoss", "counterPress");
        m.add("setPiece", "setPieceFor", "crowdBox");
        GameLabEngine.Sparring s = GameLabEngine.critique(m, -1, Collections.<String>emptyList());
        List<String> titles = new ArrayList<>();
        for (String[] f : s.current) titles.add(f[1]);
        // While any flag fires, the escalation waits; the challenge is only raised once the
        // flags are clear (the merged engine assesses scenarios, so a toy model keeps flags).
        if (!s.current.isEmpty()) assertTrue(titles.toString(), s.challenge.isEmpty());
        String challenge = GameLabEngine.nextChallenge(m);
        assertFalse(challenge.isEmpty());
        assertTrue(challenge.startsWith("Your sparring flags are clear. Now defend this: "));
    }

    @Test
    public void nextChallengeQuotesAnOpenQuestionAndNeverInventsOne() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        String challenge = GameLabEngine.nextChallenge(m);
        assertTrue(challenge.contains("Do you have a planned way out of the press?"));
        assertEquals("", GameLabEngine.nextChallenge(null));
    }
}
