package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Measured: at a Pixel 5 width and default font all four Board group tabs show whole, so no tab label is cut at the scroll edge. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
public class BoardTabFitTest {
    @Test public void allFourGroupTabsFitWholeAtDefaultScale() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board"); // F-05: redirects to boardpro, the one board
        assertEquals("boardpro", a.page);
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels * 3;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        // Boardpro group rail is vertical beside the pitch: all four
        // group buttons must sit whole inside the viewport width.
        for (String group : new String[]{"Place tools", "Movement tools", "Defence tools", "Space tools"}) {
            View rail = HubSmokeSupport.nonNull(group, HubSmokeSupport.descButton(a.body, group));
            int[] loc = new int[2];
            rail.getLocationInWindow(loc);
            System.out.println("TABFIT " + group + " left=" + loc[0] + " width=" + rail.getWidth() + " viewport=" + w);
            assertTrue(group + " left " + loc[0], loc[0] >= 0);
            assertTrue(group + " right edge " + (loc[0] + rail.getWidth()) + " of " + w,
                    loc[0] + rail.getWidth() <= w);
        }
    }
}
