package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lane B (video-ui 2026-12-22): sibling routes are one orbit-pill row, not
 * stacked full-width menu buttons. Pins the pill contract: short visible
 * title on one line, full former label as content description, 48dp touch
 * height, focusable/clickable, destination unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneBRoutePillsTest {

    private static List<TextView> pills(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                out.addAll(pills(group.getChildAt(i)));
            }
        }
        return out;
    }

    @Test public void pillsKeepShortTitleFullSpokenLabelAndDestination() {
        Context c = RuntimeEnvironment.getApplication();
        AtomicInteger taps = new AtomicInteger();
        View strip = RoutePills.strip(c,
                new String[]{"Half-time call", "Game lab"},
                new String[]{"Half-time call — five minutes, one real match",
                        "Game lab — play a decision"},
                new Runnable[]{taps::incrementAndGet, taps::incrementAndGet});
        List<TextView> pills = pills(strip);
        assertEquals(2, pills.size());
        float density = c.getResources().getDisplayMetrics().density;
        for (TextView pill : pills) {
            assertTrue(pill.getMinHeight() >= Math.round(48 * density));
            assertTrue(pill.isClickable());
            assertTrue(pill.isFocusable());
            assertEquals(1, pill.getMaxLines());
        }
        assertEquals("Half-time call", pills.get(0).getText().toString());
        assertEquals("Half-time call — five minutes, one real match",
                pills.get(0).getContentDescription().toString());
        pills.get(1).performClick();
        assertEquals(1, taps.get());
    }

    @Test public void mismatchedArraysAreRejected() {
        Context c = RuntimeEnvironment.getApplication();
        try {
            RoutePills.strip(c, new String[]{"Only"},
                    new String[]{"Only"}, new Runnable[0]);
            fail("mismatched arrays must throw");
        } catch (IllegalArgumentException expected) {
            // programming error, not user input
        }
    }
}
