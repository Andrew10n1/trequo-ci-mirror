package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.res.Configuration;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Study UI polish (4 Dec 2026): the timeline's font-scale factor is bounded.
 * AnalysisTimelineView.scaleOf() floors at 1.0 and caps at 1.3, so the
 * 120dp axis band and its minute labels never balloon at huge system font
 * sizes — the same cap StudyTimelineView applies to its own labels.
 * Written, not run (no Java/Android toolchain on this VM).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyUiPolishTest {

    private static Context withFontScale(float scale) {
        Context base = RuntimeEnvironment.getApplication();
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.fontScale = scale;
        return base.createConfigurationContext(cfg);
    }

    @Test
    public void scaleOfFloorsAtOne() {
        assertEquals(1.0f, AnalysisTimelineView.scaleOf(withFontScale(0.8f)), 0.001f);
    }

    @Test
    public void scaleOfPassesThroughNormalSizes() {
        assertEquals(1.15f, AnalysisTimelineView.scaleOf(withFontScale(1.15f)), 0.001f);
    }

    @Test
    public void scaleOfCapsAtOnePointThree() {
        assertEquals(1.3f, AnalysisTimelineView.scaleOf(withFontScale(2.0f)), 0.001f);
    }
}
