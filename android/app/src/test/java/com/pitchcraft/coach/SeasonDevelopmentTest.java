package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** Lane S5: development levers and week-to-week carry-over. */
public class SeasonDevelopmentTest {

    @Test public void youthWithMinutesAndRoleFitGrowsFasterThanBenched() {
        List<SeasonDevelopment.PlayerState> squad = SeasonDevelopment.defaultSquad();
        SeasonDevelopment.PlayerState played = squad.get(11); // Yusuf Demir, 20
        SeasonDevelopment.PlayerState benched = squad.get(17); // Milan Juric, 18
        double playedStart = played.rating;
        double benchedStart = benched.rating;
        for (int week = 0; week < 10; week++) {
            for (SeasonDevelopment.PlayerState p : squad) p.minutesLastWeek = 0;
            played.minutesLastWeek = 90;
            played.roleFit = 1.0;
            SeasonDevelopment.advanceWeek(squad, 2, 1, 1000L + week);
        }
        assertTrue(played.rating > playedStart + 0.5);
        assertTrue(played.rating - playedStart > benched.rating - benchedStart);
        assertEquals(900, played.minutesThisSeason);
        assertEquals(11, played.ratingHistory.size()); // start + 10 weeks
    }

    @Test public void ageingStarDeclinesAndSquarePegLosesMorale() {
        List<SeasonDevelopment.PlayerState> squad = SeasonDevelopment.defaultSquad();
        SeasonDevelopment.PlayerState veteran = squad.get(8); // Andres Vidal, 32
        double start = veteran.rating;
        double moraleStart = veteran.morale;
        for (int week = 0; week < 12; week++) {
            for (SeasonDevelopment.PlayerState p : squad) p.minutesLastWeek = 0;
            veteran.minutesLastWeek = 90;
            veteran.roleFit = 0.3; // played out of position
            veteran.injuryWeeksLeft = 0; // isolate decline/morale from injury rng
            SeasonDevelopment.advanceWeek(squad, 0, 2, 2000L + week);
            veteran.injuryWeeksLeft = 0;
        }
        assertTrue(veteran.rating < start);
        assertTrue(veteran.morale < moraleStart);
    }

    @Test public void injuryPersistsAcrossWeeksThenReturns() {
        List<SeasonDevelopment.PlayerState> squad = SeasonDevelopment.defaultSquad();
        SeasonDevelopment.PlayerState p = squad.get(0);
        p.injuryWeeksLeft = 2;
        p.minutesLastWeek = 90;
        List<SeasonDevelopment.WeekEvent> w1 =
                SeasonDevelopment.advanceWeek(squad, 1, 1, 7L);
        assertEquals(1, p.injuryWeeksLeft);
        assertEquals(0, p.minutesThisSeason); // injured weeks add no minutes
        List<SeasonDevelopment.WeekEvent> w2 =
                SeasonDevelopment.advanceWeek(squad, 1, 1, 8L);
        assertEquals(0, p.injuryWeeksLeft);
        boolean returned = false;
        for (SeasonDevelopment.WeekEvent e : w2) {
            if (e.playerId.equals(p.id) && e.kind.equals("return")) returned = true;
        }
        assertTrue(returned);
        assertTrue(w1.size() >= 0);
    }

    @Test public void youthShareAndEffectiveRating() {
        List<SeasonDevelopment.PlayerState> squad = SeasonDevelopment.defaultSquad();
        assertEquals(-1, SeasonDevelopment.youthMinutesShare(squad), 0.001);
        squad.get(17).minutesThisSeason = 450; // 18yo
        squad.get(8).minutesThisSeason = 450;  // 32yo
        assertEquals(0.5, SeasonDevelopment.youthMinutesShare(squad), 0.001);
        SeasonDevelopment.PlayerState p = squad.get(8);
        p.injuryWeeksLeft = 1;
        assertEquals(0, SeasonDevelopment.effectiveRating(p), 0.001);
        p.injuryWeeksLeft = 0;
        p.form = 2;
        assertTrue(SeasonDevelopment.effectiveRating(p) > p.rating);
    }
}
