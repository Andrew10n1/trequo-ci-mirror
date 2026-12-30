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
import org.robolectric.shadows.ShadowLooper;

/**
 * D-Jugend drill cards at 320dp: names (to 54 chars) and aims (to 93)
 * wrap whole in the half-width cells and the featured hero instead of
 * ellipsizing, the hero grows past its 200dp floor, and the minutes /
 * blocked chips stack instead of clipping side by side.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h640dp")
public class DJugendDrillCardWrapTest {

    @Test
    public void drillCardTextWrapsWholeAt320() {
        MainActivity a = HubSmokeSupport.boot();
        DJugendDrillsView.areaFilter = "";
        DJugendDrillsView.query = "";
        DJugendDrillsView.openDrill = "";
        DJugendScreen.tab = "drills";
        a.showPage("djugend");
        ShadowLooper.idleMainLooper();

        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(a, 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        a.body.measure(w, h);
        a.body.layout(0, 0, a.body.getMeasuredWidth(), a.body.getMeasuredHeight());

        int cards = 0;
        int longLabels = 0;
        boolean sawBlockedChipStacked = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().startsWith("Drill ")
                    && cd.toString().contains("ffnen")) {
                cards++;
                if (cards == 1) {
                    // Featured hero: 200dp floor, wrap height so long
                    // name + aim grow it instead of clipping at the top.
                    assertEquals(PremiumUi.dp(a, 200), v.getMinimumHeight());
                    assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT,
                            v.getLayoutParams().height);
                }
                for (View child : HubSmokeSupport.all(v)) {
                    if (!(child instanceof TextView)) continue;
                    TextView t = (TextView) child;
                    String text = t.getText().toString();
                    if (text.equals("nicht im Plan")) {
                        assertTrue(t.getParent() instanceof LinearLayout);
                        assertEquals(LinearLayout.VERTICAL,
                                ((LinearLayout) t.getParent()).getOrientation());
                        sawBlockedChipStacked = true;
                    }
                    if (text.length() < 20) continue;
                    longLabels++;
                    assertNull("no ellipsize: " + text, t.getEllipsize());
                    assertNotNull(t.getLayout());
                    int last = t.getLayout().getLineCount() - 1;
                    assertEquals("every glyph laid out: " + text,
                            text.length(), t.getLayout().getLineEnd(last));
                }
            }
        }
        assertTrue("hero + grid cards rendered", cards > 10);
        assertTrue("long names/aims checked", longLabels > 10);
        assertTrue("blocked chip stacked", sawBlockedChipStacked);
    }
}
