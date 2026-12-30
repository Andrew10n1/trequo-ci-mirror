package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests for {@link TeamTalkTrainer} (transform lane 7a, P3-11, 11 Dec 2026).
 *
 * <p>Robolectric runner: the scenario is built from hand-made
 * {@link StatsBombStore.Event}s and a hand-made {@link SubstitutionTrainer.Sample} built from
 * real {@code org.json} objects, so the JSON runtime must exist. The bundled-sample numbers
 * themselves are asserted in {@link TeamTalkTrainerSampleTest}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TeamTalkTrainerTest {

    private static StatsBombStore.Event shot(int period, int minute, String team,
                                             String player, String outcome, double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Shot";
        e.period = period;
        e.minute = minute;
        e.team = team;
        e.player = player;
        e.outcome = outcome;
        e.xg = xg;
        return e;
    }

    private static StatsBombStore.Match matchWithShots(List<StatsBombStore.Event> shots) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = 8658L;
        m.homeTeam = "France";
        m.awayTeam = "Croatia";
        m.competition = "FIFA World Cup";
        m.date = "2018-07-15";
        m.homeScore = 4;
        m.awayScore = 2;
        m.events.addAll(shots);
        return m;
    }

    private static SubstitutionTrainer.Sample sampleWithBench() throws Exception {
        JSONObject match = new JSONObject(
                "{\"title\":\"France 4–2 Croatia\",\"home\":\"France\",\"away\":\"Croatia\"}");
        JSONObject moment = new JSONObject("{\"minute\":55}");
        JSONObject actual = new JSONObject(
                "{\"minute\":55,\"playerOff\":\"N'Golo Kanté\",\"playerOn\":\"Steven Nzonzi\"}");
        JSONObject window = new JSONObject("{\"startMinute\":55,\"endMinuteExclusive\":70}");
        List<SubstitutionTrainer.BenchPlayer> bench = new ArrayList<>();
        bench.add(new SubstitutionTrainer.BenchPlayer("Steven Nzonzi", 15));
        bench.add(new SubstitutionTrainer.BenchPlayer("Nabil Fekir", 18));
        return new SubstitutionTrainer.Sample(match, moment, actual, window,
                "StatsBomb Open Data", "https://github.com/statsbomb/open-data",
                78, 2978, 23, bench, new ArrayList<>());
    }

    private static List<StatsBombStore.Event> twoHalfShots() {
        List<StatsBombStore.Event> shots = new ArrayList<>();
        shots.add(shot(1, 27, "Croatia", "Ivan Perišić", "Goal", 0.08));
        shots.add(shot(1, 37, "France", "Antoine Griezmann", "Goal", 0.78));
        shots.add(shot(1, 42, "Croatia", "Dejan Lovren", "Blocked", 0.05));
        shots.add(shot(2, 58, "France", "Paul Pogba", "Goal", 0.09));
        shots.add(shot(2, 64, "France", "Kylian Mbappé Lottin", "Goal", 0.04));
        shots.add(shot(2, 68, "Croatia", "Mario Mandžukić", "Goal", 0.56));
        return shots;
    }

    @Test
    public void totalsSplitFirstHalfSecondHalfAndNextFifteen() throws Exception {
        TeamTalkTrainer.Scenario s = TeamTalkTrainer.build(
                matchWithShots(twoHalfShots()), sampleWithBench());
        assertNotNull(s);

        assertEquals(1, s.firstHalfHome.shots);
        assertEquals(1, s.firstHalfHome.goals);
        assertEquals(0.78, s.firstHalfHome.xg, 0.000001);
        assertEquals(2, s.firstHalfAway.shots);
        assertEquals(1, s.firstHalfAway.goals);
        assertEquals(0.13, s.firstHalfAway.xg, 0.000001);

        assertEquals(2, s.secondHalfHome.shots);
        assertEquals(2, s.secondHalfHome.goals);
        assertEquals(0.13, s.secondHalfHome.xg, 0.000001);
        assertEquals(1, s.secondHalfAway.shots);
        assertEquals(1, s.secondHalfAway.goals);
        assertEquals(0.56, s.secondHalfAway.xg, 0.000001);

        // Next 15 after the break (45:00–60:00): only the 58' Pogba goal.
        assertEquals(1, s.next15Home.shots);
        assertEquals(1, s.next15Home.goals);
        assertEquals(0, s.next15Away.shots);
        assertEquals(0, s.next15Away.goals);

        // Change window (55:00–70:00, from the exercise sample): all three second-half goals.
        assertEquals(2, s.changeWindowHome.shots);
        assertEquals(1, s.changeWindowAway.shots);

        assertEquals("Paul Pogba 58′, Kylian Mbappé Lottin 64′",
                TeamTalkTrainer.goalsLine(s.secondHalfGoalsHome));
        assertEquals("Mario Mandžukić 68′", TeamTalkTrainer.goalsLine(s.secondHalfGoalsAway));
    }

    @Test
    public void totalsIgnoreNonShotsAndOtherPeriods() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        StatsBombStore.Event pass = new StatsBombStore.Event();
        pass.type = "Pass";
        pass.period = 1;
        pass.minute = 10;
        pass.team = "France";
        pass.xg = 0.99;
        events.add(pass);
        events.add(shot(1, 30, "France", "Antoine Griezmann", "Saved", 0.03));
        events.add(shot(3, 100, "France", "Antoine Griezmann", "Goal", 0.50));

        TeamTalkTrainer.TeamTotals first = TeamTalkTrainer.totals(events, "France", 1, 0, 46);
        assertEquals(1, first.shots);
        assertEquals(0, first.goals);
        assertEquals(0.03, first.xg, 0.000001);
    }

    @Test
    public void buildReturnsNullWithoutShotRecordsOrInputs() throws Exception {
        assertNull(TeamTalkTrainer.build(null, sampleWithBench()));
        assertNull(TeamTalkTrainer.build(matchWithShots(twoHalfShots()), null));

        StatsBombStore.Match empty = matchWithShots(new ArrayList<>());
        assertNull(TeamTalkTrainer.build(empty, sampleWithBench()));
    }

    @Test
    public void scenarioCarriesTheRealBenchAndTheRecordedChange() throws Exception {
        TeamTalkTrainer.Scenario s = TeamTalkTrainer.build(
                matchWithShots(twoHalfShots()), sampleWithBench());
        assertNotNull(s);
        assertEquals(2, s.bench.size());
        assertEquals("Steven Nzonzi", s.bench.get(0).name);
        assertEquals(15, s.bench.get(0).number);
        assertEquals("Steven Nzonzi", s.recordedPlayerOn);
        assertEquals("N'Golo Kanté", s.recordedPlayerOff);
        assertEquals(55, s.recordedChangeMinute);
        assertEquals("France 4–2 Croatia", s.title);
        assertEquals(Integer.valueOf(4), s.fullTimeHomeGoals);
        assertEquals(Integer.valueOf(2), s.fullTimeAwayGoals);
        assertTrue(s.hasShotRecords);
    }

    @Test
    public void verdictWordsAreWordsNeverScores() {
        assertEquals("measured", TeamTalkTrainer.verdictWordKey(TeamTalkTrainer.TALK_PROTECT));
        assertEquals("bold", TeamTalkTrainer.verdictWordKey(TeamTalkTrainer.TALK_INTENSITY));
        assertEquals("proactive", TeamTalkTrainer.verdictWordKey(TeamTalkTrainer.TALK_CHANGE));
        assertEquals("patient", TeamTalkTrainer.verdictWordKey(TeamTalkTrainer.TALK_TRUST));
        assertEquals("patient", TeamTalkTrainer.verdictWordKey("not-a-talk"));
        assertEquals("patient", TeamTalkTrainer.verdictWordKey(null));

        assertTrue(TeamTalkTrainer.isKnownTalk(TeamTalkTrainer.TALK_PROTECT));
        assertFalse(TeamTalkTrainer.isKnownTalk("win-the-game"));
    }

    @Test
    public void secondHalfXgLeaderFollowsProviderXg() throws Exception {
        TeamTalkTrainer.Scenario s = TeamTalkTrainer.build(
                matchWithShots(twoHalfShots()), sampleWithBench());
        assertNotNull(s);
        // Second half: France 0.13 xG, Croatia 0.56 xG — Croatia created more.
        assertEquals("Croatia", TeamTalkTrainer.secondHalfXgLeader(s));

        List<StatsBombStore.Event> level = new ArrayList<>();
        level.add(shot(2, 50, "France", "A", "Saved", 0.10));
        level.add(shot(2, 60, "Croatia", "B", "Saved", 0.10));
        TeamTalkTrainer.Scenario levelScenario = TeamTalkTrainer.build(
                matchWithShots(level), sampleWithBench());
        assertNotNull(levelScenario);
        assertEquals("", TeamTalkTrainer.secondHalfXgLeader(levelScenario));
    }

    @Test
    public void xgFormattingIsStable() {
        assertEquals("0.78", TeamTalkTrainer.formatXg(0.7835));
        assertEquals("0.00", TeamTalkTrainer.formatXg(0.0));
        assertEquals("+0.48", TeamTalkTrainer.signedXg(0.48));
        assertEquals("−0.48", TeamTalkTrainer.signedXg(-0.48));
        assertEquals("0.00", TeamTalkTrainer.signedXg(0.001));
    }

    @Test
    public void halfTimeScoreIsTheRecordedTwoOne() {
        assertEquals(2, TeamTalkTrainer.HALF_TIME_HOME_GOALS);
        assertEquals(1, TeamTalkTrainer.HALF_TIME_AWAY_GOALS);
    }
}
