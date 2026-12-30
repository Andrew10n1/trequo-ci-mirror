package com.pitchcraft.coach;

/* ThemeTags (5 Dec 2026): the shared theme vocabulary for the diagnosis loop. The mapping rules
   are the bridge between the surfaces' own labels and the canonical themes, so they are pinned
   here — a rule change that re-labels evidence must fail this test first. */

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ThemeTagsTest {
    @Test public void canonicalThemesPassThroughUnchanged() {
        for (String c : ThemeTags.CANONICAL) assertEquals(c, ThemeTags.canonical(c));
        assertEquals("Pressing", ThemeTags.canonical("pressing"));
        assertEquals("Build-up", ThemeTags.canonical("BUILD-UP"));
    }

    @Test public void keywordRules() {
        assertEquals("Pressing", ThemeTags.canonical("Pressing triggers"));
        assertEquals("Transition", ThemeTags.canonical("Counter-pressing"));
        assertEquals("Transition", ThemeTags.canonical("transition"));
        assertEquals("Build-up", ThemeTags.canonical("Build-up play"));
        assertEquals("Defend", ThemeTags.canonical("defence"));
        assertEquals("Defend", ThemeTags.canonical("Defending deep"));
        assertEquals("Attack", ThemeTags.canonical("attack"));
        assertEquals("Set pieces", ThemeTags.canonical("Set pieces"));
        assertEquals("Final third", ThemeTags.canonical("Final third play"));
        assertEquals("Game management", ThemeTags.canonical("Game management"));
        assertEquals("Game management", ThemeTags.canonical("Protect the lead"));
    }

    @Test public void unknownLabelsPassThroughUnchanged() {
        assertEquals("identity", ThemeTags.canonical("identity"));
        assertEquals("Tactics", ThemeTags.canonical("Tactics"));
        assertEquals("", ThemeTags.canonical(null));
        assertEquals("", ThemeTags.canonical("   "));
    }

    @Test public void gameLabScenarioThemes() {
        assertEquals("Build-up", ThemeTags.gameLabScenarioTheme("hp-buildup"));
        assertEquals("Final third", ThemeTags.gameLabScenarioTheme("lb-patience"));
        assertEquals("Transition", ThemeTags.gameLabScenarioTheme("ct-loss"));
        assertEquals("Pressing", ThemeTags.gameLabScenarioTheme("pos-press"));
        assertEquals("Pressing", ThemeTags.gameLabScenarioTheme("late-game"));
        assertEquals("Game management", ThemeTags.gameLabScenarioTheme("lead-80"));
        assertEquals("", ThemeTags.gameLabScenarioTheme("no-such-scenario"));
        assertEquals("", ThemeTags.gameLabScenarioTheme(null));
    }

    @Test public void gameLabPhaseThemes() {
        assertEquals("Build-up", ThemeTags.gameLabPhaseTheme("buildUp"));
        assertEquals("Attack", ThemeTags.gameLabPhaseTheme("attack"));
        assertEquals("Defend", ThemeTags.gameLabPhaseTheme("defend"));
        assertEquals("Transition", ThemeTags.gameLabPhaseTheme("transAtt"));
        assertEquals("Transition", ThemeTags.gameLabPhaseTheme("transDef"));
        assertEquals("", ThemeTags.gameLabPhaseTheme("unknown-phase"));
    }

    @Test public void reviewHintThemes() {
        assertEquals("Transition", ThemeTags.reviewHintTheme("transition"));
        assertEquals("Defend", ThemeTags.reviewHintTheme("defence"));
        assertEquals("Attack", ThemeTags.reviewHintTheme("attack"));
        assertEquals("identity", ThemeTags.reviewHintTheme("identity"));
    }
}
