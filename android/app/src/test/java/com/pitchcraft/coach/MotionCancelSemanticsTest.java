package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.app.Activity;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Cancel must not read as finish: ValueAnimator.cancel() fires end too. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MotionCancelSemanticsTest {
    private Activity activity;

    @Before public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        Settings.Global.putFloat(activity.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
    }

    @Test public void maskCancelAndRetargetDoNotFireDone() {
        MaskRevealView mask = new MaskRevealView(activity);
        mask.setFraction(0f);
        boolean[] first = {false};
        boolean[] second = {false};
        mask.animateTo(1f, 10000, () -> first[0] = true);
        mask.animateTo(0f, 10000, () -> second[0] = true);
        assertFalse("retarget fired first done", first[0]);
        mask.cancel();
        assertFalse(first[0]);
        assertFalse("cancel fired done", second[0]);
    }

    @Test public void sharedReverseDoesNotFireNewDoneSynchronously() {
        SharedElementHost host = new SharedElementHost(activity);
        host.begin((android.graphics.Bitmap) null, new Rect(0, 0, 100, 100));
        boolean[] expandDone = {false};
        boolean[] reverseDone = {false};
        host.animateTo(new Rect(0, 0, 400, 400), 10000, () -> expandDone[0] = true);
        host.reverse(10000, () -> reverseDone[0] = true);
        assertFalse(expandDone[0]);
        assertFalse("rapid Back fired reverse done at start", reverseDone[0]);
        host.cancel();
        assertFalse(reverseDone[0]);
        host.finish();
        assertFalse(reverseDone[0]);
    }

    @Test public void cameraPushCancelDoesNotSnapOrFireData() {
        View photo = new View(activity);
        boolean[] data = {false};
        HeroState.startCameraPush(photo, 0.5f, 0.5f, () -> data[0] = true, null);
        HeroState.cancelCameraPush(photo);
        assertFalse("cancelled push fired data phase", data[0]);
        assertEquals(HeroState.PUSH_FROM, photo.getScaleX(), 0.001f);
    }
}
