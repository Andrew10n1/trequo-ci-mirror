package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Full-bleed cinematic layer: letterbox vignette and bleeding arc. */
public class CinematicBleedTest {
    @Test public void vignetteDarkensEdgesOnly() {
        assertEquals(1f, CinematicBleed.vignetteAt(0f), 0.001f);
        assertEquals(1f, CinematicBleed.vignetteAt(1f), 0.001f);
        assertEquals(0f, CinematicBleed.vignetteAt(0.5f), 0.001f);
        assertEquals(0f, CinematicBleed.vignetteAt(0.3f), 0.001f);
        assertEquals(1f, CinematicBleed.vignetteAt(-1f), 0.001f);
        assertEquals(1f, CinematicBleed.vignetteAt(2f), 0.001f);
    }

    @Test public void overPhotoGradeGuaranteesTypeBandContrast() {
        // Combined alpha of grade + HeroState photo scrim at the
        // raised Home kicker (~39%H) and headline top (~43%H) must
        // clear ~0.65, the worst-case-white 4.5:1 floor for the
        // lavender fg over the deep-violet ground.
        for (float at : new float[]{0.39f, 0.43f, 0.55f}) {
            float combined = 1f - (1f - HeroState.scrimAlphaAt(at))
                    * (1f - CinematicBleed.gradeAlphaAt(true, at));
            assertTrue("combined alpha at " + at + " = " + combined,
                    combined >= 0.65f);
        }
        // Subject focal window (~25%H) stays bright: the grade
        // there is lighter than the old 0.45H-trough grade (~0.36).
        assertTrue(CinematicBleed.gradeAlphaAt(true, 0.25f) <= 0.22f);
        // Letterbox edges unchanged; ground grade untouched.
        assertEquals(0.72f, CinematicBleed.gradeAlphaAt(true, 0f), 0.001f);
        assertEquals(0.88f, CinematicBleed.gradeAlphaAt(true, 1f), 0.001f);
        assertEquals(0.55f, CinematicBleed.gradeAlphaAt(false, 0.45f), 0.001f);
        assertEquals(1f, CinematicBleed.gradeAlphaAt(false, 0f), 0.001f);
    }

    @Test public void centreCircleBleedsOffFrame() {
        // Diameter wider than the frame: the arc exits both edges.
        assertTrue(CinematicBleed.arcRadiusShare() * 2f > 1f);
        assertTrue(CinematicBleed.GRAIN_COUNT > 0);
    }
}
