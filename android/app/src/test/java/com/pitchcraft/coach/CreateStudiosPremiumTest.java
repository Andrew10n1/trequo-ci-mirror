package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Create below-the-fold premium restraint: quiet mono sentence-case
 * labels, accent spent on state/numeral only, never on label ink.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CreateStudiosPremiumTest {

    private static List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) out.addAll(texts(group.getChildAt(i)));
        }
        return out;
    }

    @Test
    public void labelIsQuietMonoSentenceCaseAsAuthored() {
        Context c = RuntimeEnvironment.getApplication();
        TextView label = CreateStudiosUi.label(c, "Spielform wählen", TrequoTheme.TEXT_MUTED);
        assertEquals("Spielform wählen", label.getText().toString());
        assertEquals(0f, label.getLetterSpacing(), 0f);
        assertEquals(TrequoTheme.TEXT_MUTED, label.getCurrentTextColor());
        assertNotEquals(PremiumUi.GOLD, label.getCurrentTextColor());
        // Iteration 6: no line cap -- long DE labels wrap whole.
        assertTrue(label.getMaxLines() > 2);
        assertNull(label.getEllipsize());
    }

    @Test
    public void drillCardSpendsNoAccent() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout card = CreateStudiosUi.drillCard(c, 1, "Defending",
                "Pressing Zones 6v6", "Intermediate · 14 min · 12 players",
                "It trains the team to press together and pick the trigger.",
                "Zones make the trigger visible.");
        int accentTexts = 0;
        for (TextView t : texts(card)) {
            if (t.getCurrentTextColor() == PremiumUi.GOLD) {
                accentTexts++;
            }
            assertEquals(0f, t.getLetterSpacing(), 0f);
        }
        assertEquals(0, accentTexts);
    }

    @Test
    public void drawerTitleIsQuietAndRouteCaptionSentenceCase() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout drawer = CreateStudiosUi.proseDrawer(c, new HashSet<>(), "why",
                "Why this door", "One line", false,
                java.util.Collections.singletonList("Full text stays here."));
        boolean sawTitle = false;
        for (TextView t : texts(drawer)) {
            if ("Why this door".equals(t.getText().toString())) {
                sawTitle = true;
                assertEquals(TrequoTheme.TEXT, t.getCurrentTextColor());
                assertEquals(0f, t.getLetterSpacing(), 0f);
            }
        }
        assertTrue(sawTitle);
        assertEquals("No chapters yet", CreateStudiosUi.routeCaption(0, 0));
        assertEquals("6 chapters · 90 minutes", CreateStudiosUi.routeCaption(6, 90));
    }
}
