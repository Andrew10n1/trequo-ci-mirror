package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane A (ui-ux-transformation, 3 Dec 2026): the nav highlight must ALWAYS show the page
 * actually on screen. Regression test for the 3 Dec device-pass defect — the bottom nav
 * highlighted Coach while the Session Builder was open, although the Coach tab opens Coach K.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "port")
public class NavigationHighlightTest {

    /** Tab key whose gold underline is visible, or "" when nothing is highlighted. */
    private static String visibleTab(MainActivity a) {
        String found = "";
        int visible = 0;
        for (int i = 0; i < a.navigation.getChildCount() && i < MainActivity.NAV_TABS.length; i++) {
            LinearLayout item = (LinearLayout) a.navigation.getChildAt(i);
            // The Coach K orb has no underline; it is highlighted by its selected state instead.
            boolean underline = item.getChildCount() > 2 && item.getChildAt(2).getVisibility() == View.VISIBLE;
            if (underline || item.isSelected()) {
                found = MainActivity.NAV_TABS[i][0];
                visible++;
            }
        }
        assertTrue("at most one tab may be highlighted at a time", visible <= 1);
        return found;
    }

    @Test public void highlightRuleCoversEveryPageKey() {
        // Learning destinations and their children.
        assertEquals("home", MainNavigation.navTabForPage("home", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("learn", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("lesson", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("feed", "create"));
        // Mockup tabs (16 Dec 2026): Study folds under Analyse; Decide and Feedback under Learn.
        assertEquals("analyse", MainNavigation.navTabForPage("study", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("analyse", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("analysehome", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("review", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("matchlab", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("trackingclip", "create"));
        assertEquals("analyse", MainNavigation.navTabForPage("matchsim", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("decide", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("decision", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("feedback", "create"));
        assertEquals("learn", MainNavigation.navTabForPage("portfolio", "create"));
        assertEquals("coachk", MainNavigation.navTabForPage("coach", "create"));
        // The tactical boards and D-Jugend are Create tools, as in the mockups.
        assertEquals("create", MainNavigation.navTabForPage("board", "analyse"));
        assertEquals("create", MainNavigation.navTabForPage("boardpro"));
        assertEquals("create", MainNavigation.navTabForPage("djugend"));
        assertEquals("create", MainNavigation.navTabForPage("create", "create"));
        assertEquals("create", MainNavigation.navTabForPage("session", "create"));
        assertEquals("create", MainNavigation.navTabForPage("model", "create"));
        assertEquals("create", MainNavigation.navTabForPage("gamelab", "create"));
        // Secondary pages highlight nothing.
        assertEquals("", MainNavigation.navTabForPage("profile", "create"));
        assertEquals("", MainNavigation.navTabForPage("settings", "create"));
        assertEquals("", MainNavigation.navTabForPage("notebook", "create"));
        assertEquals("", MainNavigation.navTabForPage("players", "create"));
        assertEquals("", MainNavigation.navTabForPage("sync", "create"));
        assertEquals("", MainNavigation.navTabForPage(null, "create"));
        assertEquals("", MainNavigation.navTabForPage("unknown-page", "create"));
    }

    @Test public void highlightedTabEqualsShownPage() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        String[][] cases = {
                {"home", "home"}, {"learn", "learn"}, {"study", "analyse"}, {"analyse", "analyse"},
                {"decide", "learn"}, {"decision", "learn"},
                {"feedback", "learn"}, {"growth", ""}, {"portfolio", "learn"},
                {"coach", "coachk"}, {"review", "analyse"}, {"matchlab", "analyse"}, {"board", "create"},
                {"create", "create"}, {"session", "create"}, {"model", "create"}, {"gamelab", "create"},
                {"profile", ""}, {"settings", ""}, {"notebook", ""}, {"players", ""}, {"sync", ""}};
        for (String[] c : cases) {
            a.showPage(c[0]);
            assertEquals("page " + c[0] + " must highlight tab '" + c[1] + "'",
                    c[1], visibleTab(a));
        }
    }

    @Test public void boardHighlightFollowsThePageOnScreen() {
        // Transform lane 4 (Dec 2026): the Board is a Study page, so it highlights Study
        // wherever the visit started — the old "only when entered from Study" rule depended
        // on mutable boardTab state and left the Board unhighlighted after a restore or a
        // visit from Home. boardTab still drives the Board's back link, never the highlight.
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("study");
        a.showPage("board");
        assertEquals("board entered from Study highlights Create", "create", visibleTab(a));
        a.showPage("home");
        a.showPage("board");
        assertEquals("board entered from Home still highlights Create", "create", visibleTab(a));
    }

    @Test public void activeTabUnderlineIsGoldOnPurple() {
        // Lane T2 (4 Dec 2026): dark purple dock, gold active state. The highlight rule
        // is unchanged — this pins the chrome only. Colours are asserted against the
        // TrequoTheme tokens, not literals: the gold itself is lane T1's token value.
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("learn");
        assertTrue("the dock is flat with a top hairline (DESIGN-GATE)",
                a.navigation.getBackground() instanceof android.graphics.drawable.LayerDrawable);
        assertEquals("flat dock has no elevation", 0f, a.navigation.getElevation(), 0f);
        LinearLayout learnItem = (LinearLayout) a.navigation.getChildAt(1);
        android.widget.TextView learnLabel = (android.widget.TextView) learnItem.getChildAt(1);
        assertEquals("the active section label reads in the world's foreground",
                TrequoWorld.forPage("learn").fg, learnLabel.getCurrentTextColor());
        View learnAccent = learnItem.getChildAt(2);
        assertEquals(View.VISIBLE, learnAccent.getVisibility());
        assertEquals("the active section is marked by the world's accent underline",
                TrequoWorld.forPage("learn").accent,
                ((android.graphics.drawable.ColorDrawable) learnAccent.getBackground()).getColor());
        LinearLayout studyItem = (LinearLayout) a.navigation.getChildAt(3);
        android.widget.TextView studyLabel = (android.widget.TextView) studyItem.getChildAt(1);
        assertEquals("inactive sections stay muted", TrequoWorld.forPage("learn").muted(), studyLabel.getCurrentTextColor());
        assertEquals(View.INVISIBLE, studyItem.getChildAt(2).getVisibility());
    }

    @Test public void sessionBuilderNeverHighlightsCoach() {
        // The 3 Dec 2026 defect, pinned: Session Builder is a Create tool, Coach opens Coach K.
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        for (String page : new String[]{"session", "model", "gamelab", "create"}) {
            a.showPage(page);
            assertEquals("page " + page + " highlights Create, never Coach", "create", visibleTab(a));
        }
    }

    @Test public void tappingACoachKTabOpensCoachK() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        LinearLayout coachItem = (LinearLayout) a.navigation.getChildAt(2);
        assertEquals("Coach K", ((android.widget.TextView) coachItem.getChildAt(1)).getText().toString());
        coachItem.performClick();
        assertEquals("coach", a.page);
        assertEquals("coachk", visibleTab(a));
    }

    @Test public void navIconsLeadAndLabelsStayQuiet() {
        // Icon-first: the glyph leads each section (26dp premium token at normal text);
        // the label is minimal and quiet.
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        assertEquals("five principal sections exactly (dock composition)",
                5, a.navigation.getChildCount());
        assertEquals("search is top chrome, not a dock cell",
                "global-search-entry", a.searchEntryFab.getTag());
        assertTrue("search disc outside the dock",
                a.searchEntryFab.getParent() != a.navigation);
        assertTrue("profile disc outside the dock",
                a.profileEntryFab.getParent() != a.navigation);
        for (int i = 0; i < 5; i++) {
            LinearLayout item = (LinearLayout) a.navigation.getChildAt(i);
            assertTrue("the icon leads the section",
                    item.getChildAt(0) instanceof NavGlyphView);
            // DESIGN-GATE: five equal cells, Coach K same glyph box
            // as every destination, no orb disc.
            int glyphDp = PremiumUi.NAV_GLYPH_DP;
            assertEquals("the icon is premium-glyph wide", PremiumUi.dp(a, glyphDp),
                    item.getChildAt(0).getLayoutParams().width);
            assertEquals("the icon is premium-glyph tall", PremiumUi.dp(a, glyphDp),
                    item.getChildAt(0).getLayoutParams().height);
            String label = ((android.widget.TextView) item.getChildAt(1)).getText().toString();
            assertEquals("the label matches the section table", MainActivity.NAV_TABS[i][1], label);
            assertTrue("labels are minimal and quiet", label.length() <= 11);
        }
    }

    /**
     * Pixel lane D (22 Dec 2026): rd-new-profile rendered an icon-only
     * dock, empty cream band under the glyphs. The colour path was
     * already correct (PROFILE muted on the paper pill), so this pins
     * the whole label state after entering Profile from a dark world:
     * visible, full alpha, paper-world colour, real text, and the pill
     * fully opaque so nothing ghosts through it in any world.
     */
    @Test public void profileDockLabelsVisibleOnDarkDock() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("create");
        a.showPage("profile");
        for (int i = 0; i < MainActivity.NAV_TABS.length; i++) { // five dock cells
            LinearLayout item = (LinearLayout) a.navigation.getChildAt(i);
            android.widget.TextView label = (android.widget.TextView) item.getChildAt(1);
            assertEquals("label visibility tab " + i,
                    View.VISIBLE, label.getVisibility());
            assertEquals("label alpha tab " + i, 1f, label.getAlpha(), 0f);
            assertTrue("label text tab " + i, label.getText().length() > 0);
        }
        android.graphics.drawable.LayerDrawable dock =
                (android.graphics.drawable.LayerDrawable) a.navigation.getBackground();
        assertEquals("flat dock opaque", 0xFF, android.graphics.Color.alpha(
                ((android.graphics.drawable.ColorDrawable) dock.getDrawable(0)).getColor()));
        a.showPage("create");
        dock = (android.graphics.drawable.LayerDrawable) a.navigation.getBackground();
        assertEquals("flat dock opaque (cd-1x ghost)", 0xFF, android.graphics.Color.alpha(
                ((android.graphics.drawable.ColorDrawable) dock.getDrawable(0)).getColor()));
        assertFalse("no stock vertical scrollbar",
                a.pageScroll.isVerticalScrollBarEnabled());
        assertFalse("no stock horizontal scrollbar",
                a.pageScroll.isHorizontalScrollBarEnabled());
    }

    /**
     * Pixel lane D (22 Dec 2026): the Coach K entry card was a grey
     * slab with a board-blue kicker in Create because ProToolUi's
     * static world defaults to BOARD and the card never set it. The
     * card now takes the world of the page it sits on.
     */
    @Test public void coachKCardWearsPageWorldNotBoard() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("create");
        View card = CoachKSurfaceEntry.card(a, () -> null);
        assertEquals(TrequoWorld.CREATE, ProToolUi.world());
        android.widget.TextView kicker =
                (android.widget.TextView) ((LinearLayout) card).getChildAt(0);
        assertEquals("kicker is Create accent, not board blue",
                TrequoWorld.CREATE.accent, kicker.getCurrentTextColor());
        android.graphics.drawable.GradientDrawable plate =
                (android.graphics.drawable.GradientDrawable) card.getBackground();
        // One-piece square-hairline grammar (27 Dec 2026): the card
        // is a square transparent cell on the page ground, not the
        // rounded filled glass plate (R_GLASS) it replaced.
        assertEquals("card is square, not rounded glass",
                0f, plate.getCornerRadius(), 1f);
    }

    /** Dock composition (26 Dec 2026): Profile/Search pages select
     *  their top-chrome disc (ring + selected + spoken suffix), the
     *  dock itself stays unborrowed, and Coach K active shows its
     *  accent bar (non-colour cue, nav F4). */
    @Test public void profileAndSearchSelectChromeDiscNotDock() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("profile");
        assertEquals("", visibleTab(a));
        assertTrue(a.profileEntryFab.isSelected());
        assertTrue(a.profileEntryFab.getContentDescription().toString()
                .endsWith(", selected"));
        assertFalse(a.searchEntryFab.isSelected());
        a.showPage("settings");
        assertTrue("profile family keeps disc selected",
                a.profileEntryFab.isSelected());
        a.showPage("search");
        assertEquals("", visibleTab(a));
        assertEquals(View.VISIBLE, a.searchEntryFab.getVisibility());
        assertTrue(a.searchEntryFab.isSelected());
        assertTrue(a.searchEntryFab.getContentDescription().toString()
                .endsWith(", selected"));
        assertFalse(a.profileEntryFab.isSelected());
        a.showPage("coach");
        LinearLayout coachItem = (LinearLayout) a.navigation.getChildAt(2);
        assertEquals("coach accent visible when active",
                View.VISIBLE, coachItem.getChildAt(2).getVisibility());
        assertEquals("coach label visible like every cell (no orb)",
                View.VISIBLE,
                ((android.widget.TextView) coachItem.getChildAt(1)).getVisibility());
    }

    @Test public void mastheadBelongsToTheIssueNotTheChrome() {
        // Round-5 mockups: no global bar on a phone. Every screen carries its own top row, so the
        // shell header stays hidden everywhere in portrait (the wide rail layout keeps it).
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        a.showPage("home");
        assertEquals(View.GONE, a.shellHeader.getVisibility());
        a.showPage("learn");
        assertEquals(View.GONE, a.shellHeader.getVisibility());
        a.showPage("home");
        assertEquals(View.GONE, a.shellHeader.getVisibility());
    }
}
