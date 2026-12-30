package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pitch-control honesty: no invented team, body, third, model or elapsed time. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchControlModelHonestyTest {

    private static TrackedMatch match(int home, int away, boolean nullTeam) {
        List<TrackedPlayer> ps = new ArrayList<>();
        for (int i = 0; i < home; i++) ps.add(new TrackedPlayer("h" + i,
                nullTeam && i == 0 ? null : TeamSide.HOME, "H", i, "h" + i, "CM", true));
        for (int i = 0; i < away; i++) ps.add(new TrackedPlayer("a" + i,
                TeamSide.AWAY, "A", i, "a" + i, "CM", true));
        return new TrackedMatch(null, "m", "H", "A", "H", "A", "2026-01-01",
                0, 0, new Pitch(), ps, 10, null, null);
    }

    private static TrackingFrame frame(long idx, double t, int home, int away, boolean dup) {
        Map<String, TrackedObject> m = new LinkedHashMap<>();
        for (int i = 0; i < home; i++) m.put("h" + i,
                new TrackedObject(new PitchPoint(dup ? -20 : -40 + i * 5, 0)));
        for (int i = 0; i < away; i++) m.put("a" + i,
                new TrackedObject(new PitchPoint(dup ? 20 : 40 - i * 5, 0)));
        return new TrackingFrame(idx, t, 1, m, null, null, null);
    }

    @Test public void nullModeRefusedNotStationaryByStealth() {
        try {
            PitchControlModel.compute(frame(1, 0, 5, 5, false), null,
                    match(5, 5, false), null, 10, 10, new PitchControlModel.Buffer());
            fail("null mode must not silently become time-to-intercept");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void nullTeamIsNotAway() {
        PitchControlModel.Result r = PitchControlModel.compute(
                frame(1, 0, 6, 4, false), null, match(6, 4, true),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 10, 10,
                new PitchControlModel.Buffer());
        assertEquals(5, r.observedHome);
        assertEquals(4, r.observedAway);
        assertFalse(r.sufficient);
    }

    @Test public void duplicateBodyCountsOnce() {
        PitchControlModel.Result r = PitchControlModel.compute(
                frame(1, 0, 5, 5, true), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 10, 10,
                new PitchControlModel.Buffer());
        assertEquals(1, r.observedHome);
        assertEquals(1, r.observedAway);
        assertEquals(8, r.duplicateExcluded);
        assertFalse(r.sufficient);
    }

    @Test public void oneColumnGridDoesNotInventThirds() {
        PitchControlModel.Result r = PitchControlModel.compute(
                frame(1, 0, 5, 5, false), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 1, 1,
                new PitchControlModel.Buffer());
        assertEquals(3, r.cols);
        assertTrue(r.homeShareDefThird > 0.9);
        assertTrue(r.homeShareFinalThird < 0.1);
    }

    @Test public void reversedOrRegriddedSpaceChangeNotQuotable() {
        PitchControlModel.Buffer b = new PitchControlModel.Buffer();
        PitchControlModel.Result before = PitchControlModel.compute(
                frame(100, 10, 5, 5, false), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 21, 14, b);
        PitchControlModel.Result reversed = PitchControlModel.compute(
                frame(50, 5, 5, 5, false), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 21, 14, b);
        assertFalse(PitchControlModel.spaceChange(before, reversed, 5).quotable);
        PitchControlModel.Result regridded = PitchControlModel.compute(
                frame(150, 15, 5, 5, false), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 42, 28, b);
        assertFalse(PitchControlModel.spaceChange(before, regridded, 5).quotable);
        PitchControlModel.Result later = PitchControlModel.compute(
                frame(150, 15, 5, 5, false), null, match(5, 5, false),
                PitchControlModel.Mode.TIME_TO_INTERCEPT, 21, 14, b);
        assertTrue(PitchControlModel.spaceChange(before, later, 5).quotable);
        assertFalse(PitchControlModel.spaceChange(before, later, 30).quotable);
    }

    @Test public void nullPlayersMapIsInsufficientNotCrash() {
        TrackingFrame f = new TrackingFrame(1, 0, 1, null, null, null, null);
        PitchControlModel.Result r = PitchControlModel.compute(f, null,
                match(5, 5, false), PitchControlModel.Mode.TIME_TO_INTERCEPT,
                10, 10, new PitchControlModel.Buffer());
        assertFalse(r.sufficient);
    }
}
