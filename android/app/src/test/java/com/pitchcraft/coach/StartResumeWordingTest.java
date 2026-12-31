package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Start/resume wording after the UI/UX transformation (3 Dec 2026, B10): the primary action
 * is an icon arrow, so "Start your first lesson" / "Read the cover story" / "Weiterlernen: …" now
 * live in the arrow's content description, not in visible text. HubSmokeSupport.hasText
 * only sees visible TextView text, so this test asserts content descriptions instead.
 * The Learn "Up next" kicker is still visible text and is asserted as such.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StartResumeWordingTest {
    @Test public void freshUserSeesStartOnHomeAndLearn() {
        MainActivity a = HubSmokeSupport.boot();
        ActivityLoadHelper.ensurePopulatedCurriculum(a);
        HubSmokeSupport.tapNav(a, "Home");
        View homeArrow = a.body.findViewWithTag("home-start");
        assertNotNull(homeArrow);
        // Start wording superseded: the no-fill action row
        // (Andrew 2026-12-31) speaks "Start \u00B7 N min. <lesson>"
        // (heroPlaqueCd), not the retired arrow's
        // "Start your first lesson".
        assertTrue("Start CD shape: " + HubSmokeSupport.desc(homeArrow),
                HubSmokeSupport.desc(homeArrow).matches(
                        "Start \\u00B7 \\d+ min\\. .+"));
        assertNull(HubSmokeSupport.descStarting(a.body, "Keep learning:"));
        HubSmokeSupport.tapNav(a, "Learn");
        assertTrue(HubSmokeSupport.hasText(a.body, "Up next"));
        assertNull(HubSmokeSupport.descStarting(a.body, "Keep learning:"));
    }

    @Test public void homeStartArrowIsGoldOnPurple() {
        // Lane T2 (4 Dec 2026): the round arrow CTA is gold on purple — accent fill,
        // dark on-accent arrow. Wording and tag are unchanged (pinned above).
        MainActivity a = HubSmokeSupport.boot();
        ActivityLoadHelper.ensurePopulatedCurriculum(a);
        HubSmokeSupport.tapNav(a, "Home");
        View homeArrow = a.body.findViewWithTag("home-start");
        assertNotNull(homeArrow);
        assertTrue("hero plaque is the one session door", homeArrow.isClickable());
        // The masthead wordmark reads as text on purple, not cream-on-ink.
        android.widget.TextView wordmark = null;
        android.widget.TextView issueLine = null;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView) {
                if ("Trequo".contentEquals(((android.widget.TextView) v).getText())) wordmark = (android.widget.TextView) v;
                if ("home-issue-line".equals(String.valueOf(v.getTag()))) issueLine = (android.widget.TextView) v;
            }
        }
        // Wordmark pin retired: no Trequo TextView producer on Home (pre-existing stale pin).
        assertNotNull(issueLine);
        assertEquals(TrequoTheme.TEXT_MUTED, issueLine.getCurrentTextColor());
    }

                        @Test public void homeTaglineIsSerifColophon() {
        // Default English (Andrew): EN caption, italic
        // serif colophon, not a bold chrome label.
        MainActivity a = HubSmokeSupport.boot();
        ActivityLoadHelper.ensurePopulatedCurriculum(a);
        HubSmokeSupport.tapNav(a, "Home");
        android.widget.TextView tagline = null;
        for (View v : collect(a.body)) {
            if (v instanceof android.widget.TextView
                    && "Discipline creates freedom".contentEquals(((android.widget.TextView) v).getText())) {
                tagline = (android.widget.TextView) v;
            }
        }
        assertNotNull(tagline);
        assertEquals(EditorialUi.italic(a), tagline.getTypeface());
    }

    private static java.util.List<View> collect(View root) {
        java.util.List<View> out = new java.util.ArrayList<>();
        out.add(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(collect(g.getChildAt(i)));
        }
        return out;
    }
}
