package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Entering a new page posts a scroll-to-top so a fresh screen never opens mid-content on a device. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PageScrollResetTest {
    @Test public void newPagePostsScrollToTop() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        assertEquals("home", a.page);
        a.showPage("learn");
        assertEquals("learn", a.page);
        a.showPage("create");
        assertEquals("create", a.page);
        assertEquals("scroll reset on entry", 0, a.pageScroll.getScrollY());
    }
}
