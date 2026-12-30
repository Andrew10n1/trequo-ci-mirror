package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lane S5: table/cup progression and race arithmetic. Pure logic. */
public class SeasonCampaignTest {

    @Test public void defaultSeasonFixturesAreCompleteAndBalanced() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        assertEquals(12, s.clubs.size());
        int league = 0, cup = 0;
        Set<String> pairings = new HashSet<>();
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition == SeasonCampaign.Competition.LEAGUE) {
                league++;
                pairings.add(f.homeId + ">" + f.awayId);
            } else {
                cup++;
            }
        }
        assertEquals(132, league);            // 12 clubs, double round-robin
        assertEquals(132, pairings.size());   // every ordered pairing exactly once
        assertEquals(6, cup);                 // 12 clubs -> 6 first-round ties
        assertEquals(22, SeasonCampaign.leagueRoundsTotal(s));
    }

    @Test public void tableSortsByPointsThenGoalDifference() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        // Learner wins big, everyone else draws 0-0 in matchweek 1.
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition != SeasonCampaign.Competition.LEAGUE || f.round != 1) continue;
            if (f.homeId.equals("learner")) {
                SeasonCampaign.recordLeagueResult(s, f.id, 4, 0, 2.5, 0.4);
            } else if (f.awayId.equals("learner")) {
                SeasonCampaign.recordLeagueResult(s, f.id, 0, 4, 0.4, 2.5);
            } else {
                SeasonCampaign.recordLeagueResult(s, f.id, 0, 0, 1.0, 1.0);
            }
        }
        List<SeasonCampaign.TableRow> table = SeasonCampaign.table(s);
        assertEquals("learner", table.get(0).club.id);
        assertEquals(3, table.get(0).points);
        assertEquals(4, table.get(0).goalDifference());
        assertEquals('W', table.get(0).form.get(0).charValue());
        assertEquals(1, SeasonCampaign.positionOf(s, "learner"));
        assertEquals(SeasonCampaign.Zone.CHAMPION, SeasonCampaign.zoneFor(s, 1));
        assertEquals(SeasonCampaign.Zone.RELEGATION, SeasonCampaign.zoneFor(s, 12));
    }

    @Test public void cupNeedsSettlementAndAdvancesWinners() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        SeasonCampaign.Fixture first = null;
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition == SeasonCampaign.Competition.CUP) { first = f; break; }
        }
        assertNotNull(first);
        try {
            SeasonCampaign.recordCupResult(s, first.id, 1, 1, 0, 0, 0, 0, 1.2, 1.1);
            fail("level cup tie without shootout winner must be refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        // Extra-time winner.
        SeasonCampaign.recordCupResult(s, first.id, 1, 1, 1, 0, 0, 0, 1.8, 1.1);
        assertEquals("extra_time", first.settledBy);
        assertEquals(first.homeId, first.winnerId());
        // Finish the round: one shootout, rest settled in 90.
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition != SeasonCampaign.Competition.CUP || f.played) continue;
            if (f.awayId.equals("learner") || f.homeId.equals("learner")) {
                SeasonCampaign.recordCupResult(s, f.id, 0, 0, 0, 0, 4, 2, 1.0, 1.0);
                assertEquals("penalties", f.settledBy);
            } else {
                SeasonCampaign.recordCupResult(s, f.id, 2, 0, 0, 0, 0, 0, 1.5, 0.6);
            }
        }
        List<SeasonCampaign.Fixture> next = SeasonCampaign.advanceCup(s);
        assertEquals(3, next.size());
        assertEquals(2, next.get(0).round);
        assertEquals("Cup quarter-final", SeasonCampaign.cupRoundName(2, 6));
        assertEquals("Cup final", SeasonCampaign.cupRoundName(4, 2));
        // Unfinished round does not advance.
        assertTrue(SeasonCampaign.advanceCup(s).isEmpty());
    }

    @Test public void raceArithmeticIsHonest() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        // Learner loses every match 0-3; all other fixtures drawn.
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition != SeasonCampaign.Competition.LEAGUE) continue;
            if (f.homeId.equals("learner")) {
                SeasonCampaign.recordLeagueResult(s, f.id, 0, 3, 0.5, 2.2);
            } else if (f.awayId.equals("learner")) {
                SeasonCampaign.recordLeagueResult(s, f.id, 3, 0, 2.2, 0.5);
            } else {
                SeasonCampaign.recordLeagueResult(s, f.id, 1, 1, 1.1, 1.1);
            }
        }
        SeasonCampaign.RaceStatus race = SeasonCampaign.raceStatus(s, "learner");
        assertEquals(12, race.position);
        assertEquals(0, race.points);
        assertTrue(race.relegated);
        assertFalse(race.canStillWinTitle);
        assertTrue(race.headline.contains("Relegation is settled"));
        assertTrue(SeasonCampaign.seasonComplete(s));
        assertNull(SeasonCampaign.nextLearnerFixture(
                onlyLeaguePlayed(s)));
    }

    private SeasonCampaign.Season onlyLeaguePlayed(SeasonCampaign.Season s) {
        // Cup fixtures remain unplayed in the race test; next fixture would be
        // a cup tie, so verify league completion separately instead.
        for (SeasonCampaign.Fixture f : s.fixtures) {
            if (f.competition == SeasonCampaign.Competition.CUP && !f.played) {
                SeasonCampaign.recordCupResult(s, f.id, 1, 0, 0, 0, 0, 0, 1.0, 0.8);
            }
        }
        return s;
    }

    @Test public void modelledResultIsDeterministicAndSane() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        SeasonCampaign.Club strong = s.club("northgate");
        SeasonCampaign.Club weak = s.club("lowfield");
        int[] a = SeasonCampaign.modelledResult(strong, weak, 42L);
        int[] b = SeasonCampaign.modelledResult(strong, weak, 42L);
        assertEquals(a[0], b[0]);
        assertEquals(a[1], b[1]);
        assertTrue(a[0] >= 0 && a[0] <= 9 && a[1] >= 0 && a[1] <= 9);
    }

    @Test public void xgTotalsOnlyCountTrackedMatches() {
        SeasonCampaign.Season s = SeasonCampaign.defaultSeason("s1", "Test FC");
        SeasonCampaign.Fixture next = SeasonCampaign.nextLearnerFixture(s);
        assertNotNull(next);
        boolean home = next.homeId.equals("learner");
        SeasonCampaign.recordLeagueResult(s, next.id, 2, 1,
                home ? 1.9 : 0.7, home ? 0.7 : 1.9);
        double[] xg = SeasonCampaign.learnerXgTotals(s);
        assertEquals(1.9, xg[0], 0.001);
        assertEquals(0.7, xg[1], 0.001);
        assertEquals(1, (int) xg[2]);
    }
}
