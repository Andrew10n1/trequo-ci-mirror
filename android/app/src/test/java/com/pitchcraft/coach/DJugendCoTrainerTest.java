package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendCoTrainerTest {

    static DJugendDrillLibrary.Drill drill(String id, String cat, int min,
            boolean released, int playersMin, String... areas) {
        return new DJugendDrillLibrary.Drill(id, "Drill " + id, "Erklärung", "Feld 15 × 15 m",
                "Ziel", Arrays.asList("Punkt eins"), Collections.emptyList(),
                Collections.emptyList(), cat, Arrays.asList("u12", "u13"),
                Arrays.asList(areas), min, released, "Quelle", "", "",
                DJugendDrillLibrary.VIDEO_NONE, "Sicher", "Pause", playersMin, 12);
    }

    static DJugendSessionEngine.Session session(DJugendDrillLibrary.Drill... drills) {
        return new DJugendSessionEngine.Session("2026-12-21", 60, 36, "kognitiv",
                new ArrayList<>(), Arrays.asList(drills), new ArrayList<>(), 12);
    }

    @Test
    public void timerCountsDownPausesAndAdvances() {
        DJugendRun.Active run = new DJugendRun.Active(
                session(drill("a", "Technik", 10, true, 0), drill("b", "Spielform", 15, true, 0)),
                1_000_000L, new HashSet<>());
        assertEquals(0, DJugendCoTrainer.currentIndex(run));
        assertEquals(600, DJugendCoTrainer.remainingSec(run, 1_000_000L));
        assertEquals(540, DJugendCoTrainer.remainingSec(run, 1_060_000L));
        DJugendRun.Active paused = DJugendCoTrainer.togglePause(run, 1_060_000L);
        assertTrue(DJugendCoTrainer.isPaused(paused));
        assertEquals(540, DJugendCoTrainer.remainingSec(paused, 1_600_000L));
        DJugendRun.Active resumed = DJugendCoTrainer.togglePause(paused, 1_600_000L);
        assertEquals(540, DJugendCoTrainer.remainingSec(resumed, 1_600_000L));
        DJugendRun.Active bonus = DJugendCoTrainer.addMinutes(resumed, 2);
        assertEquals(660, DJugendCoTrainer.remainingSec(bonus, 1_600_000L));
        DJugendRun.Active next = DJugendCoTrainer.advance(bonus, 1_700_000L);
        assertEquals(1, DJugendCoTrainer.currentIndex(next));
        assertTrue(next.done.contains("a"));
        assertEquals(900, DJugendCoTrainer.remainingSec(next, 1_700_000L));
        assertTrue(DJugendCoTrainer.clockLabel(next, 1_700_000L).startsWith("15:00"));
        DJugendRun.Active done = DJugendCoTrainer.advance(next, 1_800_000L);
        assertEquals(-1, DJugendCoTrainer.currentIndex(done));
        assertTrue(DJugendCoTrainer.clockLabel(done, 1_800_000L).contains("fertig"));
    }

    @Test
    public void timerStateSurvivesEncodeDecodeAndOldRunsStillDecode() {
        List<DJugendDrillLibrary.Drill> lib = Arrays.asList(
                drill("a", "Technik", 10, true, 0), drill("b", "Spielform", 15, true, 0));
        DJugendRun.Active run = new DJugendRun.Active(session(lib.get(0), lib.get(1)),
                1_000_000L, new HashSet<>()).withTimer(1, 1_100_000L, 30, 0, 120);
        DJugendRun.Active back = DJugendRun.decode(DJugendRun.encode(run), lib);
        assertNotNull(back);
        assertEquals(1, back.currentIndex);
        assertEquals(30, back.pausedSec);
        assertEquals(120, back.bonusSec);
        // Pre-timer stored run (no timer fields) must still decode.
        String old = "{\"date\":\"2026-12-21\",\"total\":60,\"drills\":[\"a\"],\"done\":[]}";
        DJugendRun.Active oldBack = DJugendRun.decode(old, lib);
        assertNotNull(oldBack);
        assertEquals(0, DJugendCoTrainer.currentIndex(oldBack));
    }

    @Test
    public void swapKeepsPhaseFocusAndGroupAndNeverUsesUnreleased() {
        DJugendDrillLibrary.Drill a = drill("a", "Technik: Annahme", 10, true, 0, "kognitiv");
        DJugendDrillLibrary.Drill b = drill("b", "Spielform", 15, true, 0);
        DJugendDrillLibrary.Drill samePhase = drill("c", "Technik: Pass", 11, true, 8, "kognitiv");
        DJugendDrillLibrary.Drill unreleased = drill("d", "Technik: Pass", 10, false, 0, "kognitiv");
        DJugendDrillLibrary.Drill tooMany = drill("e", "Technik: Pass", 10, true, 20, "kognitiv");
        List<DJugendDrillLibrary.Drill> lib = Arrays.asList(a, b, samePhase, unreleased, tooMany);
        DJugendDrillLibrary.Drill repl = DJugendCoTrainer.swapCandidate(session(a, b), 0, lib, true);
        assertNotNull(repl);
        assertEquals("c", repl.id);
        DJugendRun.Active run = new DJugendRun.Active(session(a, b), 1_000L, new HashSet<>());
        DJugendRun.Active swapped = DJugendCoTrainer.applySwap(run, 0, repl, 2_000L);
        assertEquals("c", swapped.session.drills.get(0).id);
        assertTrue(swapped.session.whyLines.toString().contains("Tausch"));
        // Nothing honest fits: only the drills already in the session.
        assertNull(DJugendCoTrainer.swapCandidate(session(a, b), 0, Arrays.asList(a, b), true));
    }

    @Test
    public void weekPlanRotatesFocusAndFindsNextDay() {
        // 2026-12-21 is a Monday.
        long monday = java.time.LocalDate.of(2026, 12, 21)
                .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        assertEquals(0, DJugendRun.dayIndex(monday));
        java.util.Set<Integer> days = new HashSet<>(Arrays.asList(0, 2, 4));
        List<DJugendCoTrainer.DayPlan> plan =
                DJugendCoTrainer.weekPlan(days, monday, "kognitiv", 75);
        assertEquals(3, plan.size());
        assertEquals("kognitiv", plan.get(0).focusArea);
        assertFalse(plan.get(0).focusArea.equals(plan.get(1).focusArea));
        assertFalse(plan.get(1).focusArea.equals(plan.get(2).focusArea));
        assertTrue(plan.get(0).today);
        assertEquals(75, plan.get(0).minutes);
        assertEquals(0, DJugendCoTrainer.daysUntilNext(days, monday));
        assertEquals(1, DJugendCoTrainer.daysUntilNext(days, monday + 86_400_000L)); // Tue -> Wed
        assertEquals(-1, DJugendCoTrainer.daysUntilNext(new HashSet<>(), monday));
        assertTrue(DJugendCoTrainer.nextLabel(new HashSet<>(), monday).contains("antippen"));
        assertTrue(DJugendCoTrainer.weekPlan(new HashSet<>(), monday, "", 60).isEmpty());
    }

    @Test
    public void swapWhilePausedNeverResumesTimerSilently() {
        DJugendDrillLibrary.Drill a = drill("a", "Technik", 10, true, 0);
        DJugendDrillLibrary.Drill b = drill("b", "Spielform", 15, true, 0);
        DJugendDrillLibrary.Drill c = drill("c", "Spielform", 12, true, 0);
        DJugendRun.Active run = new DJugendRun.Active(session(a, b), 1_000_000L,
                new HashSet<>());
        // 60s in, then paused for 10 minutes of wall time.
        DJugendRun.Active paused = DJugendCoTrainer.togglePause(run, 1_060_000L);
        assertEquals(540, DJugendCoTrainer.remainingSec(paused, 1_660_000L));
        // Swapping the OTHER drill must keep the pause and the remaining time.
        DJugendRun.Active swappedOther =
                DJugendCoTrainer.applySwap(paused, 1, c, 1_660_000L);
        assertTrue(DJugendCoTrainer.isPaused(swappedOther));
        assertEquals(540, DJugendCoTrainer.remainingSec(swappedOther, 2_260_000L));
        // Swapping the CURRENT drill starts the replacement paused, full time.
        DJugendRun.Active swappedCurrent =
                DJugendCoTrainer.applySwap(paused, 0, c, 1_660_000L);
        assertTrue(DJugendCoTrainer.isPaused(swappedCurrent));
        assertEquals(720, DJugendCoTrainer.remainingSec(swappedCurrent, 2_260_000L));
        // Guidance is bilingual (DE · EN) in the paused state.
        assertEquals(2, DJugendCoTrainer.timerGuidance(paused, 1_660_000L)
                .split(" \u00B7 ").length);
    }

    @Test
    public void tickingCurrentDoneDoesNotLeakElapsedIntoNextDrill() {
        DJugendDrillLibrary.Drill a = drill("a", "Technik", 10, true, 0);
        DJugendDrillLibrary.Drill b = drill("b", "Spielform", 15, true, 0);
        DJugendRun.Active run = new DJugendRun.Active(session(a, b), 1_000_000L,
                new HashSet<>());
        // 8 minutes into drill a (plus a +2 bonus), tick it done via the list.
        DJugendRun.Active ticked = DJugendCoTrainer.toggleDone(
                DJugendCoTrainer.addMinutes(run, 2), "a", 1_480_000L);
        assertEquals(new HashSet<>(Arrays.asList("a")), ticked.done);
        assertEquals(1, DJugendCoTrainer.currentIndex(ticked));
        assertEquals(900, DJugendCoTrainer.remainingSec(ticked, 1_480_000L));
        // Unticking reopens a as the current drill with a fresh clock.
        DJugendRun.Active reopened = DJugendCoTrainer.toggleDone(ticked, "a", 1_540_000L);
        assertEquals(new HashSet<>(), reopened.done);
        assertEquals(0, DJugendCoTrainer.currentIndex(reopened));
        assertEquals(600, DJugendCoTrainer.remainingSec(reopened, 1_540_000L));
        // Ticking a non-current drill leaves the running timer untouched.
        DJugendRun.Active other = DJugendCoTrainer.toggleDone(run, "b", 1_060_000L);
        assertEquals(0, DJugendCoTrainer.currentIndex(other));
        assertEquals(540, DJugendCoTrainer.remainingSec(other, 1_060_000L));
        // Unknown id is a no-op.
        assertEquals(run, DJugendCoTrainer.toggleDone(run, "nope", 1_060_000L));
    }
}
