package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Guided questions and self-mark challenges ported from js/lab.js (audit fix #5). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClipGuidedTest {

    @Test
    public void everyPhaseGetsItsOwnQuestion() {
        assertEquals("Objectives", ClipGuided.guidedPrompt(ClipGuided.PHASE_IN_POSSESSION)[0]);
        assertEquals("Opponent intention", ClipGuided.guidedPrompt(ClipGuided.PHASE_OUT_OF_POSSESSION)[0]);
        assertEquals("Space & time", ClipGuided.guidedPrompt(ClipGuided.PHASE_ATTACKING_TRANSITION)[0]);
        assertEquals("Key moments", ClipGuided.guidedPrompt(ClipGuided.PHASE_DEFENSIVE_TRANSITION)[0]);
        assertEquals("Solutions", ClipGuided.guidedPrompt(ClipGuided.PHASE_SET_PIECE)[0]);
        assertEquals("Structures", ClipGuided.guidedPrompt("")[0]);
        assertEquals("Structures", ClipGuided.guidedPrompt(null)[0]);
        assertEquals("Structures", ClipGuided.guidedPrompt("not-a-phase")[0]);
    }

    @Test
    public void promptsMatchTheWebLab() {
        // The six prompts are the web lab's GUIDED_PROMPTS, word for word.
        assertEquals("Which shape are you in? What does each unit do when the ball moves?",
                ClipGuided.guidedPrompt("")[1]);
        assertEquals("What are you trying to do in possession? How do you progress — through, around, or over?",
                ClipGuided.guidedPrompt(ClipGuided.PHASE_IN_POSSESSION)[1]);
        assertEquals("Where is the space? Who creates it, and who uses it first?",
                ClipGuided.guidedPrompt(ClipGuided.PHASE_ATTACKING_TRANSITION)[1]);
        assertEquals("Which moment decided this passage — a duel, a run, a decision? What changed after it?",
                ClipGuided.guidedPrompt(ClipGuided.PHASE_DEFENSIVE_TRANSITION)[1]);
        assertEquals("What is the opponent trying to do? What would you do to stop it?",
                ClipGuided.guidedPrompt(ClipGuided.PHASE_OUT_OF_POSSESSION)[1]);
        assertEquals("What are your options from here? Which one do you take, and why?",
                ClipGuided.guidedPrompt(ClipGuided.PHASE_SET_PIECE)[1]);
    }

    @Test
    public void challengesMatchTheWebLab() {
        assertEquals(3, ClipGuided.CHALLENGES.length);
        assertEquals("The bypassed press", ClipGuided.CHALLENGES[0].title);
        assertEquals("Low block, no space", ClipGuided.CHALLENGES[1].title);
        assertEquals("The counter-attack trade", ClipGuided.CHALLENGES[2].title);
        for (ClipGuided.Challenge c : ClipGuided.CHALLENGES) assertEquals(4, c.evaluate.length);
    }

    @Test
    public void dominantEventTypeDecidesTheChallenge() {
        assertSame(ClipGuided.CHALLENGES[0], ClipGuided.challengeFor("Press won"));
        assertSame(ClipGuided.CHALLENGES[0], ClipGuided.challengeFor("Turnover"));
        assertSame(ClipGuided.CHALLENGES[1], ClipGuided.challengeFor("Key pass"));
        assertSame(ClipGuided.CHALLENGES[1], ClipGuided.challengeFor("Line break"));
        assertSame(ClipGuided.CHALLENGES[2], ClipGuided.challengeFor("Corner"));
        assertSame(ClipGuided.CHALLENGES[2], ClipGuided.challengeFor("Free kick"));
        assertSame(ClipGuided.CHALLENGES[2], ClipGuided.challengeFor("Goal"));
        assertNull(ClipGuided.challengeFor("Shot"));
        assertNull(ClipGuided.challengeFor("Tackle"));
        assertNull(ClipGuided.challengeFor(null));
    }

    @Test
    public void dominantEventTypeCountsAndTiesGoToFirstSeen() {
        assertEquals("Shot", ClipGuided.dominantEventType(
                Arrays.asList("Shot", "Key pass", "Key pass", "Shot")));
        assertEquals("Shot", ClipGuided.dominantEventType(Arrays.asList("Shot", "Key pass")));
        assertEquals("", ClipGuided.dominantEventType(Collections.<String>emptyList()));
        assertEquals("", ClipGuided.dominantEventType(null));
    }

    @Test
    public void selfMarkLinesAreTheFourEvaluateItems() {
        List<String> lines = ClipGuided.selfMarkLines(ClipGuided.CHALLENGES[0]);
        assertEquals(4, lines.size());
        assertTrue(lines.get(0).startsWith("Name the trigger"));
        assertTrue(ClipGuided.selfMarkLines(null).isEmpty());
    }
}
