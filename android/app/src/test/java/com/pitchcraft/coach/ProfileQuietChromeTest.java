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
 * Profile below-fold premium restraint (nonstop 18:59 lane A): section
 * labels authored in ProfileHub are quiet sentence case in muted
 * lavender — gold stays with the one key value, not every header.
 * Folded sections still build, so their labels are in the tree.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class ProfileQuietChromeTest {
    @Test public void profileBelowFoldPlatesAreSentenceCaseHeadlines() {
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, ProfileHubArt.labelInk());

        Set<String> kinds = new HashSet<>();
        for (String kind : new String[]{"practice", "cycle", "plan", "review", "clip", "other"}) {
            String label = ProfileHub.proofKindLabel(kind);
            kinds.add(label);
            assertFalse("proof kind not shouted caps: " + label,
                    label.equals(label.toUpperCase(java.util.Locale.ROOT)));
        }
        boolean kindsOk = kinds.contains("Bewertete Praxis")
                && kinds.contains("Spielanalyse") && kinds.contains("Beleg");
        assertTrue("proof kinds sentence case", kindsOk);

        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Profile");
        assertEquals("profile", a.page);
        Set<String> quiet = new HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            String text = t.getText() == null ? "" : t.getText().toString();
            assertFalse("no shouted profile chrome: " + text,
                    text.equals("YOUR FILE") || text.equals("LICENCE PATHWAY")
                            || text.equals("EVIDENCE SO FAR") || text.equals("SIX DOMAINS")
                            || text.equals("MASTERY LANDSCAPE")
                            || text.startsWith("SKILLGATE LADDER")
                            || text.startsWith("RADIUS = JUDGED"));
            // Profile3: deep rooms are exhibit plates -- the title
            // is a headline in sentence case (never shouted caps,
            // never gold), the plate numeral beside it is the
            // quiet muted label. The 54sp hero display also reads
            // "Your file"; plate titles are tagged, hero is not.
            boolean plateTitle = "profile-deep-plate-title".equals(t.getTag())
                    || text.equals("Mastery landscape");
            if (plateTitle && (text.equals("Your file") || text.equals("Licence pathway")
                    || text.equals("Evidence so far") || text.equals("Evidence by track")
                    || text.equals("Mastery landscape")
                    || text.startsWith("SkillGate ladder"))) {
                quiet.add(text);
                assertFalse("plate title not all-caps: " + text, t.isAllCaps());
                assertEquals("plate title untracked: " + text, 0f, t.getLetterSpacing(), 0.001f);
                assertEquals("plate title headline ink, not gold: " + text,
                        TrequoTheme.TEXT, t.getCurrentTextColor());
            }
            if ("profile-deep-plate-numeral".equals(t.getTag())) {
                assertEquals("plate numeral quiet ink", PremiumUi.LABEL_MUTED_LAVENDER,
                        t.getCurrentTextColor());
            }
            if (text.equals("Mission map")) quiet.add(text);
            if (text.startsWith("Radius = judged level")) quiet.add("radar caption");
        }
        boolean quietOk = quiet.contains("Your file")
                && quiet.contains("Licence pathway") && quiet.contains("Evidence so far")
                && quiet.contains("Evidence by track") && quiet.contains("Mastery landscape")
                && quiet.contains("Mission map") && quiet.contains("radar caption");
        assertTrue("quiet headers present: " + quiet, quietOk);
        assertTrue("skillgate header present", quiet.stream()
                .anyMatch(s -> s.startsWith("SkillGate ladder")));
    }
}
