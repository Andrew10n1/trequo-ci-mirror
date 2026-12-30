package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Feel lane C1 (12 Dec 2026): pure-logic tests for the haptics policy.
 * No Robolectric runner on purpose — FeelPolicy touches no Android class, so
 * these run on a plain JVM (the runner + @Config(sdk = 34) rule applies to
 * test classes that touch Android; this one must stay free of it).
 * What is NOT verified here: how any tick actually feels on a device.
 */
public class FeelPolicyTest {

    // ---- Pattern selection / API gating ----

    @Test
    public void verdictRightUsesConfirmFromApi30StandardBelow() {
        assertEquals(FeelPolicy.Tick.CONFIRM,
                FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_RIGHT, 30, false)[0].tick);
        assertEquals(FeelPolicy.Tick.CONFIRM,
                FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_RIGHT, 34, false)[0].tick);
        assertEquals(FeelPolicy.Tick.STANDARD,
                FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_RIGHT, 29, false)[0].tick);
    }

    @Test
    public void verdictWrongUsesRejectFromApi30HeavyBelow() {
        // Heavy-below-30 matches the shipped answerHaptic LONG_PRESS fallback.
        assertEquals(FeelPolicy.Tick.REJECT,
                FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_WRONG, 30, false)[0].tick);
        assertEquals(FeelPolicy.Tick.HEAVY,
                FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_WRONG, 26, false)[0].tick);
    }

    @Test
    public void wrongVerdictIsAlwaysExactlyOnePulse() {
        for (int sdk : new int[]{21, 26, 30, 34}) {
            assertEquals(1, FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_WRONG, sdk, false).length);
            assertEquals(1, FeelPolicy.patternFor(FeelPolicy.Event.VERDICT_RIGHT, sdk, false).length);
        }
    }

    @Test
    public void errorIsHeavyOnEveryApiLevelAndDistinctFromWrongVerdict() {
        for (int sdk : new int[]{21, 30, 34}) {
            assertEquals(FeelPolicy.Tick.HEAVY,
                    FeelPolicy.patternFor(FeelPolicy.Event.ERROR, sdk, false)[0].tick);
        }
    }

    @Test
    public void milestoneIsTwoPulsesReduceMotionStripsTheFlourishOnly() {
        FeelPolicy.Pulse[] full = FeelPolicy.patternFor(FeelPolicy.Event.MILESTONE, 34, false);
        assertEquals(2, full.length);
        assertEquals(0, full[0].delayMs);
        assertTrue(full[1].delayMs > 0);
        assertEquals(FeelPolicy.Tick.LIGHT, full[1].tick);

        FeelPolicy.Pulse[] reduced = FeelPolicy.patternFor(FeelPolicy.Event.MILESTONE, 34, true);
        assertEquals(1, reduced.length);
        assertEquals(full[0].tick, reduced[0].tick);
    }

    @Test
    public void decorativeEventsAreSingleLightPulses() {
        assertEquals(FeelPolicy.Tick.LIGHT,
                FeelPolicy.patternFor(FeelPolicy.Event.SELECT, 34, false)[0].tick);
        assertEquals(FeelPolicy.Tick.LIGHT,
                FeelPolicy.patternFor(FeelPolicy.Event.PAGE, 34, false)[0].tick);
        assertEquals(1, FeelPolicy.patternFor(FeelPolicy.Event.SELECT, 34, false).length);
        assertEquals(1, FeelPolicy.patternFor(FeelPolicy.Event.PAGE, 34, false).length);
    }

    // ---- Gating: Quiet and reduce-motion ----

    @Test
    public void quietSilencesEverythingIncludingVerdicts() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        for (FeelPolicy.Event event : FeelPolicy.Event.values()) {
            assertEquals(FeelPolicy.Decision.DROP_QUIET,
                    guard.decide(event, 10_000, true, false));
        }
    }

    @Test
    public void reduceMotionDropsDecorativeKeepsEssential() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.DROP_REDUCE_MOTION,
                guard.decide(FeelPolicy.Event.SELECT, 0, false, true));
        assertEquals(FeelPolicy.Decision.DROP_REDUCE_MOTION,
                guard.decide(FeelPolicy.Event.PAGE, 1_000, false, true));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 2_000, false, true));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.COMMIT, 3_000, false, true));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.MILESTONE, 4_000, false, true));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.ERROR, 5_000, false, true));
    }

    // ---- Anti-spam guard ----

    @Test
    public void sameEventInsideCoalescingWindowIsDropped() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.SELECT, 0, false, false));
        assertEquals(FeelPolicy.Decision.DROP_COALESCED,
                guard.decide(FeelPolicy.Event.SELECT, 50, false, false));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.SELECT, 200, false, false));
    }

    @Test
    public void verdictPreemptsCommitTiming() {
        // Commit at t=0, verdict 50 ms later: the verdict is the information
        // and must fire even though it is inside every decorative window.
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.COMMIT, 0, false, false));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 50, false, false));
    }

    @Test
    public void lateCommitAfterVerdictIsDropped() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_WRONG, 0, false, false));
        assertEquals(FeelPolicy.Decision.DROP_LATE_COMMIT,
                guard.decide(FeelPolicy.Event.COMMIT, 100, false, false));
        // A genuinely new decision later commits normally.
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.COMMIT, 1_000, false, false));
    }

    @Test
    public void decorativeYieldsAfterEssential() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 0, false, false));
        assertEquals(FeelPolicy.Decision.DROP_AFTER_ESSENTIAL,
                guard.decide(FeelPolicy.Event.PAGE, 100, false, false));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.PAGE, 500, false, false));
    }

    @Test
    public void doubleTapVerdictCoalescesButNextAnswerFires() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 0, false, false));
        assertEquals(FeelPolicy.Decision.DROP_COALESCED,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 60, false, false));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.VERDICT_RIGHT, 900, false, false));
    }

    @Test
    public void milestoneAndErrorPhaseCapsHoldAndReset() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        long t = 0;
        for (int i = 0; i < FeelPolicy.Event.MILESTONE.phaseCap; i++) {
            assertEquals(FeelPolicy.Decision.FIRE,
                    guard.decide(FeelPolicy.Event.MILESTONE, t, false, false));
            t += 1_000;
        }
        assertEquals(FeelPolicy.Decision.DROP_PHASE_CAP,
                guard.decide(FeelPolicy.Event.MILESTONE, t, false, false));
        guard.beginPhase();
        assertEquals(0, guard.phaseCount(FeelPolicy.Event.MILESTONE));
        assertEquals(FeelPolicy.Decision.FIRE,
                guard.decide(FeelPolicy.Event.MILESTONE, t + 1_000, false, false));
    }

    @Test
    public void verdictsAreNeverPhaseCapped() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        long t = 0;
        for (int i = 0; i < 200; i++) {
            FeelPolicy.Event verdict = i % 2 == 0
                    ? FeelPolicy.Event.VERDICT_RIGHT : FeelPolicy.Event.VERDICT_WRONG;
            assertEquals(FeelPolicy.Decision.FIRE, guard.decide(verdict, t, false, false));
            t += 1_000;
        }
    }

    @Test
    public void droppedTicksDoNotConsumePhaseCap() {
        FeelPolicy.Guard guard = new FeelPolicy.Guard();
        assertEquals(FeelPolicy.Decision.DROP_QUIET,
                guard.decide(FeelPolicy.Event.MILESTONE, 0, true, false));
        assertEquals(0, guard.phaseCount(FeelPolicy.Event.MILESTONE));
    }
}
