package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Search + MatchLab debrief whole-family exhibit redesign (2026-12-30):
 *  uncertainty plaque visible EN+DE, DE debrief chrome complete, DE search
 *  concepts, plaque geometry. Frames judged same train it lands. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class SearchMatchLabExhibitRedesignTest {

    @Test public void uncertaintyPlaqueCopyEnDe() {
        assertEquals("Verdict withheld \u2014 no scored work yet. "
                        + "Nothing is graded from an empty day.",
                DebriefPlanView.uncertaintyLine(false, 0));
        assertEquals("Urteil zur\u00fcckgehalten \u2014 noch keine bewertete Arbeit. "
                        + "Aus einem leeren Tag wird nichts benotet.",
                DebriefPlanView.uncertaintyLine(true, 0));
        assertEquals("Built on 3 observations. Heuristic, not validated grading "
                        + "\u2014 a prompt, not a measurement.",
                DebriefPlanView.uncertaintyLine(false, 3));
        assertEquals("Auf 3 Beobachtungen gebaut. Heuristik, keine validierte "
                        + "Benotung \u2014 ein Ansto\u00df, keine Messung.",
                DebriefPlanView.uncertaintyLine(true, 3));
        assertEquals("Auf 1 Beobachtung gebaut. Heuristik, keine validierte "
                        + "Benotung \u2014 ein Ansto\u00df, keine Messung.",
                DebriefPlanView.uncertaintyLine(true, 1));
        assertEquals(56, DebriefPlanView.GOLD_HAIRLINE_DP);
        assertTrue(DebriefPlanView.PLAQUE_MIN_DP >= 48);
        assertTrue(GlobalSearchScreen.SUGGESTION_MIN_DP >= 48);
        assertEquals(2, GlobalSearchScreen.SNIPPET_MAX_LINES);
    }

    @Test public void germanConceptsComplete() {
        List<String> concepts = DrillLibraryData.conceptNames();
        assertEquals(12, concepts.size());
        for (String c : concepts) {
            String de = GlobalSearchScreen.conceptLabel(c, true);
            assertFalse("concept still EN in DE: " + c, de.equals(c));
            assertEquals(c, GlobalSearchScreen.conceptLabel(c, false));
        }
        assertEquals("Gemeinsam pressen",
                GlobalSearchScreen.conceptLabel("Pressing together", true));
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

    /** Exact rendered-text membership (behaviour, not substring pins). */
    private static boolean hasExact(List<String> texts, String expected) {
        for (String t : texts) if (t.equals(expected)) return true;
        return false;
    }

    private static boolean hasUncertaintyLine(List<String> texts, boolean german) {
        for (String t : texts) {
            if (t.equals(DebriefPlanView.uncertaintyLine(german, 0))) return true;
            if (!german && t.matches("Built on [0-9]+ observations?\\. Heuristic, "
                    + "not validated grading .*")) return true;
            if (german && t.matches("Auf [0-9]+ Beobachtungen? gebaut\\. Heuristik, "
                    + "keine validierte Benotung .*")) return true;
        }
        return false;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test public void debriefUncertaintyPlaqueEn() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("debrief");
        ShadowLooper.idleMainLooper();
        assertNotNull("uncertainty plaque", a.body.findViewWithTag("debrief-uncertainty-plaque"));
        List<String> texts = visibleTexts(a);
        assertTrue(texts.toString(), hasUncertaintyLine(texts, false));
        assertFalse("no DE chrome in EN debrief: " + texts, hasExact(texts, "Passt"));
        assertFalse(hasExact(texts, "Zur heutigen Einheit"));
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void debriefUncertaintyPlaqueDe() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("debrief");
        ShadowLooper.idleMainLooper();
        assertNotNull("uncertainty plaque de", a.body.findViewWithTag("debrief-uncertainty-plaque"));
        List<String> texts = visibleTexts(a);
        assertTrue(texts.toString(), hasUncertaintyLine(texts, true));
        assertFalse("no EN headline in DE debrief: " + texts,
                hasExact(texts, "Nothing to report yet."));
        assertFalse(hasExact(texts, "The plan, weighed"));
    }
}
