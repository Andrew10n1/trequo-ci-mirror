package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Cross-match trends, small-n rule (P3-14): one match is a single dot, two
 * matches are two dots and never a line, and the first-to-last change is
 * arithmetic, not a forecast. Robolectric because TrendPoint lives in
 * MatchHistoryStore, whose state is org.json.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrendReadingTest {

    private static List<MatchHistoryStore.TrendPoint> points(double... values) {
        List<MatchHistoryStore.TrendPoint> out = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            out.add(new MatchHistoryStore.TrendPoint(1000L * (i + 1), "Opp " + (i + 1), values[i]));
        }
        return out;
    }

    @Test public void kindsFollowTheSmallNRule() {
        assertEquals(TrendReading.EMPTY, TrendReading.kind(null));
        assertEquals(TrendReading.EMPTY, TrendReading.kind(points()));
        assertEquals(TrendReading.ONE, TrendReading.kind(points(1.2)));
        assertEquals(TrendReading.TWO, TrendReading.kind(points(1.2, 0.8)));
        assertEquals(TrendReading.MANY, TrendReading.kind(points(1.2, 0.8, 2.0)));
    }

    @Test public void changeIsLastMinusFirstAndNeedsTwoPoints() {
        assertTrue(Double.isNaN(TrendReading.change(null)));
        assertTrue(Double.isNaN(TrendReading.change(points(1.2))));
        assertEquals(-0.4, TrendReading.change(points(1.2, 0.8)), 0.001);
        assertEquals(0.8, TrendReading.change(points(1.2, 0.8, 2.0)), 0.001);
    }

    @Test public void changeFormatsSignedAndNaNReadsAsDash() {
        assertEquals("+0.40", TrendReading.formatChange(0.4));
        assertEquals("-1.00", TrendReading.formatChange(-1.0));
        assertEquals("±0.00", TrendReading.formatChange(0.0));
        assertEquals("—", TrendReading.formatChange(Double.NaN));
    }

    @Test public void valuesFormatWholeWhenWhole() {
        assertEquals("2", TrendReading.formatValue(2.0));
        assertEquals("0", TrendReading.formatValue(0.0));
        assertEquals("1.25", TrendReading.formatValue(1.25));
        assertEquals("0.40", TrendReading.formatValue(0.4));
    }
}
