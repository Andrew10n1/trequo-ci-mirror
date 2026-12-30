package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * FEAT-18 motion vocabulary (transform lane 3, 11 Dec 2026): the one easing curve and
 * the pure helpers. No Android runtime calls — plain JUnit, no Robolectric runner.
 */
public class SessionMotionTest {

    @Test
    public void ease_startsAtZeroAndEndsAtOne() {
        assertEquals(0f, SessionMotion.ease(0f), 0.0001f);
        assertEquals(1f, SessionMotion.ease(1f), 0.0001f);
    }

    @Test
    public void ease_isEaseOut_notLinear() {
        // Strong ease-out cubic-bezier(0.23, 1, 0.32, 1) (docs/ui-rules.md
        // sections 4 and 13; SessionMotion.ease). This supersedes the old
        // ease-out cubic pin (0.875 at t=0.5): the documented curve gives
        // ~0.775 at t=0.25 and ~0.966 at t=0.5.
        assertTrue(SessionMotion.ease(0.5f) > 0.5f);
        assertEquals(0.775f, SessionMotion.ease(0.25f), 0.001f);
        assertEquals(0.966f, SessionMotion.ease(0.5f), 0.001f);
    }

    @Test
    public void ease_isMonotonic() {
        float prev = 0f;
        for (int i = 1; i <= 20; i++) {
            float v = SessionMotion.ease(i / 20f);
            assertTrue(v >= prev);
            prev = v;
        }
    }

    @Test
    public void ease_clampsOutsideZeroToOne() {
        assertEquals(0f, SessionMotion.ease(-2f), 0.0001f);
        assertEquals(1f, SessionMotion.ease(3f), 0.0001f);
    }

    @Test
    public void moveDurations_areAllInside150To250Ms() {
        long[] durations = {
                TrequoTheme.MOTION_MOVE_ENTER_MS,
                TrequoTheme.MOTION_MOVE_PAGE_MS,
                TrequoTheme.MOTION_MOVE_DRAW_MS,
                TrequoTheme.MOTION_MOVE_VERDICT_MS,
                TrequoTheme.MOTION_MOVE_COUNT_MS};
        for (long d : durations) {
            assertTrue("move duration " + d + " ms outside 150-250", d >= 150 && d <= 250);
        }
    }

    @Test
    public void countValue_startsAtZeroEndsAtTarget() {
        assertEquals(0.0, SessionMotion.countValue(42.0, 0), 0.0001);
        assertEquals(42.0, SessionMotion.countValue(42.0, TrequoTheme.MOTION_MOVE_COUNT_MS), 0.0001);
        assertEquals(42.0, SessionMotion.countValue(42.0, 10_000), 0.0001);
    }

    @Test
    public void countValue_isEased_notLinear() {
        double half = SessionMotion.countValue(100.0, TrequoTheme.MOTION_MOVE_COUNT_MS / 2);
        assertTrue(half > 50.0);
    }

    @Test
    public void countDone_onlyAfterTheSingleRun() {
        assertTrue(!SessionMotion.countDone(0));
        assertTrue(!SessionMotion.countDone(TrequoTheme.MOTION_MOVE_COUNT_MS - 1));
        assertTrue(SessionMotion.countDone(TrequoTheme.MOTION_MOVE_COUNT_MS));
    }

    @Test
    public void drawProgress_startsAtZeroEndsAtOne() {
        assertEquals(0f, SessionMotion.drawProgress(0), 0.0001f);
        assertEquals(1f, SessionMotion.drawProgress(TrequoTheme.MOTION_MOVE_DRAW_MS), 0.0001f);
        assertEquals(1f, SessionMotion.drawProgress(10_000), 0.0001f);
    }

    @Test
    public void legacyTokens_areAliasesOfNamedMoves_notSeparateDurations() {
        // Audit fix 12 Dec 2026 (Area 4 gap 4): the old 280 ms card/page tokens sat
        // outside the 150-250 ms FEAT-18 vocabulary. They are the Enter / Turn-the-page
        // moves under legacy names, so card/page are inside the vocabulary
        // (press feedback below is the documented 140 ms exception class).
        assertEquals(TrequoTheme.MOTION_MOVE_ENTER_MS, TrequoTheme.MOTION_CARD_MS);
        assertEquals(TrequoTheme.MOTION_MOVE_PAGE_MS, TrequoTheme.MOTION_PAGE_MS);
        // UI/UX pass (docs/ui-rules.md sections 4 and 13): press feedback is
        // 140 ms, enter 220 ms, exit/nav 180 ms, sheets 380 ms, stagger 40 ms.
        // MOTION_SMALL_MS is the press/small-interaction token, so it is
        // deliberately 140 ms -- below the 150-250 ms named-move vocabulary,
        // not a stray duration. Pin the exact spec values instead of forcing
        // press feedback into the move range.
        assertEquals(140L, TrequoTheme.MOTION_SMALL_MS);
        assertEquals(180L, TrequoTheme.MOTION_NAV_MS);
        assertEquals(220L, TrequoTheme.MOTION_CARD_MS);
        assertEquals(220L, TrequoTheme.MOTION_PAGE_MS);
        long[] moveDurations = {
                TrequoTheme.MOTION_NAV_MS,
                TrequoTheme.MOTION_CARD_MS, TrequoTheme.MOTION_PAGE_MS};
        for (long d : moveDurations) {
            assertTrue("move duration " + d + " ms outside 150-250", d >= 150 && d <= 250);
        }
        // The stagger is a start delay between Enter moves, shorter than one move.
        assertEquals(40L, TrequoTheme.MOTION_STAGGER_MS);
        assertTrue(TrequoTheme.MOTION_STAGGER_MS < TrequoTheme.MOTION_MOVE_ENTER_MS);
    }

    @Test
    public void reduceMotion_eitherScaleAtZeroMeansMotionOff() {
        // A11Y-4: animator scale and transition scale are separate system settings;
        // zeroing either one is the user asking for reduced motion.
        assertTrue(TrequoTheme.reduceMotionScales(0f, 1f));
        assertTrue(TrequoTheme.reduceMotionScales(1f, 0f));
        assertTrue(TrequoTheme.reduceMotionScales(0f, 0f));
        assertTrue(!TrequoTheme.reduceMotionScales(1f, 1f));
        assertTrue(!TrequoTheme.reduceMotionScales(0.5f, 0.5f));
    }
}
