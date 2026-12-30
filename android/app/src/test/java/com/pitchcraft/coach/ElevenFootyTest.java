package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 11footy: CSV parsing, layer priority, and the import — fixtures mirror the real VDF 1
 * columns (README + VESTA_DATA_FORMAT.md), verified live 5 Dec 2026.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ElevenFootyTest {

    static final String FORMAT_VERSION = "format_version,built_at,part\n"
            + "1,2026-11-10,england.premier-league\n";

    static final String TEAMS = "team_id,name,short_name\n"
            + "1,Arsenal,ARS\n"
            + "2,\"Chelsea, FC\",CHE\n"
            + "3,Manchester City,MCI\n";

    static final String PLAYERS = "player_id,name,short_name\n"
            + "101,Bukayo Saka,Saka\n"
            + "102,Erling Haaland,Haaland\n";

    static final String MATCHES = "match_id,season_id,competition_code,competition_name,stage,"
            + "local_date,home_team_id,away_team_id,status,home_goals,away_goals\n"
            + "m1,2023,ENG-PL,Premier League,Regular Season,2023-08-12,1,2,played,1,0\n"
            + "m2,2023,ENG-PL,Premier League,Regular Season,2023-08-19,3,1,scheduled,,\n"
            + "m3,2023,ENG-PL,Premier League,Regular Season,2023-08-26,2,3,played,1,1\n";

    static final String SHOTS = "shot_id,match_id,team_id,player_id,assist_player_id,period,minute,"
            + "added_minute,x_m,y_m,goal_mouth_y,result,situation,body_part,is_penalty,"
            + "distance_m,angle_degrees,zone,zone_side,layer,also_in_commentary,xg\n"
            + "s1,m1,1,101,,1,23,0,95.0,34.0,34.0,goal,open_play,right_foot,false,12.0,25.0,,,tracked,,0.35\n"
            + "s2,m1,1,101,,1,55,0,80.0,20.0,20.0,saved,open_play,right_foot,false,25.0,10.0,,,,tracked,,0.08\n"
            + "s3,m1,2,999,,2,70,0,90.0,40.0,40.0,blocked,corner,head,false,15.0,20.0,,,tracked,,0.12\n"
            + "s4,m3,2,102,,1,10,0,105.0,34.0,34.0,goal,penalty,right_foot,true,11.0,30.0,,,tracked,,0.79\n";

    static final String EVENTS = "event_id,match_id,sequence,period,minute,added_minute,clock_seconds,"
            + "wall_clock_utc,kind,detail,team_id,related_team_id,player_id,related_player_id,"
            + "shot_id,score_home_after,score_away_after,layer\n"
            + "e1,m1,1,1,23,0,1380,,goal,,1,,101,,,s1,1,0,summary\n"
            + "e2,m1,2,1,40,0,2400,,yellow_card,,2,,102,,,1,0,summary\n"
            + "e3,m1,3,2,60,0,3600,,yellow_card,,1,,101,,,1,0,play_by_play\n"
            + "e4,m1,4,2,61,0,3660,,red_card,,2,,102,,,1,0,correction\n";

    @Test
    public void csvHandlesQuotesAndCommas() {
        List<String[]> rows = ElevenFooty.parseCsv("a,b\n\"x,y\",2\r\n3,4\n");
        assertEquals(3, rows.size());
        assertEquals("x,y", rows.get(1)[0]);
        assertEquals("2", rows.get(1)[1]);
        assertEquals("4", rows.get(2)[1]);
        // Quoted field inside the teams fixture: "Chelsea, FC" stays one field.
        Map<String, String> teams = ElevenFooty.parseTeams(TEAMS);
        assertEquals("Chelsea, FC", teams.get("2"));
    }

    @Test
    public void formatVersionCarriesSnapshotDate() {
        ElevenFooty.Snapshot s = ElevenFooty.parseFormatVersion(FORMAT_VERSION);
        assertEquals("1", s.formatVersion);
        assertEquals("2026-11-10", s.builtAt);
        assertEquals("england.premier-league", s.part);
        assertEquals("Dataset from 2026-11-10", ElevenFooty.snapshotLabel(s));
        assertEquals("", ElevenFooty.snapshotLabel(new ElevenFooty.Snapshot()));
    }

    @Test
    public void parsesMatchesAndResults() {
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(MATCHES);
        assertEquals(3, ms.size());
        assertTrue(ms.get(0).isResult());
        assertFalse(ms.get(1).isResult());
        assertEquals(Integer.valueOf(1), ms.get(0).homeGoals);
        assertNull(ms.get(1).homeGoals);
    }

    @Test
    public void searchFindsTeamsByName() {
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(MATCHES);
        Map<String, String> teams = ElevenFooty.parseTeams(TEAMS);
        assertEquals(2, ElevenFooty.search(ms, teams, "arsenal").size());
        assertEquals(1, ElevenFooty.search(ms, teams, "chelsea 2023-08-12").size());
        assertEquals(0, ElevenFooty.search(ms, teams, "liverpool").size());
    }

    @Test
    public void cardsReadOneLayerOnly() {
        // correction exists for m1, so only the correction card is read — not summary's
        // yellow and not play_by_play's yellow. The summary goal row is ignored (goals
        // come from the shots table, never from match_events).
        List<ElevenFooty.CardEvent> cards = ElevenFooty.parseCards(EVENTS, "m1");
        assertEquals(1, cards.size());
        assertEquals("red_card", cards.get(0).kind);
        assertEquals("correction", cards.get(0).layer);
    }

    @Test
    public void importNormalisesAndFlipsAwayShots() {
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(MATCHES);
        List<ElevenFooty.Shot> shots = ElevenFooty.shotsFor(ElevenFooty.parseShots(SHOTS), "m1");
        ElevenFooty.ImportResult r = ElevenFooty.importMatch(ms.get(0), shots,
                ElevenFooty.parseCards(EVENTS, "m1"),
                ElevenFooty.parseTeams(TEAMS), ElevenFooty.parsePlayers(PLAYERS),
                ElevenFooty.parseFormatVersion(FORMAT_VERSION));
        assertNull(r.refusal);
        assertNotNull(r.match);
        assertEquals(1, r.goalCount);
        assertFalse(r.scoreMismatch);
        assertEquals(3, r.shotCount);
        assertEquals(1, r.cardCount);
        StatsBombStore.Match m = r.match;
        assertEquals("Arsenal", m.homeTeam);
        assertEquals("Chelsea, FC", m.awayTeam);
        assertEquals(Integer.valueOf(1), m.homeScore);
        // Home shot at x_m=95 -> 95*120/105 = 108.57, not flipped.
        StatsBombStore.Event home = m.events.get(0);
        assertEquals("Shot", home.type);
        assertEquals("Goal", home.outcome);
        assertEquals(108.57, home.x, 0.01);
        assertEquals(40.0, home.y, 0.01);
        assertEquals(0.35, home.xg, 0.001);
        assertEquals("Bukayo Saka", home.player);
        // Away shot at x_m=90 -> 102.86, then flipped -> 17.14. Unknown player -> blank.
        StatsBombStore.Event away = m.events.get(2);
        assertEquals("Chelsea, FC", away.team);
        assertEquals(17.14, away.x, 0.01);
        assertEquals("", away.player);
        // Card event is present with its kind as the outcome.
        StatsBombStore.Event card = m.events.get(3);
        assertEquals("Card", card.type);
        assertEquals("red_card", card.outcome);
    }

    @Test
    public void importRecordsScoreMismatchWithoutInventingGoals() {
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(MATCHES);
        // m3 is 1-1 but has only one shot-goal in the fixture.
        List<ElevenFooty.Shot> shots = ElevenFooty.shotsFor(ElevenFooty.parseShots(SHOTS), "m3");
        ElevenFooty.ImportResult r = ElevenFooty.importMatch(ms.get(2), shots,
                ElevenFooty.parseCards(EVENTS, "m3"),
                ElevenFooty.parseTeams(TEAMS), ElevenFooty.parsePlayers(PLAYERS),
                ElevenFooty.parseFormatVersion(FORMAT_VERSION));
        assertNull(r.refusal);
        assertTrue(r.scoreMismatch);
        assertEquals(1, r.goalCount);
        // Exactly one goal event — no invented second goal to match the 1-1 score.
        int goals = 0;
        for (StatsBombStore.Event e : r.match.events) if ("Goal".equals(e.outcome)) goals++;
        assertEquals(1, goals);
    }

    @Test
    public void importRefusesUnfinishedOrEmptyMatches() {
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(MATCHES);
        ElevenFooty.ImportResult scheduled = ElevenFooty.importMatch(ms.get(1),
                ElevenFooty.parseShots(SHOTS), null,
                ElevenFooty.parseTeams(TEAMS), ElevenFooty.parsePlayers(PLAYERS), null);
        assertNotNull(scheduled.refusal);
        ElevenFooty.ImportResult empty = ElevenFooty.importMatch(ms.get(0),
                new java.util.ArrayList<ElevenFooty.Shot>(), null,
                ElevenFooty.parseTeams(TEAMS), ElevenFooty.parsePlayers(PLAYERS), null);
        assertNotNull(empty.refusal);
    }

    @Test
    public void latestTagAndPartUrl() {
        assertEquals("11footy-2026-11-10",
                ElevenFooty.latestTag("{\"tag_name\":\"11footy-2026-11-10\"}"));
        assertEquals("https://github.com/fm-devlab/11footy-dataset/releases/download/"
                        + "11footy-2026-11-10/england.premier-league.csv.zip",
                ElevenFooty.partDownloadUrl("11footy-2026-11-10", "england.premier-league"));
        assertEquals("", ElevenFooty.latestTag("nope"));
    }
}
