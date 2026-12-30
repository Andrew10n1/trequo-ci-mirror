package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The feedback pitch mapping: dots sit in the third the log actually records, the strip
 * counts every scoped event per third, and the same log always draws the same picture.
 * The glance test is the point of the view: on a supported claim every plotted dot sits in
 * the claimed third; on a contradicted one the claimed third holds none of them.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackPitchModelTest {

    private static void add(List<MatchDataReport.Event> events, String type, String team, String zone, int... minutes) {
        for (int m : minutes) events.add(new MatchDataReport.Event(type, team, zone, m));
    }

    private static List<MatchDataReport.Event> steadyEvents() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 2, 5, 8, 11, 14, 17, 20, 23, 26, 29, 32, 35);
        add(events, "pass", "us", "middle", 40, 45, 50, 55, 60, 65);
        add(events, "tackle", "us", "defensive", 70, 72, 74, 76);
        add(events, "shot", "us", "attacking", 80, 82, 84, 86);
        add(events, "recovery", "them", "middle", 10, 20, 30, 40);
        return events;
    }

    private static FeedbackPitchModel.Model model(List<MatchDataReport.Event> events, String interpretation) {
        FeedbackDataCheck.Result check = FeedbackDataCheck.check(interpretation,
                new LoggedEventDataSource(MatchDataReport.of(events)));
        return FeedbackPitchModel.from(events, check);
    }

    @Test
    public void dotsSitInTheirThird() {
        FeedbackPitchModel.Model m = model(steadyEvents(), "Our turnovers are in midfield");
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, m.verdict);
        assertEquals("turnover", m.claimedType);
        assertEquals(1, m.claimedZone);
        assertEquals(12, m.dots.size());
        assertEquals(12, m.dotsInZone(1));
        for (FeedbackPitchModel.Dot dot : m.dots) {
            assertEquals(1, dot.zone);
            assertTrue(dot.x >= 35f && dot.x < 70f);
            assertEquals("us", dot.team);
        }
        assertEquals("That matches what the log shows.", m.oneLine);
    }

    @Test
    public void distributionStripCountsEveryType() {
        // No side named, so the strip covers both sides: 4 defensive, 22 middle, 4 attacking.
        FeedbackPitchModel.Model m = model(steadyEvents(), "Turnovers are in midfield");
        assertEquals(4, m.zoneCounts[0]);
        assertEquals(22, m.zoneCounts[1]);
        assertEquals(4, m.zoneCounts[2]);
        assertEquals(30, m.zonedTotal());
        assertEquals(73, m.zoneShare(1));
        assertEquals(73, m.claimedZoneShare());
    }

    @Test
    public void sameLogSamePicture() {
        FeedbackPitchModel.Model first = model(steadyEvents(), "Our turnovers are in midfield");
        FeedbackPitchModel.Model second = model(steadyEvents(), "Our turnovers are in midfield");
        assertEquals(first.dots.size(), second.dots.size());
        for (int i = 0; i < first.dots.size(); i++) {
            assertEquals(first.dots.get(i).x, second.dots.get(i).x, 0f);
            assertEquals(first.dots.get(i).y, second.dots.get(i).y, 0f);
        }
    }

    @Test
    public void noTypeClaimPlotsEverything() {
        FeedbackPitchModel.Model m = model(steadyEvents(), "Most of the game was in midfield");
        assertEquals(30, m.dots.size());
        assertNull(m.claimedType);
        assertEquals(1, m.claimedZone);
    }

    @Test
    public void thinLogStillPlotsWhatExists() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 5, 10, 15);
        add(events, "pass", "us", "middle", 20, 25);
        FeedbackPitchModel.Model m = model(events, "Our turnovers are in midfield");
        assertEquals(FeedbackDataCheck.Verdict.TOO_THIN, m.verdict);
        assertFalse(m.steady);
        assertEquals("No verdict is given on a log this thin.", m.oneLine);
        assertEquals(3, m.dots.size());
        assertEquals(5, m.zoneCounts[1]);
    }

    @Test
    public void glanceTestSupportedClaimHasEveryDotInTheClaimedThird() {
        FeedbackPitchModel.Model m = model(steadyEvents(), "Our turnovers are in midfield");
        assertEquals(m.dots.size(), m.dotsInZone(m.claimedZone));
    }

    @Test
    public void glanceTestContradictedClaimHasNoDotInTheClaimedThird() {
        FeedbackPitchModel.Model m = model(steadyEvents(), "Our turnovers are in the final third");
        assertEquals(FeedbackDataCheck.Verdict.CONTRADICTS, m.verdict);
        assertEquals(2, m.claimedZone);
        assertEquals(12, m.dots.size());
        assertEquals(0, m.dotsInZone(m.claimedZone));
        assertEquals(15, m.claimedZoneShare());
    }

    @Test
    public void outOfRangeZoneSharesZero() {
        // K4 (4 Dec 2026): zoneShare()/claimedZoneShare() indexed zoneCounts with no
        // upper-bound guard, so an out-of-range claimed third threw.
        FeedbackPitchModel.Model m = new FeedbackPitchModel.Model(new ArrayList<FeedbackPitchModel.Dot>(),
                new int[]{4, 22, 4}, 5, null, FeedbackDataCheck.Verdict.SUPPORTS, "", true);
        assertEquals(0, m.zoneShare(5));
        assertEquals(0, m.zoneShare(-1));
        assertEquals(-1, m.claimedZoneShare());
        assertEquals(73, m.zoneShare(1));
    }

    @Test
    public void nullLinesReadAsEmpty() {
        // K4: FeedbackDataCheck.Result used to store lines as-is, so a null lines list
        // crashed FeedbackPitchModel.from() on check.lines.isEmpty().
        FeedbackDataCheck.Result check = new FeedbackDataCheck.Result(
                FeedbackDataCheck.Verdict.SUPPORTS, null, true, null, -1, null);
        assertTrue(check.lines.isEmpty());
        FeedbackPitchModel.Model m = FeedbackPitchModel.from(steadyEvents(), check);
        assertEquals("", m.oneLine);
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, m.verdict);
    }

    @Test
    public void dotsNeverLeaveThePitch() {
        FeedbackPitchModel.Model m = model(steadyEvents(), "Most of the game was in midfield");
        for (FeedbackPitchModel.Dot dot : m.dots) {
            assertTrue(dot.x >= 0f && dot.x <= FeedbackPitchModel.GRID_W);
            assertTrue(dot.y >= 0f && dot.y <= FeedbackPitchModel.GRID_H);
        }
    }
}
