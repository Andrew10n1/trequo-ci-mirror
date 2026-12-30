package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** MatchLab debrief whole-family redesign2 (2026-12-30, base dcbec33b):
 *  judged residuals at MatchLab 8/20 were the EN evidence line inside the
 *  DE debrief, the EVIDENCE/BELEGE label clipped inside the 40dp numeral
 *  column, and boxed Fits/Skip buttons. This pins all three fixes plus the
 *  320XL header-label reserve. Frames judged same train it lands. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class MatchLabDebriefExhibit2Test {

    @Test public void evidenceLineGermanSurface() {
        String enEmpty = "No observations today \u2014 the debrief has nothing "
                + "to base itself on.";
        assertEquals(enEmpty, DebriefPlanView.evidenceLine(false, enEmpty, 0));
        assertEquals("Heute keine Beobachtungen \u2014 die Nachbesprechung "
                        + "hat nichts, worauf sie sich st\u00fctzen k\u00f6nnte.",
                DebriefPlanView.evidenceLine(true, enEmpty, 0));
        assertEquals("Aus 1 Beobachtung von heute gebaut.",
                DebriefPlanView.evidenceLine(true, "Built from 1 observation today.", 1));
        assertEquals("Aus 3 Beobachtungen von heute gebaut.",
                DebriefPlanView.evidenceLine(true, "Built from 3 observations today.", 3));
        assertEquals("", DebriefPlanView.evidenceLine(true, null, 0));
        assertTrue(DebriefPlanView.ACTION_MIN_DP >= 48);
        assertTrue(DebriefPlanView.HEAD_LABEL_RESERVE_DP >= 48);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<String> visibleTexts(MainActivity a) {
        List<View> all = new ArrayList<>();
        collect(a.body, all);
        List<String> texts = new ArrayList<>();
        for (View v : all) {
            if (v.getVisibility() == View.VISIBLE && v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) texts.add(t.toString());
            }
        }
        return texts;
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void germanDebriefHasNoEnglishEvidenceLineAndPlaqueActions() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("debrief");
        ShadowLooper.idleMainLooper();
        List<String> texts = visibleTexts(a);
        for (String t : texts) {
            assertFalse("EN evidence residual in DE debrief: " + t,
                    t.contains("No observations today"));
        }
        assertNotNull("evidence plaque", a.body.findViewWithTag("debrief-evidence-plaque"));
        // Belege (sentence-case label) is full-width single-line, never the clipped column.
        List<View> all = new ArrayList<>();
        collect(a.body, all);
        boolean belegeWhole = false;
        boolean passtPlaque = false;
        for (View v : all) {
            if (v instanceof TextView && "Belege".equals(String.valueOf(((TextView) v).getText()))) {
                belegeWhole = v.getLayoutParams() == null
                        || v.getLayoutParams().width != PremiumUi.dp(a, 40);
            }
            if (v instanceof Button
                    && "Passt".equals(String.valueOf(v.getContentDescription()))) {
                passtPlaque = ((Button) v).getBackground() == null
                        || ((Button) v).getText().toString().endsWith("\u2192");
            }
        }
        assertTrue("Belege single line", belegeWhole);
        assertTrue("Passt is a plaque action row, not a boxed button", passtPlaque);
    }
}
