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
 * My team premium restraint (nonstop 20:59 lane UI): the four doors are
 * one ruled list with sentence-case labels in muted lavender, untracked;
 * gold belongs to today's decision alone, not every door. The season
 * panel heads are unnumbered and its stat labels sentence case.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class MyTeamQuietChromeTest {
    @Test public void myTeamDoorsAreQuietSentenceCase() {
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, ExperienceEnvironmentEntry.doorLabelInk());
        assertEquals(0xFFE3C078, PremiumUi.MARK_GOLD);

        MainActivity a = HubSmokeSupport.boot();
        a.showPage("players");
        Set<String> quiet = new HashSet<>();
        Set<String> doors = new HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if (tag instanceof String && ((String) tag).startsWith("env-treatment:")) {
                doors.add((String) tag);
            }
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            String text = t.getText() == null ? "" : t.getText().toString();
            boolean shouted = text.equals("MY TEAM · SQUAD") || text.equals("MY TEAM · TAKTIK")
                    || text.equals("MY TEAM · SAISON") || text.equals("MY TEAM · ENTSCHEIDUNG")
                    || text.equals("HEUTE") || text.equals("ROTATION") || text.equals("SPEND")
                    || text.equals("PLAYERS (ALIASES)") || text.equals("OPEN GOALS");
            assertFalse("no shouted My team chrome: " + text, shouted);
            boolean doorLabel = text.equals("My team · Squad") || text.equals("My team · Tactics")
                    || text.equals("My team · Season") || text.equals("My team · Decisions");
            if (doorLabel) {
                quiet.add(text);
                assertFalse("door label not all-caps: " + text, t.isAllCaps());
                assertEquals("door label untracked: " + text, 0f, t.getLetterSpacing(), 0.001f);
                assertEquals("door label quiet ink: " + text,
                        PremiumUi.LABEL_MUTED_LAVENDER, t.getCurrentTextColor());
            }
            if (text.equals("Your season decision") || text.equals("Rest defence")
                    || text.equals("Rotation") || text.equals("Players (aliases)")) {
                quiet.add(text);
            }
        }
        boolean doorsOk = doors.contains("env-treatment:people")
                && doors.contains("env-treatment:tactics")
                && doors.contains("env-treatment:season")
                && doors.contains("env-treatment:decide");
        assertTrue("four doors present: " + doors, doorsOk);
        boolean quietOk = quiet.contains("My team · Squad") && quiet.contains("My team · Tactics")
                && quiet.contains("My team · Season") && quiet.contains("My team · Decisions")
                && quiet.contains("Your season decision") && quiet.contains("Rest defence")
                && quiet.contains("Rotation") && quiet.contains("Players (aliases)");
        assertTrue("quiet labels present: " + quiet, quietOk);
    }
}
