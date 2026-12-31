package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** 28 states in 6 containers, changed taps, ME sheet, search from LEARN (31 Dec 2026). */
public class ContainersTest {

    @Test public void everyStateHasExactlyOneContainer() {
        int[] counts = new int[Containers.Container.values().length];
        for (int state = 1; state <= 28; state++) {
            Containers.Container c = Containers.containerOf(state);
            assertNotNull("state " + state, c);
            counts[c.ordinal()]++;
        }
        assertEquals(3, counts[Containers.Container.HOME.ordinal()]);
        assertEquals(2, counts[Containers.Container.LEARN.ordinal()]);
        assertEquals(6, counts[Containers.Container.TEAM.ordinal()]);
        assertEquals(7, counts[Containers.Container.MATCH_HUB.ordinal()]);
        assertEquals(8, counts[Containers.Container.PLAYER.ordinal()]);
        assertEquals(2, counts[Containers.Container.ME.ordinal()]);
        assertNull(Containers.containerOf(0));
        assertNull(Containers.containerOf(29));
    }

    @Test public void changedTaps() {
        assertEquals(12, Containers.homeLineTap("TRAIN"));
        assertEquals(21, Containers.homeLineTap("REVIEW"));
        assertEquals(4, Containers.homeLineTap("LEARN"));
        assertEquals(10, Containers.homeLineTap("PLAN"));
        assertEquals(-1, Containers.homeLineTap("SETTINGS"));
        assertEquals(Containers.Container.TEAM, Containers.containerOf(Containers.homeLineTap("TRAIN")));
        assertEquals(Containers.Container.MATCH_HUB, Containers.containerOf(Containers.homeLineTap("REVIEW")));
        assertEquals(Containers.MatchMode.DATA, Containers.matchModeOf(21));
    }

    @Test public void meSheetAndLearnSearch() {
        assertEquals(24, Containers.profileMarkTap());
        assertEquals(26, Containers.meGearTap());
        assertEquals(Containers.Container.ME, Containers.containerOf(24));
        assertEquals(Containers.Container.ME, Containers.containerOf(26));
        assertEquals(25, Containers.learnSearchTap());
        assertEquals(Containers.Container.LEARN, Containers.containerOf(25));
        assertEquals(18, Containers.matchHubPreviewTap());
        assertEquals(22, Containers.watchPreviewTap());
        assertEquals(13, Containers.jugendPreviewTap());
    }

    @Test public void matchHubModesAndDefaults() {
        assertEquals(Containers.MatchMode.GAME, Containers.matchModeOf(18));
        assertEquals(Containers.MatchMode.GAME, Containers.matchModeOf(19));
        assertEquals(Containers.MatchMode.GAME, Containers.matchModeOf(27));
        assertEquals(Containers.MatchMode.GAME, Containers.matchModeOf(28));
        assertEquals(Containers.MatchMode.IDEA, Containers.matchModeOf(20));
        assertEquals(Containers.MatchMode.WATCH, Containers.matchModeOf(22));
        assertNull(Containers.matchModeOf(2));
        assertEquals(2, Containers.defaultState(Containers.Container.HOME));
        assertEquals(4, Containers.defaultState(Containers.Container.LEARN));
        assertEquals(10, Containers.defaultState(Containers.Container.TEAM));
        assertEquals(24, Containers.defaultState(Containers.Container.ME));
    }

    @Test public void backAndScreen17() {
        assertEquals(Containers.Container.TEAM,
                Containers.backFrom(Containers.Container.PLAYER, Containers.Container.TEAM));
        assertEquals(Containers.Container.HOME,
                Containers.backFrom(Containers.Container.ME, Containers.Container.HOME));
        assertEquals(Containers.Container.HOME,
                Containers.backFrom(Containers.Container.LEARN, null));
        assertNull(Containers.backFrom(Containers.Container.HOME, null));
        assertTrue(Containers.stateHasNoControl(17));
        assertFalse(Containers.stateHasNoControl(16));
        assertFalse(Containers.stateHasNoControl(18));
    }

    @Test public void legacyPagesMergeIntoContainers() {
        assertEquals(Containers.Container.ME, Containers.containerOfPage("settings"));
        assertEquals(Containers.Container.ME, Containers.containerOfPage("profile"));
        assertEquals(Containers.Container.TEAM, Containers.containerOfPage("djugend"));
        assertEquals(Containers.Container.MATCH_HUB, Containers.containerOfPage("review"));
        assertEquals(Containers.Container.PLAYER, Containers.containerOfPage("lesson"));
        assertEquals(Containers.Container.LEARN, Containers.containerOfPage("learn"));
        assertEquals(Containers.Container.HOME, Containers.containerOfPage("home"));
    }

    /**
     * Every one of the 47 census showPage("...") keys (census.json at base
     * 3253ff2) maps to its named container; none may silently fall through to
     * the HOME default. Regression: viva/search/tagger/trackingclip/modelstudio
     * fell through, and matchsim was PLAYER instead of MATCH HUB.
     */
    @Test public void everyCensusPageKeyMapsToItsContainer() {
        Object[][] expected = {
            {"home", Containers.Container.HOME},
            {"diagnostic", Containers.Container.HOME},
            {"debrief", Containers.Container.HOME},
            {"issue", Containers.Container.HOME},
            {"learn", Containers.Container.LEARN},
            {"feed", Containers.Container.LEARN},
            {"masterclasses", Containers.Container.LEARN},
            {"notebook", Containers.Container.LEARN},
            {"search", Containers.Container.LEARN},
            {"create", Containers.Container.TEAM},
            {"session", Containers.Container.TEAM},
            {"djugend", Containers.Container.TEAM},
            {"players", Containers.Container.TEAM},
            {"analyse", Containers.Container.MATCH_HUB},
            {"analysehome", Containers.Container.MATCH_HUB},
            {"study", Containers.Container.MATCH_HUB},
            {"matchlab", Containers.Container.MATCH_HUB},
            {"review", Containers.Container.MATCH_HUB},
            {"guidedmatch", Containers.Container.MATCH_HUB},
            {"studymatch", Containers.Container.MATCH_HUB},
            {"studylog", Containers.Container.MATCH_HUB},
            {"matchvideo", Containers.Container.MATCH_HUB},
            {"clipimport", Containers.Container.MATCH_HUB},
            {"analysisguide", Containers.Container.MATCH_HUB},
            {"board", Containers.Container.MATCH_HUB},
            {"model", Containers.Container.MATCH_HUB},
            {"gamelab", Containers.Container.MATCH_HUB},
            {"matchsim", Containers.Container.MATCH_HUB},
            {"tagger", Containers.Container.MATCH_HUB},
            {"trackingclip", Containers.Container.MATCH_HUB},
            {"modelstudio", Containers.Container.MATCH_HUB},
            {"lesson", Containers.Container.PLAYER},
            {"sessionplayer", Containers.Container.PLAYER},
            {"decide", Containers.Container.PLAYER},
            {"decision", Containers.Container.PLAYER},
            {"proveit", Containers.Container.PLAYER},
            {"substitution", Containers.Container.PLAYER},
            {"teamtalk", Containers.Container.PLAYER},
            {"halftime", Containers.Container.PLAYER},
            {"coach", Containers.Container.PLAYER},
            {"viva", Containers.Container.PLAYER},
            {"profile", Containers.Container.ME},
            {"settings", Containers.Container.ME},
            {"sync", Containers.Container.ME},
            {"feedback", Containers.Container.ME},
            {"growth", Containers.Container.ME},
            {"portfolio", Containers.Container.ME},
            {"analysislearn", Containers.Container.MATCH_HUB},
            {"artefacts", Containers.Container.LEARN},
            {"benchmark", Containers.Container.MATCH_HUB},
            {"constraint", Containers.Container.TEAM},
            {"datadepth", Containers.Container.MATCH_HUB},
            {"engines", Containers.Container.MATCH_HUB},
            {"examples", Containers.Container.LEARN},
            {"glossary", Containers.Container.LEARN},
            {"idp", Containers.Container.TEAM},
            {"licencepath", Containers.Container.LEARN},
            {"livematchday", Containers.Container.MATCH_HUB},
            {"matchweek", Containers.Container.TEAM},
            {"tacticalpath", Containers.Container.LEARN},
            {"vaepvalidation", Containers.Container.MATCH_HUB},
        };
        assertEquals("census rows 47 old + 14 new", 61, expected.length);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Object[] row : expected) {
            String key = (String) row[0];
            assertTrue("duplicate key " + key, seen.add(key));
            assertEquals("page key " + key, row[1], Containers.containerOfPage(key));
        }
        assertEquals(61, seen.size());
        // Routed in MainActivity's switch but with no literal showPage("...")
        // call, so outside the 47 census keys; they must not fall through either.
        assertEquals(Containers.Container.MATCH_HUB, Containers.containerOfPage("boardpro"));
        assertEquals(Containers.Container.TEAM, Containers.containerOfPage("drillnew"));
        assertEquals(Containers.Container.MATCH_HUB, Containers.containerOfPage("videoembed"));
    }
}
