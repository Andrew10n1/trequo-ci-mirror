package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** R1 rework: text budget components collapse, rail/journey graphics build. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumStageTest {

    @Test
    public void expandableStartsCollapsedAndToggles() {
        LinearLayout box = PremiumStage.expandable(
                RuntimeEnvironment.getApplication(), "Why", "full reasoning", "tag-why");
        assertEquals(2, box.getChildCount());
        assertEquals(View.GONE, box.getChildAt(1).getVisibility());
        box.getChildAt(0).performClick();
        assertEquals(View.VISIBLE, box.getChildAt(1).getVisibility());
        box.getChildAt(0).performClick();
        assertEquals(View.GONE, box.getChildAt(1).getVisibility());
    }

    @Test
    public void phaseRailHasOneCellPerPhase() {
        LinearLayout rail = PremiumStage.phaseRail(RuntimeEnvironment.getApplication(), 5, 2);
        assertEquals(5, rail.getChildCount());
    }

    @Test
    public void journeyPitchMeasuresToGraphicHeight() {
        PremiumStage.JourneyPitchView pitch = new PremiumStage.JourneyPitchView(
                RuntimeEnvironment.getApplication(), 5, 0);
        pitch.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals(1080, pitch.getMeasuredWidth());
        assertTrue(pitch.getMeasuredHeight() > 0);
    }
}
