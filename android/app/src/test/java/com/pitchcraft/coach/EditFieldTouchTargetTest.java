package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Create-tab text fields were measured at 43dp by Firebase Test Lab (minimum 48dp). JVM layout check, not a device measurement. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class EditFieldTouchTargetTest {
    private static int measuredHeight(MainActivity a, EditText e) {
        int w = View.MeasureSpec.makeMeasureSpec(PremiumUi.dp(a, 360), View.MeasureSpec.EXACTLY);
        e.measure(w, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return e.getMeasuredHeight();
    }

    @Test public void createFieldsMeetFortyEightDp() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        EditText field = a.edit("Learning objective");
        assertTrue("measured " + measuredHeight(a, field) + "px", measuredHeight(a, field) >= PremiumUi.dp(a, 48));
    }

    @Test public void reviewFieldsMeetFortyEightDp() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        EditText field = ReviewUi.edit(a, "Note", "", 1);
        assertTrue("measured " + measuredHeight(a, field) + "px", measuredHeight(a, field) >= PremiumUi.dp(a, 48));
    }

    @Test public void disclosureToggleMeetsFortyFourDp() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        android.widget.LinearLayout parent = new android.widget.LinearLayout(a);
        a.addDisclosure(parent, "Why this works", "A short explanation.");
        View disclosure = parent.getChildAt(0);
        View heading = ((android.view.ViewGroup) disclosure).getChildAt(0);
        View toggle = ((android.view.ViewGroup) heading).getChildAt(1);
        assertTrue("width " + toggle.getLayoutParams().width + "px", toggle.getLayoutParams().width >= PremiumUi.dp(a, 44));
        assertTrue("minHeight " + toggle.getMinimumHeight() + "px", toggle.getMinimumHeight() >= PremiumUi.dp(a, 44));
    }
}
