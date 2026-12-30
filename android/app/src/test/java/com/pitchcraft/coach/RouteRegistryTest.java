package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/**
 * Pins the full RouteRegistry table against the five hand-mirrored tables
 * it replaced (MainNavigation.parentPage/navTabForPage,
 * PremiumShell.sectionForPage, MainActivity RESTORABLE_PAGES +
 * canonicalPage) at main 66304d7b, plus every unknown/null default.
 * A deliberate route change updates this table in the same commit.
 */
public class RouteRegistryTest {

    // key, canonical, parent, tab, section, restorable
    private static final String[][] TABLE = {
        {"home", "home", null, "home", "Heute", "true"},
        {"learn", "learn", "home", "learn", "Learn", "true"},
        {"sessionplayer", "sessionplayer", "home", "home", "Heute", "true"},
        {"study", "study", "analysehome", "analyse", "Study", "true"},
        {"matchlab", "study", "study", "analyse", "Study", "true"},
        {"decide", "decide", "learn", "learn", "Decide", "true"},
        {"decision", "decide", "decide", "learn", "Decide", "true"},
        {"feedback", "feedback", "learn", "learn", "Feedback", "true"},
        {"feed", "feed", "learn", "learn", "Learn", "true"},
        {"sync", "sync", "profile", "", "Profile", "true"},
        {"board", "boardpro", "create", "create", "Create", "true"},
        {"boardpro", "boardpro", "create", "create", "Create", "true"},
        {"create", "create", "home", "create", "Create", "true"},
        {"session", "session", "create", "create", "Create", "true"},
        {"model", "model", "create", "create", "Create", "true"},
        {"modelstudio", "modelstudio", "model", "create", "Create", "true"},
        {"drillnew", "drillnew", "create", "create", "Create", "true"},
        {"constraint", "constraint", "create", "create", "Create", "true"},
        {"djugend", "djugend", "create", "create", "Create", "true"},
        {"djugendplaner", "djugend", "djugend", "create", "Create", "true"},
        {"djugenddrills", "djugend", "djugend", "create", "Create", "true"},
        {"djugendlessons", "djugend", "djugend", "create", "Create", "true"},
        {"gamelab", "gamelab", "create", "create", "Create", "true"},
        {"profile", "profile", "home", "", "Profile", "true"},
        {"settings", "settings", "profile", "", "Profile", "true"},
        {"notebook", "notebook", "profile", "", "Profile", "true"},
        {"players", "players", "profile", "", "Profile", "true"},
        {"idp", "idp", "players", "", "Profile", "true"},
        {"coach", "coach", "home", "coachk", "Coach K", "true"},
        {"viva", "viva", "coach", "coachk", "Coach K", "true"},
        {"proveit", "proveit", "decide", "learn", "Learn", "true"},
        {"substitution", "substitution", "learn", "learn", "Learn", "true"},
        {"teamtalk", "teamtalk", "learn", "learn", "Learn", "true"},
        {"matchsim", "matchsim", "decision", "analyse", "Study", "true"},
        {"issue", "issue", "home", "home", "Heute", "true"},
        {"debrief", "debrief", "home", "home", "Heute", "true"},
        {"diagnostic", "diagnostic", "home", "home", "Heute", "true"},
        {"review", "review", "study", "analyse", "Study", "true"},
        {"portfolio", "portfolio", "feedback", "learn", "Feedback", "true"},
        {"trackingclip", "trackingclip", "study", "analyse", "Study", "true"},
        {"tagger", "tagger", "matchlab", "analyse", "Analyse", "true"},
        {"videoembed", "videoembed", "matchvideo", "analyse", "Analyse", "true"},
        {"analysehome", "analysehome", "home", "analyse", "Analyse", "true"},
        {"matchvideo", "matchvideo", "analysehome", "analyse", "Analyse", "true"},
        {"clipimport", "clipimport", "analysehome", "analyse", "Analyse", "true"},
        {"analysisguide", "analysisguide", "analysehome", "analyse", "Analyse", "true"},
        {"studymatch", "studymatch", "study", "analyse", "Study", "true"},
        {"guidedmatch", "guidedmatch", "study", "analyse", "Study", "true"},
        {"halftime", "halftime", "study", "analyse", "Study", "true"},
        {"studylog", "studylog", "study", "analyse", "Study", "true"},
        {"lesson", "lesson", "learn", "learn", "Learn", "true"},
        {"search", "search", "learn", "", "Search", "true"},
        {"masterclasses", "masterclasses", "learn", "learn", "Learn", "true"},
        {"licencepath", "licencepath", "learn", "learn", "Learn", "true"},
        {"tacticalpath", "tacticalpath", "learn", "learn", "Learn", "true"},
        {"artefacts", "artefacts", "learn", "learn", "Learn", "true"},
        {"glossary", "glossary", "learn", "learn", "Learn", "true"},
        {"analyse", "study", "study", "analyse", "Study", "true"},
        {"growth", "profile", "feedback", "", "Feedback", "true"},
        {"matchweek", "matchweek", "session", "create", "Create", "true"},
        {"livematchday", "livematchday", "session", "create", "Create", "true"},
        {"benchmark", "benchmark", "analysehome", "analyse", "Analyse", "true"},
        {"vaepvalidation", "vaepvalidation", "analysehome", "analyse", "Analyse", "true"},
        {"engines", "engines", "analysehome", "analyse", "Analyse", "true"},
            {"datadepth", "datadepth", "analysehome", "analyse", "Analyse", "true"},
        {"analysislearn", "analysislearn", "analysisguide", "analyse", "Analyse", "true"},
        {"examples", "examples", "learn", "learn", "Learn", "true"},
    };

    @Test public void fullTableMatchesPreRegistryBehaviour() {
        assertEquals(TABLE.length, RouteRegistry.size());
        for (String[] row : TABLE) {
            String key = row[0];
            assertEquals(key + " canonical", row[1], RouteRegistry.canonicalPage(key));
            assertEquals(key + " parent", row[2], RouteRegistry.parentPage(key));
            assertEquals(key + " tab", row[3], RouteRegistry.navTabForPage(key));
            assertEquals(key + " section", row[4], RouteRegistry.sectionForPage(key));
            assertEquals(key + " restorable",
                    Boolean.parseBoolean(row[5]), RouteRegistry.isRestorable(key));
            // C-25: external openable is an allowlist (session/home/learn),
            // not every restorable page.
            assertEquals(key + " openable",
                    "session".equals(key) || "home".equals(key) || "learn".equals(key),
                    RouteRegistry.isOpenable(key));
        }
    }

    @Test public void unknownAndNullDefaultsArePreserved() {
        assertNull(RouteRegistry.route(null));
        assertNull(RouteRegistry.route("no-such-page"));
        assertNull(RouteRegistry.canonicalPage(null));
        assertEquals("no-such-page", RouteRegistry.canonicalPage("no-such-page"));
        assertNull(RouteRegistry.parentPage(null));
        assertEquals("home", RouteRegistry.parentPage("no-such-page"));
        assertNull(RouteRegistry.parentPage("home")); // leave the app
        assertEquals("", RouteRegistry.navTabForPage(null));
        assertEquals("", RouteRegistry.navTabForPage("no-such-page"));
        assertEquals("", RouteRegistry.sectionForPage(null));
        assertEquals("", RouteRegistry.sectionForPage("no-such-page"));
        assertFalse(RouteRegistry.isRestorable(null));
        assertFalse(RouteRegistry.isRestorable("no-such-page"));
        assertFalse(RouteRegistry.isOpenable(null));
        assertFalse(RouteRegistry.isOpenable("lesson"));
        assertTrue(RouteRegistry.isOpenable("learn"));
    }

    @Test public void delegatingCallSitesAgreeWithRegistry() {
        for (String key : RouteRegistry.keys()) {
            assertEquals(key, RouteRegistry.parentPage(key), MainNavigation.parentPage(key));
            assertEquals(key, RouteRegistry.navTabForPage(key), MainNavigation.navTabForPage(key));
            assertEquals(key, RouteRegistry.navTabForPage(key),
                    MainNavigation.navTabForPage(key, "analyse"));
            assertEquals(key, RouteRegistry.sectionForPage(key), PremiumShell.sectionForPage(key));
            assertEquals(key, RouteRegistry.canonicalPage(key), MainActivity.canonicalPage(key));
            assertEquals(key, RouteRegistry.isOpenable(key), MainActivity.isOpenablePage(key));
        }
    }

    @Test public void aliasesAndParentsResolveInsideTheRegistry() {
        for (String key : RouteRegistry.keys()) {
            RouteRegistry.Route route = RouteRegistry.route(key);
            assertNotNull(key + " canonical row", RouteRegistry.route(route.canonical));
            if (route.parent != null) {
                assertNotNull(key + " parent row", RouteRegistry.route(route.parent));
            }
        }
    }
}
