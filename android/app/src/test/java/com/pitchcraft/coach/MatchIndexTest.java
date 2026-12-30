package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Merging, search and availability in the match index, with hand-checked answers. */
@RunWith(RobolectricTestRunner.class)
public class MatchIndexTest {

    /** StatsBomb catalogue: one Champions League match with events, one without. */
    private static final String STATSBOMB_CL = "["
            + "{\"match_id\":8658,\"match_date\":\"2018-09-18\",\"kick_off\":\"21:00:00.000\","
            + "\"competition\":{\"competition_id\":16,\"country_name\":\"Europe\",\"competition_name\":\"Champions League\"},"
            + "\"season\":{\"season_id\":4,\"season_name\":\"2018/2019\"},"
            + "\"home_team\":{\"home_team_id\":1,\"home_team_name\":\"AS Monaco\"},"
            + "\"away_team\":{\"away_team_id\":2,\"away_team_name\":\"Atlético Madrid\"},"
            + "\"home_score\":1,\"away_score\":2,\"match_status\":\"available\","
            + "\"competition_stage\":{\"name\":\"Group Stage\"}},"
            + "{\"match_id\":9999,\"match_date\":\"2018-09-19\","
            + "\"competition\":{\"competition_id\":16,\"competition_name\":\"Champions League\"},"
            + "\"season\":{\"season_id\":4,\"season_name\":\"2018/2019\"},"
            + "\"home_team\":{\"home_team_name\":\"Juventus\"},"
            + "\"away_team\":{\"away_team_name\":\"Valencia\"},"
            + "\"match_status\":\"unavailable\"}]";

    private static final String OPENFOOTBALL_CL = String.join("\n",
            "= UEFA Champions League 2018/19",
            "▪ Group A",
            "  Tue Sep 18 2018",
            "    21:00  AS Monaco (FRA)  v Atlético Madrid (ESP)  1-2 (1-2)",
            "  Wed Oct 3",
            "    21:00  Borussia Dortmund (GER) v AS Monaco (FRA)  3-0 (0-0)");

    private static final String WYSCOUT_PL = "[{\"wyId\":7,\"status\":\"Played\","
            + "\"dateutc\":\"2018-05-13 14:00:00\",\"label\":\"Burnley - AFC Bournemouth, 1 - 2\"}]";

    private static MatchIndex sampleIndex() {
        List<IndexedMatch> statsBomb = StatsBombMatchIndex.fromCatalogue(
                StatsBombCatalogue.parseMatches(STATSBOMB_CL));
        List<IndexedMatch> open = OpenFootballFixtures.parse(OPENFOOTBALL_CL);
        List<IndexedMatch> wyscout = WyscoutMatchIndex.parse(WYSCOUT_PL, "matches_England.json");
        return MatchIndex.build(Arrays.asList(statsBomb, open, wyscout, ClubLinkMatches.all()));
    }

    @Test
    public void teams_are_the_same_across_sources_despite_accents_and_country_codes() {
        assertEquals(IndexedMatch.teamKey("AS Monaco (FRA)"), IndexedMatch.teamKey("Monaco"));
        assertEquals(IndexedMatch.teamKey("Atlético Madrid"), IndexedMatch.teamKey("Atletico Madrid"));
        assertFalse(IndexedMatch.teamKey("Monaco").equals(IndexedMatch.teamKey("Juventus")));
    }

    @Test
    public void same_fixture_from_two_sources_merges_into_one_match_with_both_sources() {
        MatchIndex index = sampleIndex();
        List<IndexedMatch> hits = index.search(query("monaco atlético"));
        assertEquals(1, hits.size());
        IndexedMatch m = hits.get(0);
        assertEquals(IndexedMatch.Level.EVENTS, m.level());
        assertEquals(2, m.sources().size());
        assertEquals("Champions League", m.competition);
        assertEquals("2018/19", m.season);
    }

    @Test
    public void a_day_of_time_zone_difference_still_merges_and_keeps_the_first_date() {
        IndexedMatch late = new IndexedMatch("2018-09-17", "Champions League", "2018/19", "",
                "AS Monaco", "Atlético Madrid", 1, 2);
        late.addSource(new SourceAvailability("statsbomb", SourceAvailability.Kind.EVENTS, true,
                "8658", "", "Open event data"));
        MatchIndex index = MatchIndex.build(Arrays.asList(
                OpenFootballFixtures.parse(OPENFOOTBALL_CL), Arrays.asList(late)));
        assertEquals(2, index.all().size());
        IndexedMatch m = index.search(query("monaco atlético")).get(0);
        assertEquals("2018-09-18", m.date);
        assertEquals(2, m.sources().size());
    }

    @Test
    public void unplayed_statsbomb_entry_is_listed_but_marked_not_available() {
        MatchIndex index = sampleIndex();
        IndexedMatch valencia = index.search(query("valencia")).get(0);
        assertEquals(IndexedMatch.Level.NONE, valencia.level());
        SourceAvailability sb = valencia.sources().get(0);
        assertFalse(sb.available);
        assertTrue(sb.note.contains("no event data"));
        assertEquals("No data in the catalogues. Next: guided video-only analysis, "
                + "official clip search, or import your own clip/data; no data will be invented.", valencia.plainStatus());
    }

    @Test
    public void search_is_and_across_words_and_matches_season_and_competition() {
        MatchIndex index = sampleIndex();
        assertEquals(3, index.search(query("champions league 2018/19")).size());
        assertEquals(0, index.search(query("champions league 2017/18")).size());
        assertEquals(1, index.search(query("premier league burnley")).size());
    }

    @Test
    public void zamalek_search_finds_the_club_match_with_links_and_no_date() {
        MatchIndex index = sampleIndex();
        List<IndexedMatch> hits = index.search(query("zamalek"));
        assertEquals(1, hits.size());
        IndexedMatch z = hits.get(0);
        assertEquals("", z.date);
        assertEquals(IndexedMatch.Level.LINK, z.level());
        assertEquals("No event data in the catalogues. Next: watch via the link, "
                + "start guided video-only analysis, or import your own clip.", z.plainStatus());
        assertTrue(z.attributions().get(0).contains("Koora Now"));
        assertTrue(z.attributions().get(0).contains("personal-use only"));
        assertTrue(z.attributions().get(1).startsWith("Link:"));
    }

    @Test
    public void date_range_filters_and_leaves_out_undated_matches() {
        MatchIndex index = sampleIndex();
        MatchIndex.Query q = new MatchIndex.Query();
        q.from = "2018-09-01";
        q.to = "2018-09-30";
        assertEquals(2, index.search(q).size());
        q.to = "2018-09-18";
        assertEquals(1, index.search(q).size());
        q.from = "";
        q.to = "";
        assertEquals(5, index.search(q).size());
    }

    @Test
    public void events_only_filter_and_latest_skip_link_and_undated_entries() {
        MatchIndex index = sampleIndex();
        MatchIndex.Query q = new MatchIndex.Query();
        q.eventsOnly = true;
        assertEquals(2, index.search(q).size());
        List<IndexedMatch> latest = index.latest(10);
        assertEquals(3, latest.size());
        assertEquals("2018-05-13", latest.get(2).date);
    }

    @Test
    public void competition_filter_is_substring_and_case_blind() {
        MatchIndex.Query q = new MatchIndex.Query();
        q.competition = "CHAMPIONS";
        assertEquals(3, sampleIndex().search(q).size());
    }

    @Test
    public void shift_date_crosses_month_and_year() {
        assertEquals("2019-01-01", MatchIndex.shiftDate("2018-12-31", 1));
        assertEquals("2018-02-28", MatchIndex.shiftDate("2018-03-01", -1));
        assertEquals("", MatchIndex.shiftDate("", 1));
    }

    @Test
    public void club_link_entry_has_no_scores_and_no_date() {
        IndexedMatch z = ClubLinkMatches.all().get(0);
        assertNull(z.homeScore);
        assertEquals("", z.date);
    }

    @Test
    public void season_labels_are_normalised() {
        assertEquals("2018/19", IndexedMatch.normaliseSeason("2018/2019"));
        assertEquals("2018/19", IndexedMatch.normaliseSeason(" 2018/19 "));
        assertEquals("2018", IndexedMatch.normaliseSeason("2018"));
    }

    private static MatchIndex.Query query(String text) {
        MatchIndex.Query q = new MatchIndex.Query();
        q.text = text;
        return q;
    }
}
