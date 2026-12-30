package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Written 2026-11-26 by Instinct. Not run: testing is paused. */
public class GameModelRulesTest {
    @Test public void emptyModelAsksForPrinciplesOnly() {
        List<GameModelRules.Finding> f = GameModelRules.check(new HashMap<>());
        assertEquals(1, f.size());
        assertEquals("missing", f.get(0).kind);
    }

    @Test public void pressWithoutRestDefenceIsFlagged() {
        Map<String, String> m = new HashMap<>();
        m.put("defence", "We press high after losing the ball");
        boolean found = false;
        for (GameModelRules.Finding f : GameModelRules.check(m)) if (f.text.contains("rest defence")) found = true;
        assertTrue(found);
    }

    @Test public void stateCountsLinesOnly() {
        assertEquals("empty", GameModelRules.state("  \n"));
        assertEquals("started", GameModelRules.state("one"));
        assertEquals("developed", GameModelRules.state("one\ntwo"));
    }

    @Test public void noRuleTriggeredIsNotCalledCoherent() {
        String text = GameModelRules.describe(new java.util.ArrayList<>());
        assertTrue(text.contains("not proof"));
    }

    @Test public void germanWrittenModelTriggersSameTensionsInGerman() {
        Map<String, String> m = new HashMap<>();
        m.put("defence", "Wir pressen hoch nach Ballverlust");
        m.put("build", "Kurz von hinten herausspielen");
        m.put("attack", "Direkt spielen mit langem Ball");
        m.put("transitions", "Alle reagieren sofort");
        String de = GameModelRules.describe(GameModelRules.check(m, true), true);
        assertTrue(de, de.contains("Restverteidigung"));
        assertTrue(de, de.contains("kurzes Spiel"));
        assertTrue(de, de.contains("hinten bleibt"));
        assertFalse(de, de.contains("You press"));
        assertFalse(de, de.contains("Build-up favours"));
        // Same German input in EN mode still triggers (bilingual keywords).
        String en = GameModelRules.describe(GameModelRules.check(m, false), false);
        assertTrue(en, en.contains("rest defence"));
        assertTrue(GameModelRules.describe(new java.util.ArrayList<>(), true)
                .contains("kein Beweis"));
    }

    @Test public void legacyKeysAreUnchanged() {
        assertEquals("model.build", GameModelRules.find("build").key);
        assertEquals("model.attack", GameModelRules.find("attack").key);
        assertEquals("model.defence", GameModelRules.find("defence").key);
        assertEquals("model.transitions", GameModelRules.find("transitions").key);
    }
}
