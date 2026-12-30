package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class BackStackAndStoreTest {

    @Test public void parentMapCoversEveryHubAndSecondaryScreen() {
        // Lane A (ui-ux-transformation, 3 Dec 2026): the five principal destinations and
        // Home are the roots; legacy keys keep their old parents' new names.
        assertEquals("home", MainNavigation.parentPage("learn"));
        // Mockup tabs (16 Dec 2026): Study hangs under Analyse; Decide and Feedback under Learn.
        assertEquals("analysehome", MainNavigation.parentPage("study"));
        assertEquals("home", MainNavigation.parentPage("analysehome"));
        assertEquals("learn", MainNavigation.parentPage("decide"));
        assertEquals("learn", MainNavigation.parentPage("feedback"));
        assertEquals("home", MainNavigation.parentPage("coach"));
        assertEquals("home", MainNavigation.parentPage("create"));
        assertEquals("home", MainNavigation.parentPage("profile"));
        assertEquals("learn", MainNavigation.parentPage("lesson"));
        assertEquals("learn", MainNavigation.parentPage("feed"));
        assertEquals("study", MainNavigation.parentPage("analyse"));
        assertEquals("create", MainNavigation.parentPage("board"));
        assertEquals("study", MainNavigation.parentPage("matchlab"));
        assertEquals("study", MainNavigation.parentPage("review"));
        assertEquals("decide", MainNavigation.parentPage("decision"));
        assertEquals("feedback", MainNavigation.parentPage("growth"));
        assertEquals("feedback", MainNavigation.parentPage("portfolio"));
        // Session Builder placement is Lane C's call: parent "create" assumes it stays
        // inside Create (see CONTRACT.md). If Lane C moves it, update these three lines.
        assertEquals("create", MainNavigation.parentPage("session"));
        assertEquals("create", MainNavigation.parentPage("model"));
        assertEquals("create", MainNavigation.parentPage("gamelab"));
        assertEquals("profile", MainNavigation.parentPage("settings"));
        // Test updated to the redesign: 19fec325 moved growth under Feedback (MainActivity.java:491) and added
        // the growth -> feedback line above, leaving this older growth -> profile line contradicting it.
        assertEquals("profile", MainNavigation.parentPage("players"));
        assertEquals("profile", MainNavigation.parentPage("notebook"));
        assertEquals("profile", MainNavigation.parentPage("sync"));
        assertNull("home is the root; System Back leaves the app from here", MainNavigation.parentPage("home"));
    }

    @Test public void systemBackReturnsFromASecondaryPageInsteadOfClosing() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.showPage("profile");
        a.showPage("settings");
        assertEquals("settings", a.page);
        a.onBackPressed();
        assertEquals("profile", a.page);
        a.onBackPressed();
        assertEquals("home", a.page);
    }

    @Test public void backUsesTheParentMapWhenThereIsNoHistory() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.showPage("board");
        java.util.ArrayDeque<String> emptied = a.historyForTest();
        emptied.clear();
        a.onBackPressed();
        assertEquals("create", a.page);
    }

    @Test public void aWrongTypedValueIsRemovedAndTheFallbackReturned() {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore store = new PitchCraftStore(c);
        c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit().putFloat("quizStep", 2.5f).commit();
        assertEquals(-1, store.getInt("quizStep", -1));
        assertNull("the bad value must not survive to the next launch",
                c.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).getAll().get("quizStep"));
    }

    /** Match Sim is reachable from Analyse and from Decide; its own Back must follow the visit. */
    @Test public void matchSimBackReturnsToTheSectionTheVisitStartedFrom() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.showPage("study");
        a.showPage("matchsim");
        assertEquals("matchsim", a.page);
        assertTrue("the Match Sim screen has no back affordance", clickBack(a.body));
        assertEquals("Back from a Match Sim opened in Analyse must return to Analyse, not to Decide",
                "study", a.page);
    }

    /** A rotation recreates the activity; the in-app back path must survive it. */
    @Test public void theVisitHistorySurvivesARecreate() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = controller.get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.showPage("study");
        a.showPage("review");
        Bundle saved = new Bundle();
        controller.saveInstanceState(saved);
        controller.pause().stop().destroy();
        MainActivity restored = Robolectric.buildActivity(MainActivity.class)
                .create(saved).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(restored);
        assertEquals("review", restored.page);
        restored.onBackPressed();
        assertEquals("a recreate must not rewrite the back path to the parent page",
                "study", restored.page);
    }

    private static boolean clickBack(View root) {
        if (root instanceof TextView) {
            CharSequence label = ((TextView) root).getText();
            if (label != null && label.toString().startsWith("\u2190")) {
                root.performClick();
                return true;
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (clickBack(group.getChildAt(i))) return true;
            }
        }
        return false;
    }
}
