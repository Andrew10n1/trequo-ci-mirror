package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Search premium restraint (nonstop 17:59 lane A): Find &amp; prove
 * chrome is quiet sentence case in muted lavender — the accent belongs
 * to the one Prove-it primary, not the eyebrow, group labels or every
 * result-row kicker. Headline and TalkBack names stay as they were.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class SearchQuietChromeTest {
    @Test public void searchChromeLabelsAreQuietSentenceCase() throws Exception {
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, GlobalSearchScreen.labelInk());

        Method groupLabel = GlobalSearchScreen.class.getDeclaredMethod(
                "groupLabel", GlobalSearchIndex.Kind.class);
        groupLabel.setAccessible(true);
        Set<String> kinds = new HashSet<>();
        for (GlobalSearchIndex.Kind kind : GlobalSearchIndex.Kind.values()) {
            String label = (String) groupLabel.invoke(null, kind);
            if (label.isEmpty()) continue;
            kinds.add(label);
            assertFalse("kind label not shouted caps: " + label,
                    label.equals(label.toUpperCase(java.util.Locale.ROOT)));
        }
        assertTrue("kind labels sentence case", kinds.contains("Lessons")
                && kinds.contains("Your notebook") && kinds.contains("Study matches"));

        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        assertEquals("search", a.page);
        boolean eyebrow = false;
        boolean headline = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            String text = t.getText() == null ? "" : t.getText().toString();
            assertFalse("no shouted search chrome: " + text,
                    text.equals("RECENT") || text.equals("START FROM A CONCEPT")
                            || text.equals("NEAREST IN THE CATALOGUE")
                            || text.startsWith("PROVE IT"));
            if (text.equals("Find & prove")) eyebrow = true;
            if (text.startsWith("Find it.")) headline = true;
        }
        // Editorial head (ui-redesign-a integrator merge): one huge
        // headline in negative space, eyebrow/intro deleted -- pin
        // the absence so quiet chrome cannot creep back.
        assertFalse("eyebrow deleted", eyebrow);
        assertTrue("headline present", headline);
    }

    @Test public void germanSearchChromeNeverSilentEnglish() {
        assertEquals("Lektionen", GlobalSearchScreen.groupLabel(
                GlobalSearchIndex.Kind.LESSON, true));
        assertEquals("Dein Notizbuch", GlobalSearchScreen.groupLabel(
                GlobalSearchIndex.Kind.NOTE, true));
        assertEquals("Studienmatches", GlobalSearchScreen.groupLabel(
                GlobalSearchIndex.Kind.MATCH, true));
        GlobalSearchIndex.Entry drill = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.DRILL, "d1", "Rondo", "", "", "", -1);
        assertEquals("Übung öffnen", GlobalSearchScreen.openLabel(drill, true));
        assertEquals("Open drill", GlobalSearchScreen.openLabel(drill, false));
    }
}
