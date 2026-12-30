package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Single registry of in-app page-route metadata (architecture lane E,
 * 2026-12-21): canonical key, Back parent, dock tab, header section and
 * restorability for every page key, in one table.
 *
 * <p>Before this class the same 50 keys were hand-mirrored in five places
 * that had to be edited together for every new route:
 * {@link MainNavigation#parentPage} and {@link MainNavigation#navTabForPage},
 * {@link PremiumShell#sectionForPage}, and MainActivity's RESTORABLE_PAGES
 * set plus its canonicalPage alias switch -- with three further unwired
 * mirrors recording
 * the same facts for redesign prep. Those call sites now delegate here;
 * their public behaviour, including every default for unknown keys, is
 * unchanged (see RouteRegistryTest, which pins the full table).
 *
 * <p>What this class deliberately does NOT own: rendering.
 * MainActivity.showPage still binds each canonical key to its screen in
 * one switch, because the bindings capture activity state (hubs, pending
 * Coach K context, back callbacks) that a static table cannot. Adding a
 * route is therefore: one row here + one case there (docs/ARCHITECTURE.md,
 * recipe R3). Alias keys (analyse, growth, decision, matchlab) keep rows
 * of their own because their parent/tab/section/restorable facts differ
 * from their canonical key's; showPage rewrites analyse/growth before
 * dispatch, decision/matchlab dispatch as aliases of decide/study.
 *
 * <p>Preserved quirks, recorded not "fixed": board's parent/tab/section
 * are Create; tagger's parent is the alias
 * "matchlab"; matchsim's parent is the alias "decision"; profile-family
 * pages and search highlight no dock tab ("") -- their selected state
 * lives on the shell top-chrome discs; home's parent is null
 * ("leave the app") while an unknown key's parent defaults to "home".
 *
 * <p>Pure Java, no Android imports, so the table is JVM-unit-testable.
 */
final class RouteRegistry {

    /** One page key's metadata. parent is null only for "home". */
    static final class Route {
        final String key;
        final String canonical;
        final String parent;
        final String tab;
        final String section;
        final boolean restorable;

        Route(String key, String canonical, String parent, String tab,
              String section, boolean restorable) {
            this.key = key;
            this.canonical = canonical;
            this.parent = parent;
            this.tab = tab;
            this.section = section;
            this.restorable = restorable;
        }

        boolean isAlias() { return !key.equals(canonical); }
    }

    private static final Map<String, Route> BY_KEY = new LinkedHashMap<>();

    private static void add(String key, String canonical, String parent,
                            String tab, String section, boolean restorable) {
        if (BY_KEY.put(key, new Route(key, canonical, parent, tab, section, restorable)) != null) {
            throw new IllegalStateException("duplicate route key " + key);
        }
    }

    static {
        // key, canonical, parent, dock tab, header section, restorable.
        // Order follows MainActivity.showPage dispatch, aliases last.
        add("home", "home", null, "home", "Heute", true);
        add("learn", "learn", "home", "learn", "Learn", true);
        add("sessionplayer", "sessionplayer", "home", "home", "Heute", true);
        add("study", "study", "analysehome", "analyse", "Study", true);
        add("matchlab", "study", "study", "analyse", "Study", true);
        add("decide", "decide", "learn", "learn", "Decide", true);
        add("decision", "decide", "decide", "learn", "Decide", true);
        add("feedback", "feedback", "learn", "learn", "Feedback", true);
        add("feed", "feed", "learn", "learn", "Learn", true);
        add("sync", "sync", "profile", "", "Profile", true);
        add("board", "boardpro", "create", "create", "Create", true);
        add("boardpro", "boardpro", "create", "create", "Create", true);
        add("create", "create", "home", "create", "Create", true);
        add("session", "session", "create", "create", "Create", true);
        add("matchweek", "matchweek", "session", "create", "Create", true);
        add("livematchday", "livematchday", "session", "create", "Create", true);
        add("model", "model", "create", "create", "Create", true);
        add("modelstudio", "modelstudio", "model", "create", "Create", true);
        add("drillnew", "drillnew", "create", "create", "Create", true);
        add("constraint", "constraint", "create", "create", "Create", true);
        add("djugend", "djugend", "create", "create", "Create", true);
        // Wire-all W3: D-Jugend tab deep links. Canonical page stays
        // "djugend"; MainActivity sets the tab before rendering.
        add("djugendplaner", "djugend", "djugend", "create", "Create", true);
        add("djugenddrills", "djugend", "djugend", "create", "Create", true);
        add("djugendlessons", "djugend", "djugend", "create", "Create", true);
        add("gamelab", "gamelab", "create", "create", "Create", true);
        add("profile", "profile", "home", "", "Profile", true);
        add("settings", "settings", "profile", "", "Profile", true);
        add("notebook", "notebook", "profile", "", "Profile", true);
        add("players", "players", "profile", "", "Profile", true);
        add("idp", "idp", "players", "", "Profile", true);
        add("coach", "coach", "home", "coachk", "Coach K", true);
        add("viva", "viva", "coach", "coachk", "Coach K", true);
        add("proveit", "proveit", "decide", "learn", "Learn", true);
        add("substitution", "substitution", "learn", "learn", "Learn", true);
        add("teamtalk", "teamtalk", "learn", "learn", "Learn", true);
        add("matchsim", "matchsim", "decision", "analyse", "Study", true);
        add("issue", "issue", "home", "home", "Heute", true);
        add("debrief", "debrief", "home", "home", "Heute", true);
        add("diagnostic", "diagnostic", "home", "home", "Heute", true);
        add("review", "review", "study", "analyse", "Study", true);
        add("portfolio", "portfolio", "feedback", "learn", "Feedback", true);
        add("trackingclip", "trackingclip", "study", "analyse", "Study", true);
        add("tagger", "tagger", "matchlab", "analyse", "Analyse", true);
        add("videoembed", "videoembed", "matchvideo", "analyse", "Analyse", true);
        add("analysehome", "analysehome", "home", "analyse", "Analyse", true);
        add("matchvideo", "matchvideo", "analysehome", "analyse", "Analyse", true);
        add("clipimport", "clipimport", "analysehome", "analyse", "Analyse", true);
        add("analysisguide", "analysisguide", "analysehome", "analyse", "Analyse", true);
        add("analysislearn", "analysislearn", "analysisguide", "analyse", "Analyse", true);
        add("examples", "examples", "learn", "learn", "Learn", true);
        add("benchmark", "benchmark", "analysehome", "analyse", "Analyse", true);
        add("vaepvalidation", "vaepvalidation", "analysehome", "analyse", "Analyse", true);
        add("engines", "engines", "analysehome", "analyse", "Analyse", true);
        add("datadepth", "datadepth", "analysehome", "analyse", "Analyse", true);
        add("studymatch", "studymatch", "study", "analyse", "Study", true);
        add("guidedmatch", "guidedmatch", "study", "analyse", "Study", true);
        add("halftime", "halftime", "study", "analyse", "Study", true);
        add("studylog", "studylog", "study", "analyse", "Study", true);
        add("lesson", "lesson", "learn", "learn", "Learn", true);
        add("search", "search", "learn", "", "Search", true);
        add("masterclasses", "masterclasses", "learn", "learn", "Learn", true);
        // Wire-all W1 premium pathways (24 Dec 2026): licence ladder/planner,
        // tactical modules, all graded artefacts, merged glossary.
        add("licencepath", "licencepath", "learn", "learn", "Learn", true);
        add("tacticalpath", "tacticalpath", "learn", "learn", "Learn", true);
        add("artefacts", "artefacts", "learn", "learn", "Learn", true);
        add("glossary", "glossary", "learn", "learn", "Learn", true);
        add("analyse", "study", "study", "analyse", "Study", true);
        add("growth", "profile", "feedback", "", "Feedback", true);
    }

    private RouteRegistry() {}

    /** History push rule (N-01): a dock tap is a root replace and a Back
     *  move never pushes; only a forward move to a different page does.
     *  Pure, unit-tested. */
    static boolean shouldPushHistory(String next, String page,
                                     boolean navigatingBack, boolean rootReplace) {
        return next != null && !next.equals(page) && !navigatingBack && !rootReplace;
    }

    /** The row for a key, or null for null/unknown keys. */
    static Route route(String key) {
        return key == null ? null : BY_KEY.get(key);
    }

    /** Every registered key, in table order (unmodifiable). */
    static List<String> keys() {
        return Collections.unmodifiableList(new ArrayList<>(BY_KEY.keySet()));
    }

    static int size() { return BY_KEY.size(); }

    /**
     * Canonical key for alias routes (decision -&gt; decide,
     * analyse/matchlab -&gt; study, growth -&gt; profile); identity for
     * every other key, including unknown ones; null stays null.
     */
    static String canonicalPage(String page) {
        if (page == null) return null;
        Route route = BY_KEY.get(page);
        return route == null ? page : route.canonical;
    }

    /**
     * In-app Back parent. "home" -&gt; null (leave the app); an unknown
     * key defaults to "home"; null stays null.
     */
    static String parentPage(String page) {
        if (page == null) return null;
        Route route = BY_KEY.get(page);
        return route == null ? "home" : route.parent;
    }

    /**
     * Dock tab to highlight. Profile-family pages and search highlight
     * no dock tab ("") by pinned design (NavigationHighlightTest) --
     * their selected state is the top-chrome disc; "" also
     * for unknown/null. The tab key "coachk" differs from the page
     * key "coach" on purpose; see MainActivity.NAV_TABS.
     */
    static String navTabForPage(String page) {
        Route route = route(page);
        return route == null ? "" : route.tab;
    }

    /** Header section kicker for a page key; "" for unknown/null. */
    static String sectionForPage(String page) {
        Route route = route(page);
        return route == null ? "" : route.section;
    }

    /** Pages that render from the store alone and may be restored after recreate. */
    static boolean isRestorable(String page) {
        Route route = route(page);
        return route != null && route.restorable;
    }

    /**
     * Pages a widget or launcher shortcut may open: restorable pages
     * except "lesson", which needs a lesson id an outside intent
     * cannot meaningfully carry.
     */
    /**
     * True for any registered page key. This is the INTERNAL navigation
     * check (in-app buttons/cards); it must not be confused with
     * {@link #isOpenable}, the external widget/shortcut allowlist.
     * SessionPlayerScreen once used isOpenable for its internal
     * "Open the tool" card, so every mission/tactics route
     * (matchlab/masterclasses/guidedmatch/model/gamelab/boardpro)
     * was refused and the button did nothing.
     */
    static boolean isKnownPage(String page) {
        return route(page) != null;
    }

    /**
     * Sanitizes a saved visit-history stack (head = most recent) for
     * restore: unknown keys are dropped (Back must never land on the
     * unknown-route error card from a stale save), consecutive
     * duplicates of the same canonical screen collapse, and the stack
     * is capped at 24 keeping the most recent entries. Non-consecutive
     * revisits (A-B-A) are the coach's real back path and are kept;
     * the old restore de-duplicated globally and destroyed them.
     * Pure.
     */
    static java.util.ArrayDeque<String> sanitizeHistory(
            java.util.List<String> saved, String current) {
        java.util.ArrayDeque<String> out = new java.util.ArrayDeque<>();
        if (saved == null) return out;
        String previousCanonical = canonicalPage(current);
        for (String step : saved) {
            if (out.size() >= 24) break;
            if (!isKnownPage(step)) continue;
            String canonical = canonicalPage(step);
            if (canonical.equals(previousCanonical)) continue;
            out.addLast(step);
            previousCanonical = canonical;
        }
        return out;
    }

    static boolean isOpenable(String page) {
        // Audit C-25: an exported activity must not let any app open
        // settings/sync/players/coach. Widget + shortcut use "session";
        // home/learn are the only other external entries.
        return "session".equals(page) || "home".equals(page) || "learn".equals(page);
    }
}
