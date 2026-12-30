package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.provider.Settings;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** Owner decision, 16 Dec 2026: the system animation scale of 0 no longer switches motion off. */
@RunWith(RobolectricTestRunner.class)
public class ReducedMotionIgnoredTest {
    @Test
    public void zeroAnimatorScaleIsNotReducedMotion() {
        Activity a = Robolectric.buildActivity(Activity.class).create().get();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 0f);
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.TRANSITION_ANIMATION_SCALE, 0f);
        assertFalse(TrequoTheme.reduceMotion(a));
        assertFalse(TrequoTokens.reduceMotion(a));
    }

    @Test
    public void punctuationStillAnimatesUnderZeroScale() {
        Activity a = Robolectric.buildActivity(Activity.class).create().get();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 0f);
        TextView v = new TextView(a);
        TrequoA11y.punctuate(v, TrequoA11y.Moment.REVEAL, "Right.");
        assertTrue(TrequoA11y.shouldAnimate(false));
    }
}
