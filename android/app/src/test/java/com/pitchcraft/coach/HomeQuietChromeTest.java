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
 * Home environment doors premium restraint (nonstop 21:59 lane UI): the
 * photo door and the two slim doors carry sentence-case labels in muted
 * lavender, untracked; gold belongs to the Coach K slim rule alone, not
 * the photo label or motif. TalkBack names stay title + subtitle.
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
            boolean shouted = text.equals("TAKTIKTAFEL")
                    || text.equals("GESTALTEN / PRINZIPIEN") || text.equals("COACH K");
            assertFalse("no shouted Home door chrome: " + text, shouted);
            boolean doorLabel = text.equals("Taktiktafel")
                    || text.equals("Gestalten / Prinzipien")
                    || (text.equals("Coach K")
                            && t.getCurrentTextColor() == PremiumUi.LABEL_MUTED_LAVENDER);
            if (doorLabel) {
                quiet.add(text);
                assertFalse("door label not all-caps: " + text, t.isAllCaps());
                assertEquals("door label untracked: " + text, 0f, t.getLetterSpacing(), 0.001f);
                assertEquals("door label quiet ink: " + text,
                        PremiumUi.LABEL_MUTED_LAVENDER, t.getCurrentTextColor());
            }
        }
        boolean doorsOk = doors.contains("env-treatment:spatial")
                && doors.contains("env-treatment:workshop")
                && doors.contains("env-treatment:intelligence");
        assertTrue("three Home doors present: " + doors, doorsOk);
        boolean quietOk = quiet.contains("Taktiktafel")
                && quiet.contains("Gestalten / Prinzipien") && quiet.contains("Coach K");
        assertTrue("quiet Home labels present: " + quiet, quietOk);
        boolean spokenOk = spoken.contains("Tactical Board. Eine Spielsituation aufzeichnen")
                && spoken.contains("Game Model. Define how your team plays")
                && spoken.contains("Coach K. Put your next decision to the test");
        assertTrue("TalkBack names preserved: " + spoken, spokenOk);
    }
}
