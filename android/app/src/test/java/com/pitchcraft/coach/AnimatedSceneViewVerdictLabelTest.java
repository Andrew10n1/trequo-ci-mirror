package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Churn guard (2026-12-30 exact-head DE+EN lesson frames): the
 *  EN-top / DE-bottom verdict pair must never paint both languages;
 *  only the Settings language draws, in the top verdict slot. Other
 *  label layouts stay untouched. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnimatedSceneViewVerdictLabelTest {
    private static JSONArray pair() throws Exception {
        return new JSONArray("[{\"type\":\"player\",\"at\":[20,30]},"
                + "{\"type\":\"label\",\"at\":[50,3],\"text\":\"Pressing is team behaviour\"},"
                + "{\"type\":\"label\",\"at\":[50,57],\"text\":\"Pressing ist Teamverhalten\"}]");
    }

    @Test public void englishDrawsTopSkipsGerman() throws Exception {
        assertArrayEquals(new int[]{1, 2, 1}, AnimatedSceneView.verdictPair(pair(), false));
    }

    @Test public void germanDrawsBottomInTopSlotSkipsEnglish() throws Exception {
        assertArrayEquals(new int[]{2, 1, 1}, AnimatedSceneView.verdictPair(pair(), true));
    }

    @Test public void singleAndMidPitchLabelsUntouched() throws Exception {
        assertNull(AnimatedSceneView.verdictPair(new JSONArray(
                "[{\"type\":\"label\",\"at\":[50,3],\"text\":\"Only\"}]"), true));
        assertNull(AnimatedSceneView.verdictPair(new JSONArray(
                "[{\"type\":\"label\",\"at\":[30,30],\"text\":\"A\"},"
                + "{\"type\":\"label\",\"at\":[70,30],\"text\":\"B\"}]"), false));
        assertNull(AnimatedSceneView.verdictPair(new JSONArray(
                "[{\"type\":\"label\",\"at\":[50,3],\"text\":\"A\"},"
                + "{\"type\":\"label\",\"at\":[50,57],\"text\":\"B\"},"
                + "{\"type\":\"label\",\"at\":[50,30],\"text\":\"C\"}]"), true));
    }
}
