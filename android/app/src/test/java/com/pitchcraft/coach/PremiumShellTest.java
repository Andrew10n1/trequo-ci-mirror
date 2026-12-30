package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R5 shell pure rules: section kicker mapping + motion offsets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumShellTest {

    @Test
    public void everyRestorablePageHasASection() {
        String[] pages = {"home", "learn", "analyse", "create", "profile", "growth", "board",
                "session", "settings", "gamelab", "model", "lesson", "notebook", "players",
                "coach", "feed", "sync", "decision", "substitution", "review", "portfolio",
                "matchlab", "matchsim", "studylog", "studymatch", "study", "decide",
                "feedback", "guidedmatch", "debrief", "issue", "halftime"};
        for (String page : pages) {
            assertTrue(page, !PremiumShell.sectionForPage(page).isEmpty());
        }
        assertEquals("", PremiumShell.sectionForPage(null));
        assertEquals("", PremiumShell.sectionForPage("unknown"));
    }

    @Test
    public void sectionFollowsDestination() {
        assertEquals("Heute", PremiumShell.sectionForPage("home"));
        assertEquals("Study", PremiumShell.sectionForPage("matchlab"));
        assertEquals("Decide", PremiumShell.sectionForPage("decision"));
        assertEquals("Coach K", PremiumShell.sectionForPage("coach"));
        assertEquals("Profile", PremiumShell.sectionForPage("settings"));
    }

    @Test
    public void entranceOffsetsAreDirectionAware() {
        assertEquals(28, PremiumShell.entranceOffsetDp(true, false, false));
        assertEquals(-14, PremiumShell.entranceOffsetDp(false, true, false));
        assertEquals(-10, PremiumShell.entranceOffsetDp(false, false, true));
        assertEquals(12, PremiumShell.entranceOffsetDp(false, false, false));
    }

    @Test
    public void dockPillOpaqueInEveryWorld() {
        // DESIGN-GATE 2026-12-28: flat dock, no floating pill.
        // Ground layer opaque in every world + top hairline layer.
        android.content.Context c = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).setup().get();
        for (TrequoWorld world : TrequoWorld.values()) {
            android.graphics.drawable.LayerDrawable dock =
                    (android.graphics.drawable.LayerDrawable)
                            PremiumShell.pillBackground(c, world);
            android.graphics.drawable.ColorDrawable ground =
                    (android.graphics.drawable.ColorDrawable) dock.getDrawable(0);
            assertEquals(world + " dock alpha", 0xFF,
                    android.graphics.Color.alpha(ground.getColor()));
            assertEquals(world + " dock ground", world.bg, ground.getColor());
            assertTrue(world + " dock hairline",
                    dock.getDrawable(1) instanceof android.graphics.drawable.ColorDrawable);
        }
    }

    @Test
    public void dockLabelsAtLeast12spAndNeverShrinkToFit() {
        // Ugly-list 1: dock labels start at uncapped 12sp, single
        // line, shrink only to the 11dp-equivalent floor in their
        // cell -- never the old FitText 45% shrink, never mid-word.
        android.content.Context c = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).setup().get();
        String[][] tabs = {{"home", "Home", "home"}, {"learn", "Learn", "learn"},
                {"coachk", "Coach K", "coach"}, {"analyse", "Analyse", "analysehome"},
                {"create", "Create", "create"}};
        android.widget.LinearLayout nav = PremiumShell.navBar(c, tabs,
                i -> tabs[i][1], kind -> new android.view.View(c), page -> { });
        float minPx = 12f * c.getResources().getDisplayMetrics().scaledDensity;
        int labels = 0;
        for (int i = 0; i < nav.getChildCount(); i++) {
            android.widget.LinearLayout item =
                    (android.widget.LinearLayout) nav.getChildAt(i);
            TextView label = (TextView) item.getChildAt(1);
            labels++;
            assertTrue("label " + label.getText() + " below 12sp: "
                    + label.getTextSize() + " < " + minPx,
                    label.getTextSize() >= minPx - 0.01f);
            assertTrue("dock label must not shrink-to-fit",
                    !(label instanceof PremiumShell.FitText));
            assertTrue("dock label single line, no ellipsis",
                    label.getMaxLines() == 1 && label.getEllipsize() == null);
        }
        assertEquals(5, labels);
    }

    @Test
    public void dockShrinkHysteresisNeverFlickers() {
        // Tab-bar lane 2026-12-30: shrink only deep in the room,
        // expand near the top or after deliberate upward travel.
        assertTrue(!DockShrink.dockShrunkFor(0, 0, false));
        assertTrue(!DockShrink.dockShrunkFor(120, 0, false));
        assertTrue(DockShrink.dockShrunkFor(121, 0, false));
        assertTrue(DockShrink.dockShrunkFor(400, 47, true));
        assertTrue(!DockShrink.dockShrunkFor(400, 48, true));
        assertTrue(!DockShrink.dockShrunkFor(23, 0, true));
        assertTrue(DockShrink.DOCK_ITEM_SHRUNK_MIN_DP >= 48);
        assertTrue(DockShrink.DOCK_BAR_SHRUNK_MIN_DP >= 48);
    }

    @Test
    public void shrunkDockKeepsLabelsDescriptionsAndTargets() {
        // DE labels (longest dock words) at shrink: every cell keeps
        // its visible label, full TalkBack description and a >=48dp
        // target; expanding restores resting geometry exactly.
        android.content.Context c = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).setup().get();
        String[][] tabs = {{"home", "Start", "home"}, {"learn", "Lernen", "learn"},
                {"coachk", "Coach K", "coach"}, {"analyse", "Analyse", "analysehome"},
                {"create", "Erstellen", "create"}};
        android.widget.LinearLayout nav = PremiumShell.navBar(c, tabs,
                i -> tabs[i][1], kind -> new android.view.View(c), page -> { });
        float density = c.getResources().getDisplayMetrics().density;
        DockShrink.setDockShrunk(nav, true);
        assertEquals(5, nav.getChildCount());
        for (int i = 0; i < nav.getChildCount(); i++) {
            android.widget.LinearLayout item =
                    (android.widget.LinearLayout) nav.getChildAt(i);
            assertTrue("cell " + i + " target below 48dp",
                    item.getMinimumHeight() >= 48 * density);
            assertEquals(tabs[i][1], String.valueOf(item.getContentDescription()));
            TextView label = (TextView) item.getChildAt(1);
            assertEquals(tabs[i][1], String.valueOf(label.getText()));
            assertEquals(android.view.View.VISIBLE, label.getVisibility());
            assertEquals(Math.round(20 * density),
                    item.getChildAt(0).getLayoutParams().height);
        }
        DockShrink.setDockShrunk(nav, false);
        for (int i = 0; i < nav.getChildCount(); i++) {
            android.widget.LinearLayout item =
                    (android.widget.LinearLayout) nav.getChildAt(i);
            assertEquals(Math.round(DockShrink.DOCK_ITEM_MIN_DP * density),
                    item.getMinimumHeight());
            assertEquals(Math.round(PremiumUi.NAV_GLYPH_DP * density),
                    item.getChildAt(0).getLayoutParams().height);
        }
    }

    @Test
    public void collapsedMastheadKeepsWordmarkAndSection() {
        android.content.Context c = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).setup().get();
        android.widget.LinearLayout header = PremiumShell.header(c, () -> { });
        PremiumShell.setSection(header, "Analyse");
        int restTop = header.getPaddingTop();
        DockShrink.setHeaderCollapsed(header, true);
        assertTrue(header.getPaddingTop() < restTop);
        android.view.View section = header.findViewWithTag(PremiumShell.TAG_SECTION);
        assertEquals("ANALYSE", String.valueOf(((TextView) section).getText()));
        DockShrink.setHeaderCollapsed(header, false);
        assertEquals(restTop, header.getPaddingTop());
    }
}
