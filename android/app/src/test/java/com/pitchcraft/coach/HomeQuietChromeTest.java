package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Home environment doors (redesign16): the three degraded
 * doors are numbered index entries in the exhibit grammar,
 * sentence-case serif titles in title ink, untracked, no
 * tile/photo/slim grammar, words in the frame language.
 * TalkBack names stay title + next step, one stop each.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class HomeQuietChromeTest {
    @Test public void homeDoorsAreQuietSentenceCase() {
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, ExperienceEnvironmentEntry.doorLabelInk());
        assertEquals(0xFFE3C078, PremiumUi.MARK_GOLD);

        MainActivity a = HubSmokeSupport.boot();
        new HomeEnvironmentMap(a, a.home).addEnvironmentMap();
        Set<String> quiet = new HashSet<>();
        Set<String> doors = new HashSet<>();
        Set<String> spoken = new HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if (tag instanceof String && ((String) tag).startsWith("env-treatment:")) {
                doors.add((String) tag);
                CharSequence desc = v.getContentDescription();
                if (desc != null) spoken.add(desc.toString());
                assertTrue("door stays one spoken stop: " + tag, v.isClickable());
            }
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            String text = t.getText() == null ? "" : t.getText().toString();
            boolean shouted = text.equals("TACTICAL BOARD")
                    || text.equals("GAME MODEL") || text.equals("COACH K");
            assertFalse("no shouted Home door chrome: " + text, shouted);
            boolean doorLabel = text.equals("Tactical Board")
                    || text.equals("Game Model")
                    || (text.equals("Coach K")
                            && t.getCurrentTextColor() == HomeExhibit.INK_TITLE);
            if (doorLabel) {
                quiet.add(text);
                assertFalse("door label not all-caps: " + text, t.isAllCaps());
                assertEquals("door label untracked: " + text, 0f, t.getLetterSpacing(), 0.001f);
                assertEquals("door label title ink: " + text,
                        HomeExhibit.INK_TITLE, t.getCurrentTextColor());
            }
        }
        boolean doorsOk = doors.contains("env-treatment:spatial")
                && doors.contains("env-treatment:workshop")
                && doors.contains("env-treatment:intelligence");
        assertTrue("three Home doors present: " + doors, doorsOk);
        boolean quietOk = quiet.contains("Tactical Board")
                && quiet.contains("Game Model") && quiet.contains("Coach K");
        assertTrue("quiet Home labels present: " + quiet, quietOk);
        boolean spokenOk = spoken.contains("Tactical Board. Record a match situation")
                && spoken.contains("Game Model. Define how your team plays")
                && spoken.contains("Coach K. Put your next decision to the test");
        assertTrue("TalkBack names preserved: " + spoken, spokenOk);
    }
}
