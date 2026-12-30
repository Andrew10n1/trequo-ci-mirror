package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 2: the type-in-zone cross-tabulation (2026-12-03). Runs under Robolectric (org.json is the Android-framework copy here).
 *
 * The case the old check got wrong: a type clustered in one third while the side's
 * overall spread says another. Here our turnovers are all in midfield (12 of 12)
 * while most of our events sit elsewhere — the old check, reading the overall spread,
 * would have called "turnovers are in midfield" inconclusive or worse; the cross-tab
 * reads the turnovers' own spread and supports it.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackDataCheckCrossTabTest {

    private static void add(List<MatchDataReport.Event> events, String type, String team, String zone, int... minutes) {
        for (int m : minutes) events.add(new MatchDataReport.Event(type, team, zone, m));
    }

    /** 30 events, steady: our 12 turnovers all middle; our other 14 events mostly defensive/attacking. */
    private static MatchDataReport clusteredReport() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 2, 5, 8, 11, 14, 17, 20, 23, 26, 29, 32, 35);
        add(events, "tackle", "us", "defensive", 40, 42, 44, 46, 48, 50, 52, 54);
        add(events, "shot", "us", "attacking", 60, 62, 64, 66, 68, 70);
        add(events, "recovery", "them", "middle", 10, 20, 30, 40);
        return MatchDataReport.of(events);
    }

    private static FeedbackDataCheck.Result check(String interpretation, MatchDataReport report) {
        return FeedbackDataCheck.check(interpretation, new LoggedEventDataSource(report));
    }

    @Test
    public void reportCountsATypeInsideAZone() {
        MatchDataReport report = clusteredReport();
        assertEquals(12, report.countOfTypeInZone("turnover", "us", 1));
        assertEquals(0, report.countOfTypeInZone("turnover", "us", 0));
        assertEquals(0, report.countOfTypeInZone("turnover", "us", 2));
        assertEquals(8, report.countOfTypeInZone("tackle", "us", 0));
        assertEquals(0, report.countOfTypeInZone("tackle", "us", 1));
        assertEquals(4, report.countOfTypeInZone("recovery", "them", 1));
        assertEquals(0, report.countOfTypeInZone("turnover", "them", 1));
        assertEquals(0, report.countOfTypeInZone("turnover", "us", 3));
        assertEquals(0, report.countOfTypeInZone("turnover", "us", -1));
        assertEquals(0, report.countOfTypeInZone("cross", "us", 1));
        assertEquals(0, report.countOfTypeInZone("", "us", 1));
        assertEquals(0, report.countOfTypeInZone(null, "us", 1));
        // The source answers the cross-tabulation (no longer -1).
        assertEquals(12, new LoggedEventDataSource(report).countOfTypeInZone("turnover", "us", 1));
    }

    @Test
    public void supportsClusteredTypeInItsOwnThird() {
        FeedbackDataCheck.Result result = check("Our turnovers are in midfield", clusteredReport());
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        // The line cites the turnovers' own spread, not the side's overall spread.
        assertTrue(result.lines.get(0).contains("12 of 12 turnovers"));
        assertTrue(result.lines.get(0).contains("100%"));
    }

    @Test
    public void contradictsTypeClaimedInTheWrongThird() {
        FeedbackDataCheck.Result result = check("Our turnovers are in the final third", clusteredReport());
        assertEquals(FeedbackDataCheck.Verdict.CONTRADICTS, result.verdict);
        assertTrue(result.lines.get(0).contains("0 of 12 turnovers"));
    }

    @Test
    public void inconclusiveWhenTypeSplitsAcrossThirds() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "middle", 2, 5, 8, 11, 14, 17, 20, 23, 26, 29);
        add(events, "turnover", "us", "defensive", 32, 35, 38, 41, 44, 47, 50, 53, 56, 59);
        add(events, "turnover", "us", "attacking", 62, 65, 68, 71, 74, 77, 80, 83, 86, 89);
        add(events, "pass", "us", "middle", 90, 91);
        FeedbackDataCheck.Result result = check("Our turnovers are in midfield", MatchDataReport.of(events));
        // 10 of 30 in midfield (33%): not the largest share, not far enough behind to contradict.
        assertEquals(FeedbackDataCheck.Verdict.INCONCLUSIVE, result.verdict);
        assertTrue(result.lines.get(0).contains("10 of 30 turnovers"));
    }

    @Test
    public void sourceThatCannotAnswerFallsBackToTheZoneSpread() {
        // A source that answers -1 (the interface default) keeps the old reading: the
        // type count plus the scoped side's overall zone spread, never a faked cross-tab.
        MatchDataSource thin = new MatchDataSource() {
            private final LoggedEventDataSource real = new LoggedEventDataSource(clusteredReport());

            @Override public int totalEvents() { return real.totalEvents(); }
            @Override public boolean steady() { return real.steady(); }
            @Override public int countOf(String type, String team) { return real.countOf(type, team); }
            @Override public int zoneCount(String team, int zoneIndex) { return real.zoneCount(team, zoneIndex); }
            @Override public int bandCount(int band, String team) { return real.bandCount(band, team); }
            @Override public List<String> eventTypes() { return real.eventTypes(); }
            // countOfTypeInZone is not overridden: the default answers -1.
        };
        FeedbackDataCheck.Result result =
                FeedbackDataCheck.check("Our turnovers are in midfield", thin);
        // The verdict happens to agree here (the side's overall middle share is 46%,
        // the largest) — what proves the fallback ran is the evidence cited: the overall
        // zone spread, not the turnovers' own 12-of-12.
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        assertTrue(result.lines.get(0).contains("12 turnovers"));
        assertTrue(result.lines.get(0).contains("46%"));
        assertFalse(result.lines.get(0).contains("12 of 12 turnovers"));
    }
}
