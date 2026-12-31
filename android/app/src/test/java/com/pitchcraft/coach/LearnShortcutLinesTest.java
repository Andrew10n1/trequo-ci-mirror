package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Home journey card. JVM/Robolectric structure checks only; written without compiling.
 * 4 Dec 2026: the two Learn shortcut rows this file used to assert were removed in the
 * ui-ux-transformation redesign (LearnTrackArt.addShortcutLines is dead, no caller), so that
 * test is deleted, not weakened — it asserted a design that no longer exists. The home kicker
 * ("YOUR CURRENT DEVELOPMENT FOCUS") and the "home-progress-line" tag went with the same
 * redesign: mastery progress now lives in the home journey card's feedback node, so the kicker test
 * (homeKickerIsShortAndProgressKeepsItsMeaning) is retired — it asserted a design that no longer exists;
 * its mastery assertion is carried by homeJourneyCarriesMasteryLine. The shortcut-row test is adapted
 * (not weakened) to the rows Learn still has: feed and Substitution Lab.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
public class LearnShortcutLinesTest {
    @Test public void homeJourneyCarriesMasteryLine() {
        MainActivity a = HubSmokeSupport.boot();
        // The governing Home reference opens with the journey card, not a second system identity.
        boolean journeyFound = false;
        boolean masteryFound = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("home-next-step".equals(v.getTag())) journeyFound = true;
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().contains("lessons mastered")) masteryFound = true;
        }
        assertTrue("home must show the journey card", journeyFound);
        assertTrue("journey card must carry the mastered-lessons line", masteryFound);
    }

    @Test public void learnKeepsItsShortcutsAtLeast48dpAndTheirActions() {
        // Adapted to the redesign: Decision Trainer is now a primary nav tab and Match Lab lives under
        // Study, so Learn keeps the feed, Substitution Lab and the half-time team-talk trainer rows
        // (all three keep working).
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals("learn", a.page);
        List<View> rows = new ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) if (LearnTrackArt.SHORTCUT_TAG.equals(v.getTag())) rows.add(v);
        // Nine rows: W1 licence/tactical/artefacts/glossary, the touchline,
        // the Train line, and the three trainers in a group that starts hidden.
        assertEquals(9, rows.size());
        int min = Math.round(48 * a.getResources().getDisplayMetrics().density);
        for (View r : rows) {
            assertTrue(r.isClickable());
            assertTrue("row minimum height " + r.getMinimumHeight(), r.getMinimumHeight() >= min);
        }
        int[] w1 = {R.string.w1_licence_entry, R.string.w1_tactical_entry,
                R.string.w1_artefacts_entry, R.string.w1_glossary_entry};
        for (int i = 0; i < w1.length; i++)
            assertTrue(String.valueOf(rows.get(i).getContentDescription())
                    .startsWith(a.getString(w1[i])));
        assertTrue(String.valueOf(rows.get(4).getContentDescription()).startsWith("Coach's touchline"));
        assertTrue(String.valueOf(rows.get(5).getContentDescription()).startsWith("Train"));
        assertTrue(String.valueOf(rows.get(6).getContentDescription()).startsWith("Substitution Lab"));
        assertTrue(String.valueOf(rows.get(7).getContentDescription()).startsWith("Masterclasses"));
        assertTrue(String.valueOf(rows.get(8).getContentDescription())
                .startsWith(a.getString(R.string.teamtalk_entry_title)));
        View group = a.body.findViewWithTag("learn.train-group");
        assertNotNull(group);
        assertEquals(View.GONE, group.getVisibility());
        rows.get(5).performClick(); // Train opens the group in place
        assertEquals(View.VISIBLE, group.getVisibility());
        rows.get(6).performClick();
        assertEquals("substitution", a.page);
        a.showPage("learn");
        rows.clear();
        for (View v : HubSmokeSupport.all(a.body)) if (LearnTrackArt.SHORTCUT_TAG.equals(v.getTag())) rows.add(v);
        rows.get(4).performClick();
        assertEquals("feed", a.page);
    }
}
