package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The data-feedback check: verdicts from counts, the small-log caution, and the reading
 * the result carries for the pitch view. The steady log below is 30 events: our 12 turnovers
 * and 6 passes in the middle third, 4 tackles defensive, 4 shots attacking, and their
 * 4 recoveries in the middle third — so our middle share is 18 of 26 (69%).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackDataCheckTest {

    private static void add(List<MatchDataReport.Event> events, String type, String team, String zone, int... minutes) {
        for (int m : minutes) events.add(new MatchDataReport.Event(type, team, zone, m));
    }

    private static MatchDataReport steadyReport() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 2, 5, 8, 11, 14, 17, 20, 23, 26, 29, 32, 35);
        add(events, "pass", "us", "middle", 40, 45, 50, 55, 60, 65);
        add(events, "tackle", "us", "defensive", 70, 72, 74, 76);
        add(events, "shot", "us", "attacking", 80, 82, 84, 86);
        add(events, "recovery", "them", "middle", 10, 20, 30, 40);
        return MatchDataReport.of(events);
    }

    private static FeedbackDataCheck.Result check(String interpretation, MatchDataReport report) {
        return FeedbackDataCheck.check(interpretation, new LoggedEventDataSource(report));
    }

    @Test
    public void sourceReadsThroughTheReport() {
        LoggedEventDataSource source = new LoggedEventDataSource(steadyReport());
        assertEquals(30, source.totalEvents());
        assertTrue(source.steady());
        assertEquals(12, source.countOf("turnover", "us"));
        assertEquals(0, source.countOf("turnover", "them"));
        assertEquals(18, source.zoneCount("us", 1));
        assertEquals(4, source.zoneCount("them", 1));
        assertEquals(5, source.bandCount(0, "us"));
        assertEquals(5, source.bandCount(5, "us"));
        assertEquals(0, source.bandCount(9, "us"));
        assertTrue(source.eventTypes().contains("turnover"));
        assertEquals(5, source.eventTypes().size());
    }

    @Test
    public void supportsTurnoversInMidfield() {
        FeedbackDataCheck.Result result = check("Our turnovers are in midfield", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS,
                FeedbackDataCheck.checkVerdict("Our turnovers are in midfield",
                        new LoggedEventDataSource(steadyReport())));
        assertTrue(result.steady);
        assertTrue(result.lines.get(0).contains("12 turnovers"));
        // Lane 6 deepening 2: the line now cites the turnovers' own spread (12 of 12
        // in midfield), not the side's overall zone spread (69%).
        assertTrue(result.lines.get(0).contains("100%"));
        assertEquals("turnover", result.types.get(0));
        assertEquals(1, result.zone);
        assertEquals("us", result.team);
    }

    @Test
    public void contradictsTurnoversInFinalThird() {
        FeedbackDataCheck.Result result = check("Our turnovers are in the final third", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.CONTRADICTS, result.verdict);
        // Lane 6 deepening 2: the line now cites the turnovers' own spread (0 of 12 in
        // the final third), not the side's overall zone spread (15% attacking).
        assertTrue(result.lines.get(0).contains("0 of 12 turnovers"));
        assertEquals("That does not match what the log shows.",
                result.lines.get(result.lines.size() - 1));
    }

    @Test
    public void supportsFrequentTurnovers() {
        FeedbackDataCheck.Result result = check("We turn the ball over a lot", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        assertTrue(result.lines.get(0).contains("12 turnovers"));
    }

    @Test
    public void supportsZoneOnlyReading() {
        FeedbackDataCheck.Result result = check("Most of the game was in midfield", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        assertTrue(result.types.isEmpty());
        assertEquals(1, result.zone);
        assertNull(result.team);
    }

    @Test
    public void inconclusiveWhenTypeIsNotLogged() {
        FeedbackDataCheck.Result result = check("Our crosses are in midfield", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.INCONCLUSIVE, result.verdict);
        assertTrue(result.lines.get(0).contains("no crosses"));
    }

    @Test
    public void inconclusiveWhenReadingNamesNothingCheckable() {
        FeedbackDataCheck.Result result = check("We played well today", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.INCONCLUSIVE, result.verdict);
        assertTrue(result.types.isEmpty());
        assertEquals(-1, result.zone);
    }

    @Test
    public void inconclusiveWhenReadingStatesNoFrequency() {
        FeedbackDataCheck.Result result = check("Turnovers happened in this match", steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.INCONCLUSIVE, result.verdict);
    }

    @Test
    public void inconclusiveWhenNoReadingIsGiven() {
        FeedbackDataCheck.Result result = check(null, steadyReport());
        assertEquals(FeedbackDataCheck.Verdict.INCONCLUSIVE, result.verdict);
    }

    @Test
    public void tooThinSmallLogSaysSoInsteadOfScoringIt() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 5, 10, 15);
        add(events, "pass", "us", "middle", 20, 25);
        FeedbackDataCheck.Result result = check("Our turnovers are in midfield", MatchDataReport.of(events));
        assertEquals(FeedbackDataCheck.Verdict.TOO_THIN, result.verdict);
        assertFalse(result.steady);
        assertTrue(result.lines.get(0).contains("Only 5 events are logged"));
        // The reading is still carried, so the pitch can plot the events that exist.
        assertEquals("turnover", result.types.get(0));
        assertEquals(1, result.zone);
    }

    @Test
    public void emptyLogIsTooThin() {
        FeedbackDataCheck.Result result = check("Our turnovers are in midfield",
                MatchDataReport.of(new ArrayList<MatchDataReport.Event>()));
        assertEquals(FeedbackDataCheck.Verdict.TOO_THIN, result.verdict);
        assertFalse(result.steady);
        assertTrue(result.lines.get(0).contains("Only 0 events are logged"));
    }
}
