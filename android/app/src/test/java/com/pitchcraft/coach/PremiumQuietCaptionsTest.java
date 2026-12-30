package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Shared-kit quiet captions (nonstop 22:59 lane UI): statRow labels and
 * momentum/pitchMount captions are sentence-case and untracked, matching
 * mastheadKicker/EditorialUi.label, so the numeral/graphic carries the
 * surface instead of tracked caps chrome. Mixed-case labels pass through
 * untouched; TalkBack descriptions keep the authored text.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class PremiumQuietCaptionsTest {
    private static List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(texts(g.getChildAt(i)));
        }
        return out;
    }

    private static TextView find(View root, String text) {
        for (TextView t : texts(root)) {
            if (text.contentEquals(t.getText())) return t;
        }
        return null;
    }

    @Test public void statMomentumAndMountCaptionsAreQuiet() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout stats = PremiumUi.statRow(c, new String[][]{
                {"3", "CHAPTERS"}, {"65", "ENDS AT"}, {"1.20", "OUR xG (LOGGED)"}});
        boolean chapters = find(stats, "Chapters") != null;
        boolean endsAt = find(stats, "Ends at") != null;
        boolean xgKept = find(stats, "OUR xG (LOGGED)") != null;
        assertTrue("sentence-case stat labels", chapters && endsAt);
        assertTrue("mixed-case label untouched", xgKept);
        boolean shouted = find(stats, "CHAPTERS") != null || find(stats, "ENDS AT") != null;
        assertFalse("no shouted stat chrome", shouted);
        for (String label : new String[]{"Chapters", "Ends at"}) {
            TextView t = find(stats, label);
            assertFalse("stat label not all-caps: " + label, t.isAllCaps());
            assertEquals("stat label untracked: " + label, 0f, t.getLetterSpacing(), 0.001f);
            assertEquals("stat label muted: " + label,
                    TrequoTheme.TEXT_MUTED, t.getCurrentTextColor());
        }

        LinearLayout momentum = PremiumUi.momentumBar(c, 0.6f, "MASTERY");
        TextView cap = find(momentum, "Mastery");
        assertTrue("sentence-case momentum caption", cap != null);
        assertEquals("momentum caption untracked", 0f, cap.getLetterSpacing(), 0.001f);
        boolean spokenKept = "MASTERY".contentEquals(momentum.getContentDescription());
        assertTrue("momentum TalkBack text preserved", spokenKept);

        LinearLayout mount = PremiumUi.pitchMount(c, new View(c), "THE MOMENT OF CHOICE");
        TextView mountCap = find(mount, "The moment of choice");
        assertTrue("sentence-case mount caption", mountCap != null);
        assertEquals("mount caption untracked", 0f, mountCap.getLetterSpacing(), 0.001f);
        boolean mountShouted = find(mount, "THE MOMENT OF CHOICE") != null;
        assertFalse("no shouted mount chrome", mountShouted);
    }
}
