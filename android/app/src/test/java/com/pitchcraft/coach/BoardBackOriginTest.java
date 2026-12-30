package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.os.Bundle;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** The Board's back link names and returns to the tab the visit started from, also after recreate. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardBackOriginTest {
    private static ActivityController<MainActivity> start() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(controller.get());
        return controller;
    }

    private static View back(MainActivity a, String label) {
        return HubSmokeSupport.descButton(a.body, label);
    }

    @Test public void fromCreateTheBackLinkSaysCreateAndReturnsThere() {
        MainActivity a = start().get();
        a.showPage("create");
        a.showPage("board");
        assertNull("no Analyse link when the visit came from Create", back(a, "Back to Analyse"));
        View b = HubSmokeSupport.nonNull("back to Create", back(a, "Back to Create"));
        b.performClick();
        assertEquals("create", a.page);
    }

    @Test public void fromAnalyseTheBackLinkSaysAnalyseAndReturnsThere() {
        MainActivity a = start().get();
        a.showPage("study");
        a.showPage("board");
        assertNull(back(a, "Back to Create"));
        HubSmokeSupport.nonNull("back to Analyse", back(a, "Back to Analyse")).performClick();
        assertEquals("study", a.page);
    }

    @Test public void theOriginSurvivesRecreateOnTheBoard() {
        ActivityController<MainActivity> c = start();
        c.get().showPage("study");
        c.get().showPage("board");
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        MainActivity b = Robolectric.buildActivity(MainActivity.class).create(out).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(b);
        assertEquals("boardpro", b.page);
        assertNotNull("still goes back to Analyse after recreate", back(b, "Back to Analyse"));
        assertNull(back(b, "Back to Create"));
    }

    @Test public void aCreateOriginSurvivesRecreateOnTheBoard() {
        ActivityController<MainActivity> c = start();
        c.get().showPage("create");
        c.get().showPage("board");
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        MainActivity b = Robolectric.buildActivity(MainActivity.class).create(out).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(b);
        assertEquals("boardpro", b.page);
        assertNotNull("still goes back to Create after recreate", back(b, "Back to Create"));
        assertNull(back(b, "Back to Analyse"));
    }
}
