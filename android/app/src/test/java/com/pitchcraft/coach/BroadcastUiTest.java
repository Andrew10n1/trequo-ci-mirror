package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R3 broadcast bars: drawing fraction is clamped, exact labels are untouched. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BroadcastUiTest {
    @Test public void fractionClampsAndRejectsBadMax() {
        assertEquals(0.5, BroadcastUi.fraction(5, 10), 0.0001);
        assertEquals(1.0, BroadcastUi.fraction(12, 10), 0.0001);
        assertEquals(0.0, BroadcastUi.fraction(-2, 10), 0.0001);
        assertEquals(0.0, BroadcastUi.fraction(5, 0), 0.0001);
        assertEquals(0.0, BroadcastUi.fraction(Double.NaN, 10), 0.0001);
    }
}
