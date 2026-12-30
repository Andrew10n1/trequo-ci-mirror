package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Learn labels: ring says mastered, chapter label is in words, count and proficiency are separate lines. JVM structure checks; written without compiling. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
public class LearnLabelsTest {
    private static MainActivity learnWithTrackOpen() {
        MainActivity a = HubSmokeSupport.boot();
        a.expandedTrackId = "t12";
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals("learn", a.page);
        return a;
    }

    @Test public void ringSaysMastered() {
        MainActivity a = learnWithTrackOpen();
        // Updated to the redesign: the ring has no visible "beherrscht" caption (19fec325 LearnHub
        // addAcademyHeader: "no 'beherrscht' caption (icon-first)"); the ring says it in its
        // description ("N von M Lektionen auf Meisterniveau").
        View ring = HubSmokeSupport.descStarting(a.body, "0 of ");
        assertTrue(ring != null && HubSmokeSupport.desc(ring).contains("mastery level"));
        assertTrue(HubSmokeSupport.descStarting(a.body, "0 of ") != null);
    }

    @Test public void chapterLabelIsWordsAndCountsAreSeparate() {
        MainActivity a = learnWithTrackOpen();
        boolean chapter = false, together = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof TextView)) continue;
            String t = String.valueOf(((TextView) v).getText());
            if (t.startsWith("CHAPTER ")) chapter = true;
            if (t.contains(" lessons  ·  ") && t.contains("proficient or above")) together = true;
        }
        assertTrue("chapter headers must read CHAPTER n", chapter);
        assertTrue("count and proficiency must not share one line", !together);
        // Updated to the redesign: chapters carry no count lines ("No count lines (icon-first)",
        // 19fec325 LearnHub.java:593); the proficiency count is read out in the track heading's
        // description ("N of M lessons proficient or above.").
        boolean described = false;
        for (View v : HubSmokeSupport.all(a.body)) if (HubSmokeSupport.desc(v).contains("proficient or above")) described = true;
        assertTrue(described);
    }
}
