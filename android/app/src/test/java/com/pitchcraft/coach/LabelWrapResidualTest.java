package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Label-wrap residuals: score-bug team names, the Analyse journey
 * current-step label and the DataDepth honesty meta wrap whole at
 * 320dp instead of ellipsizing mid-word on one line.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w320dp-h640dp")
public class LabelWrapResidualTest {

    private static void assertWrapsWhole(TextView t, int maxLines) {
        assertEquals(maxLines, t.getMaxLines());
        assertNull("no ellipsize", t.getEllipsize());
        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(t.getContext(), 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        t.measure(w, h);
        t.layout(0, 0, t.getMeasuredWidth(), t.getMeasuredHeight());
        assertNotNull(t.getLayout());
        int last = t.getLayout().getLineCount() - 1;
        assertEquals("every glyph laid out", t.getText().length(),
                t.getLayout().getLineEnd(last));
    }

    @Test
    public void scoreBugTeamNamesWrapWholeAt320() {
        MainActivity a = HubSmokeSupport.boot();
        LinearLayout bug = PremiumUi.scoreBug(a,
                "BORUSSIA MOENCHENGLADBACH", "2 - 1",
                "EINTRACHT FRANKFURT AM MAIN", "82'");
        LinearLayout row = (LinearLayout) bug.getChildAt(0);
        TextView left = (TextView) row.getChildAt(0);
        TextView right = (TextView) row.getChildAt(2);
        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(a, 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        bug.measure(w, h);
        bug.layout(0, 0, bug.getMeasuredWidth(), bug.getMeasuredHeight());
        for (TextView label : new TextView[]{left, right}) {
            assertEquals(2, label.getMaxLines());
            assertNull(label.getEllipsize());
            assertNotNull(label.getLayout());
            int last = label.getLayout().getLineCount() - 1;
            assertEquals("every glyph laid out", label.getText().length(),
                    label.getLayout().getLineEnd(last));
        }
        assertTrue(left.getLayout().getLineCount() > 1);
    }

    @Test
    public void journeyCurrentStepLabelWrapsWhole() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        View strip = a.body.findViewWithTag("analyse-journey-strip");
        assertNotNull(strip);
        boolean sawVisible = false;
        for (int i = 0; i < AnalyseJourney.STEP_RES.length; i++) {
            ViewGroup node = (ViewGroup) a.body.findViewWithTag(
                    "analyse-journey-step-" + i);
            assertNotNull(node);
            TextView label = (TextView) node.getChildAt(1);
            // No line cap by design: XL font grows the strip, never
            // clips the current-step name (AnalyseHomeWrapTest).
            assertEquals(Integer.MAX_VALUE, label.getMaxLines());
            assertNull(label.getEllipsize());
            if (label.getVisibility() == View.VISIBLE) sawVisible = true;
        }
        assertTrue("current step named", sawVisible);
    }

    @Test
    public void dataDepthHonestyMetaWrapsWhole() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("datadepth");
        ShadowLooper.idleMainLooper();
        // First item card in the first section carries the honesty meta.
        TextView meta = findMeta(a.body);
        assertNotNull("honesty meta", meta);
        assertWrapsWhole(meta, 3);
        assertTrue(meta.getLayout().getLineCount() > 1);
    }

    private static TextView findMeta(View v) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.length() > 60
                    && ((TextView) v).getMaxLines() == 3
                    && ((TextView) v).getEllipsize() == null) {
                return (TextView) v;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView hit = findMeta(g.getChildAt(i));
                if (hit != null) return hit;
            }
        }
        return null;
    }
}
