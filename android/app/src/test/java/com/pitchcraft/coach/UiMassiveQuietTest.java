package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Massive UI/UX slice (owner-approved tarball execution, 2026-12-26):
 * Profile hero ground is the dark violet world ground (not the old
 * paper lavender slab), label tracking tokens are untracked
 * sentence-case, and Coach K sections are hairline rows.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class UiMassiveQuietTest {
    @Test public void trackingTokensAreUntracked() {
        assertEquals(0f, PremiumUi.LABEL_TRACKING, 0.001f);
        assertEquals(0f, CraftGate.TYPE_LABEL_TRACKING, 0.001f);
        assertEquals(0f, TrequoTokens.MONO_KICKER_TRACKING, 0.001f);
    }

    @Test public void profileHeroGroundIsDarkVioletNotPaper() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Profile");
        assertEquals("profile", a.page);
        boolean darkHero = false;
        boolean lavenderSlab = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v.getBackground() instanceof ColorDrawable) {
                int c = ((ColorDrawable) v.getBackground()).getColor();
                if (c == TrequoWorld.PROFILE.bg) darkHero = true;
                if (c == TrequoWorld.PROFILE.fg && v.getHeight() > 200) lavenderSlab = true;
            }
            if (v instanceof TextView) {
                String text = String.valueOf(((TextView) v).getText());
                assertTrue("no shouted profile tag: " + text,
                        !text.equals("MEASURED") && !text.equals("NOT YET"));
            }
        }
        assertTrue("profile dark hero ground present", darkHero);
        assertTrue("no lavender paper slab", !lavenderSlab);
    }

    @Test public void lessonReaderLabelsAreQuiet() {
        // Lesson/quiz labels: sentence case, untracked, never the old
        // tracked-caps eyebrow (20/20 type grammar).
        Intent i = new Intent(
                androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                EditorialReaderActivity.class)
                .putExtra(EditorialReaderActivity.EXTRA_LESSON, "l4-27");
        EditorialReaderActivity a = Robolectric
                .buildActivity(EditorialReaderActivity.class, i)
                .create().start().resume().visible().get();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        int quiet = 0;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if (!(v instanceof TextView) || v instanceof android.widget.EditText) continue;
            TextView t = (TextView) v;
            String text = String.valueOf(t.getText());
            assertTrue("no shouted lesson label: " + text,
                    !text.startsWith("CHECK YOURSELF")
                            && !text.startsWith("TEACH IT BACK")
                            && !text.equals("LESSON")
                            && !text.startsWith("THE OUTCOME")
                            && !text.startsWith("WHY IT MATTERS")
                            && !text.startsWith("COACHING CUES"));
            if (text.startsWith("Check yourself")
                    || text.equals("Teach it back")) {
                quiet++;
                assertEquals("untracked: " + text,
                        0f, t.getLetterSpacing(), 0.001f);
            }
        }
        assertTrue("quiet lesson labels present", quiet > 0);
    }

    @Test public void coachSectionsAreHairlineRows() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("coach");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        int sections = 0;
        int rules = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("coach-section".equals(v.getTag())) {
                sections++;
                assertTrue("section row has no card fill", v.getBackground() == null);
            }
            if ("coach-section-rule".equals(v.getTag())) rules++;
        }
        assertTrue("coach sections present", sections > 0);
        assertEquals("one hairline per section", sections, rules);
    }

    @Test public void debriefSectionLabelsAreQuiet() {
        // Match-sim debrief heads: hairline + mono sentence-case label,
        // untracked — never the old shouted caps eyebrow.
        android.content.Context c =
                androidx.test.core.app.ApplicationProvider.getApplicationContext();
        View head = MatchSimulatorDebriefView.quietSectionHead(c, "DECISION QUALITY");
        int rules = 0;
        int labels = 0;
        for (View v : HubSmokeSupport.all(head)) {
            if ("debrief-section-rule".equals(v.getTag())) rules++;
            if (v instanceof TextView) {
                labels++;
                TextView t = (TextView) v;
                assertEquals("Decision quality", String.valueOf(t.getText()));
                assertEquals(0f, t.getLetterSpacing(), 0.001f);
            }
        }
        assertEquals("one hairline above the label", 1, rules);
        assertEquals("one quiet label", 1, labels);
    }
}
