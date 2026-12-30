package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

/** Wyscout open-data match index, using records in the layout of matches_England.json. */
@RunWith(RobolectricTestRunner.class)
public class WyscoutMatchIndexTest {

    private static final String ENGLAND = "[{\"status\":\"Played\",\"gameweek\":38,"
            + "\"dateutc\":\"2018-05-13 14:00:00\",\"winner\":1659,\"venue\":\"Turf Moor\","
            + "\"wyId\":2500089,\"label\":\"Burnley - AFC Bournemouth, 1 - 2\","
            + "\"date\":\"May 13, 2018 at 4:00:00 PM GMT+2\",\"competitionId\":364,"
            + "\"seasonId\":181150}]";

    private static final String WORLD_CUP = "[{\"status\":\"Played\",\"gameweek\":0,"
            + "\"dateutc\":\"2018-07-15 16:00:00\",\"wyId\":2058017,"
            + "\"label\":\"France - Croatia, 4 - 2\",\"competitionId\":28}]";

    @Test
    public void file_name_gives_the_competition() {
        assertEquals("Premier League", WyscoutMatchIndex.competitionFor("matches_England.json"));
        assertEquals("FIFA World Cup", WyscoutMatchIndex.competitionFor("matches_World_Cup.json"));
        assertEquals("La Liga", WyscoutMatchIndex.competitionFor("/x/matches_Spain.json"));
    }

    @Test
    public void league_record_is_read_with_season_week_teams_and_score() {
        List<IndexedMatch> m = WyscoutMatchIndex.parse(ENGLAND, "matches_England.json");
        assertEquals(1, m.size());
        IndexedMatch b = m.get(0);
        assertEquals("2018-05-13", b.date);
        assertEquals("Premier League", b.competition);
        assertEquals("2017/18", b.season);
        assertEquals("Matchweek 38", b.stage);
        assertEquals("Burnley", b.home);
        assertEquals("AFC Bournemouth", b.away);
        assertEquals(Integer.valueOf(1), b.homeScore);
        assertEquals(Integer.valueOf(2), b.awayScore);
    }

    @Test
    public void record_carries_an_open_event_source_with_the_wyscout_id() {
        SourceAvailability s = WyscoutMatchIndex.parse(ENGLAND, "matches_England.json").get(0).sources().get(0);
        assertEquals("wyscout", s.sourceId);
        assertEquals(SourceAvailability.Kind.EVENTS, s.kind);
        assertTrue(s.available);
        assertEquals("2500089", s.ref);
    }

    @Test
    public void tournament_season_is_the_year_and_has_no_matchweek() {
        IndexedMatch wc = WyscoutMatchIndex.parse(WORLD_CUP, "matches_World_Cup.json").get(0);
        assertEquals("2018", wc.season);
        assertEquals("", wc.stage);
        assertEquals("France", wc.home);
        assertEquals(Integer.valueOf(4), wc.homeScore);
    }

    @Test
    public void league_season_starts_in_july() {
        assertEquals("2017/18", WyscoutMatchIndex.leagueSeason("2018-05-13"));
        assertEquals("2018/19", WyscoutMatchIndex.leagueSeason("2018-08-01"));
    }

    @Test
    public void unplayed_or_broken_records_are_skipped_or_unscored() {
        String json = "[{\"wyId\":1,\"label\":\"A - B, 0 - 0\",\"dateutc\":\"2019-01-01 12:00:00\","
                + "\"status\":\"Postponed\"},{\"label\":\"no id\",\"dateutc\":\"2019-01-01 12:00:00\"}]";
        List<IndexedMatch> m = WyscoutMatchIndex.parse(json, "matches_Italy.json");
        assertEquals(1, m.size());
        assertNull(m.get(0).homeScore);
        assertFalse(WyscoutMatchIndex.parse("not json", "matches_Italy.json").size() > 0);
    }
}
