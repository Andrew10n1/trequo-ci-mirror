package com.pitchcraft.coach;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** OpenFootball fixture parsing, using lines in the layout of openfootball/champions-league. */
public class OpenFootballFixturesTest {

    private static final String CL = String.join("\n",
            "= UEFA Champions League 2018/19",
            "",
            "# Date       Tue Sep 18 2018 - Sat Jun 1 2019 (256d)",
            "",
            "▪ Group A",
            "  Tue Sep 18 2018",
            "    21:00  AS Monaco (FRA)         v Atlético Madrid (ESP)    1-2 (1-2)",
            "           Club Brugge KV (BEL)    v Borussia Dortmund (GER)  0-1 (0-0)",
            "  Wed Oct 3",
            "    21:00  Borussia Dortmund (GER) v AS Monaco (FRA)          3-0 (0-0)",
            "» Round of 16",
            "  Tue Feb 19",
            "    21:00  Manchester City (ENG)   v Liverpool FC (ENG)",
            "  Tue Jan 15 2019",
            "    21:00  Real Madrid (ESP)       v Ajax (NED)               2-1 aet");

    @Test
    public void reads_competition_season_and_stage() {
        List<IndexedMatch> m = OpenFootballFixtures.parse(CL);
        assertEquals(5, m.size());
        assertEquals("UEFA Champions League", m.get(0).competition);
        assertEquals("2018/19", m.get(0).season);
        assertEquals("Group A", m.get(0).stage);
        assertEquals("Round of 16", m.get(3).stage);
    }

    @Test
    public void reads_first_match_with_full_time_score_and_no_country_codes() {
        IndexedMatch first = OpenFootballFixtures.parse(CL).get(0);
        assertEquals("2018-09-18", first.date);
        assertEquals("AS Monaco", first.home);
        assertEquals("Atlético Madrid", first.away);
        assertEquals(Integer.valueOf(1), first.homeScore);
        assertEquals(Integer.valueOf(2), first.awayScore);
    }

    @Test
    public void reads_a_second_match_on_a_column_line_with_the_same_date() {
        IndexedMatch second = OpenFootballFixtures.parse(CL).get(1);
        assertEquals("2018-09-18", second.date);
        assertEquals("Club Brugge KV", second.home);
        assertEquals("Borussia Dortmund", second.away);
        assertEquals(Integer.valueOf(0), second.homeScore);
    }

    @Test
    public void year_is_inferred_from_the_season_and_rolls_over_in_january() {
        List<IndexedMatch> m = OpenFootballFixtures.parse(CL);
        assertEquals("2018-10-03", m.get(2).date);
        assertEquals("2019-01-15", m.get(4).date);
    }

    @Test
    public void unplayed_match_keeps_its_date_and_has_no_score() {
        IndexedMatch unplayed = OpenFootballFixtures.parse(CL).get(3);
        assertEquals("2019-02-19", unplayed.date);
        assertEquals("Manchester City", unplayed.home);
        assertEquals("Liverpool FC", unplayed.away);
        assertNull(unplayed.homeScore);
        assertNull(unplayed.awayScore);
    }

    @Test
    public void extra_time_suffix_does_not_stop_the_score_being_read() {
        IndexedMatch r16 = OpenFootballFixtures.parse(CL).get(4);
        assertEquals(Integer.valueOf(2), r16.homeScore);
        assertEquals(Integer.valueOf(1), r16.awayScore);
    }

    @Test
    public void single_year_title_uses_that_year() {
        assertEquals("2018", OpenFootballFixtures.seasonOf("FIFA World Cup 2018"));
        assertEquals("2018-07-15", OpenFootballFixtures.isoDate("Jul", "15", null, "2018"));
    }

    @Test
    public void blank_or_garbage_input_is_empty_not_an_error() {
        assertTrue(OpenFootballFixtures.parse(null).isEmpty());
        assertTrue(OpenFootballFixtures.parse("hello\nworld").isEmpty());
    }
}
