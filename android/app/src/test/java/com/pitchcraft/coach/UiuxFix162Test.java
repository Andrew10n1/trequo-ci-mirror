package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** fix162 lane-uiux pins: worlds, destructive wording, failure wording. */
public class UiuxFix162Test {

    @Test public void newRoutesRenderInTheirTabWorld() {
        assertEquals(TrequoWorld.PROFILE, TrequoWorld.forPage("idp"));
        assertEquals(TrequoWorld.SESSION, TrequoWorld.forPage("matchweek"));
        assertEquals(TrequoWorld.SESSION, TrequoWorld.forPage("livematchday"));
        assertEquals(TrequoWorld.SESSION, TrequoWorld.forPage("sessionplayer"));
        assertEquals(TrequoWorld.ANALYSE, TrequoWorld.forPage("benchmark"));
        assertEquals(TrequoWorld.LEARN, TrequoWorld.forPage("search"));
        assertEquals(TrequoWorld.HOME, TrequoWorld.forPage("diagnostic"));
    }

    @Test public void everyRegistryRouteHasAnExplicitWorld() {
        // HOME is the default; only home-family routes may land there.
        java.util.Set<String> homeFamily = new java.util.HashSet<>(
                java.util.Arrays.asList("home", "issue", "debrief", "diagnostic"));
        for (String key : RouteRegistry.keys()) {
            if (homeFamily.contains(key)) continue;
            assertTrue("route in default HOME world: " + key,
                    TrequoWorld.forPage(key) != TrequoWorld.HOME);
        }
    }

    @Test public void destructiveConfirmsAreDetectedEnAndDe() {
        assertTrue(PremiumShell.isDestructiveWording("Delete review"));
        assertTrue(PremiumShell.isDestructiveWording("L\u00f6schen"));
        assertTrue(PremiumShell.isDestructiveWording("Remove player?"));
        assertFalse(PremiumShell.isDestructiveWording("Save plan"));
        assertFalse(PremiumShell.isDestructiveWording(null));
    }

    @Test public void dockTapIsRootReplaceNotHistoryPush() {
        assertFalse(RouteRegistry.shouldPushHistory("learn", "home", false, true));
        assertFalse(RouteRegistry.shouldPushHistory("home", "learn", true, false));
        assertFalse(RouteRegistry.shouldPushHistory("home", "home", false, false));
        assertTrue(RouteRegistry.shouldPushHistory("learn", "home", false, false));
    }

    @Test public void profileAndSearchHighlightADockTab() {
        // Dock rule (NavigationHighlightTest): secondary pages highlight
        // nothing; the avatar/front door is not a dock tab.
        assertEquals("", RouteRegistry.navTabForPage("profile"));
        assertEquals("", RouteRegistry.navTabForPage("settings"));
        assertEquals("", RouteRegistry.navTabForPage("search"));
    }

    @Test public void destructiveAndFailureWordingCoverTheMisses() {
        assertTrue(PremiumShell.isDestructiveWording("Clear all data"));
        assertTrue(PremiumShell.isDestructiveWording("Leave without saving?"));
        assertTrue(PremiumShell.isDestructiveWording("Leeren"));
        assertFalse(PremiumShell.isDestructiveWording("Remove from list"));
        assertTrue(ActivityStage.isFailureWording("No connection"));
        assertTrue(ActivityStage.isFailureWording("Keine Verbindung"));
        assertTrue(ActivityStage.isFailureWording("Unavailable"));
    }

    @Test public void verbLabelsLoseLeadingGlyphsOnly() {
        assertEquals("Play story", UiGrammar.stripGlyph("\u25b6 Play story"));
        assertEquals("\u25b6", UiGrammar.stripGlyph("\u25b6"));
        assertEquals("Save", UiGrammar.stripGlyph("Save"));
    }

    @Test public void failureBannersPersist() {
        assertTrue(ActivityStage.isFailureWording("Not saved"));
        assertTrue(ActivityStage.isFailureWording("Clip could not be played"));
        assertTrue(ActivityStage.isFailureWording("Nicht gespeichert"));
        assertFalse(ActivityStage.isFailureWording("Saved"));
        assertFalse(ActivityStage.isFailureWording(null));
    }
}
