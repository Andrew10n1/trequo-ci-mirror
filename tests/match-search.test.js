/* Match search-and-import JS mirror tests (5 Dec 2026). Unit scope: the parsers,
 * normaliser and search in js/match-search.js only — no network, no DOM, no device.
 * Fixtures mirror the real shapes verified live 5 Dec 2026 (StatsBomb catalogue files,
 * API-Football / football-data.org responses, YouTube search.list, 11footy VDF 1 CSVs). */
const { test } = require("node:test");
const assert = require("node:assert");

const MS = new Function(
  require("node:fs").readFileSync(require("node:path").join(__dirname, "..", "js", "match-search.js"), "utf8")
  + "\nreturn MatchSearch;"
)();

test("pitch: 11footy goal centre maps to the model goal", () => {
  assert.deepEqual(MS.from11Footy(105, 34), [120, 40]);
  assert.deepEqual(MS.from11Footy(52.5, 34), [60, 40]);
  assert.deepEqual(MS.from11Footy(0, 0), [0, 0]);
  assert.deepEqual(MS.flip(90, 10), [30, 70]);
  assert.deepEqual(MS.toFixed(90, 10, true), [30, 70]);
  assert.deepEqual(MS.toFixed(90, 10, false), [90, 10]);
  assert.deepEqual(MS.fromStatsBomb(60, 40), [60, 40]);
  assert.deepEqual(MS.scale100(100, 50), [120, 40]);
});

test("statsbomb: competitions and matches parse, search is token-AND", () => {
  const comps = MS.parseCompetitions(JSON.stringify([
    { competition_id: 43, season_id: 3, country_name: "International", competition_name: "FIFA World Cup", competition_gender: "male", competition_youth: false, competition_international: true, season_name: "2018", match_available: "2024-06-13" },
    { competition_id: 0, season_id: 0, competition_name: "" },
  ]));
  assert.equal(comps.length, 1);
  assert.equal(comps[0].competitionName, "FIFA World Cup");
  const ms = MS.parseCatalogueMatches(JSON.stringify([
    { match_id: 8658, match_date: "2018-07-15", competition: { competition_id: 43, competition_name: "FIFA World Cup" }, season: { season_id: 3, season_name: "2018" }, home_team: { home_team_name: "France" }, away_team: { away_team_name: "Croatia" }, home_score: 4, away_score: 2, match_status: "available", competition_stage: { name: "Final" }, stadium: { name: "Luzhniki Stadium" } },
    { match_id: 1, match_date: "2018-07-10", competition: { competition_id: 43, competition_name: "FIFA World Cup" }, season: { season_id: 3, season_name: "2018" }, home_team: { home_team_name: "France" }, away_team: { away_team_name: "Belgium" }, match_status: "not_available" },
  ]));
  assert.equal(ms.length, 2);
  assert.equal(ms[0].hasData, true);
  assert.equal(ms[1].hasData, false);
  assert.equal(MS.searchCatalogueMatches(ms, "croatia final").length, 1);
  assert.equal(MS.searchCatalogueMatches(ms, "france").length, 2);
  assert.equal(MS.searchCatalogueMatches(ms, "").length, 2);
  assert.equal(MS.matchesUrl(43, 3), "https://raw.githubusercontent.com/hudl/open-data/master/data/matches/43/3.json");
  assert.equal(MS.parseCompetitions("nope").length, 0);
});

test("fixtures: api-football and football-data.org parse", () => {
  const af = MS.parseApiFootball(JSON.stringify({
    response: [{
      fixture: { id: 1208138, date: "2026-06-11T17:00:00+00:00", venue: { name: "MetLife Stadium" }, status: { long: "Match Finished", short: "FT" } },
      league: { id: 1, name: "World Cup", season: 2026, round: "Group Stage - 1" },
      teams: { home: { name: "Mexico" }, away: { name: "South Africa" } },
      goals: { home: 2, away: 1 },
    }],
  }));
  assert.equal(af.length, 1);
  assert.equal(af[0].date, "2026-06-11");
  assert.equal(af[0].finished, true);
  assert.equal(af[0].homeScore, 2);
  const fd = MS.parseFootballData(JSON.stringify({
    matches: [{
      id: 502234, utcDate: "2026-08-15T16:30:00Z", status: "FINISHED", stage: "REGULAR_SEASON",
      homeTeam: { name: "Arsenal FC" }, awayTeam: { name: "Manchester City FC" },
      score: { fullTime: { home: 2, away: 0 } },
      competition: { name: "Premier League" }, season: { startDate: "2026-08-01" },
    }],
  }));
  assert.equal(fd.length, 1);
  assert.equal(fd[0].season, "2026");
  assert.equal(MS.searchFixtures(fd, "arsenal").length, 1);
  assert.equal(MS.searchFixtures(fd, "arsenal chelsea").length, 0);
  assert.equal(MS.parseApiFootball("{}").length, 0);
});

test("youtube: search parses videos only, quota and 30-day rule", () => {
  const found = MS.parseVideoSearch(JSON.stringify({
    items: [
      { id: { kind: "youtube#video", videoId: "dQw4w9WgXcQ" }, snippet: { title: "France 4-2 Croatia | Highlights", channelTitle: "FIFA" } },
      { id: { kind: "youtube#channel", channelId: "UCxxx" }, snippet: { title: "A channel" } },
      { id: { kind: "youtube#video", videoId: "short" }, snippet: { title: "Bad id" } },
    ],
  }), 1000);
  assert.equal(found.length, 1);
  assert.equal(found[0].youtubeId, "dQw4w9WgXcQ");
  assert.equal(found[0].fetchedAtMs, 1000);
  assert.equal(MS.parseUploadsPlaylistId(JSON.stringify({ items: [{ contentDetails: { relatedPlaylists: { uploads: "UU123" } } }] })), "UU123");
  assert.equal(MS.YOUTUBE_QUOTA_SEARCH, 100);
  assert.equal(MS.YOUTUBE_QUOTA_READ, 1);
  assert.equal(MS.quotaLeft(100), 9900);
  assert.equal(MS.videoExpired(0, Date.now()), true);
  assert.equal(MS.videoExpired(Date.now() - 1000, Date.now()), false);
  assert.equal(MS.videoExpired(Date.now() - MS.YOUTUBE_MAX_AGE_MS - 1, Date.now()), true);
});

test("11footy: csv, matches, shots, goals-only rule", () => {
  const rows = MS.parseCsv("a,b\n\"x,y\",2\r\n3,4\n");
  assert.equal(rows.length, 3);
  assert.equal(rows[1][0], "x,y");
  const ms = MS.parseFootyMatches(
    "match_id,season_id,competition_code,competition_name,stage,local_date,home_team_id,away_team_id,status,home_goals,away_goals\n"
    + "m1,2023,ENG-PL,Premier League,Regular Season,2023-08-12,1,2,played,1,0\n"
    + "m2,2023,ENG-PL,Premier League,Regular Season,2023-08-19,3,1,scheduled,,\n");
  assert.equal(ms.length, 2);
  assert.equal(ms[0].isResult, true);
  assert.equal(ms[1].isResult, false);
  const shots = MS.parseFootyShots(
    "shot_id,match_id,team_id,player_id,assist_player_id,period,minute,added_minute,x_m,y_m,goal_mouth_y,result,situation,body_part,is_penalty,distance_m,angle_degrees,zone,zone_side,layer,also_in_commentary,xg\n"
    + "s1,m1,1,101,,1,23,0,95.0,34.0,34.0,goal,open_play,right_foot,false,12.0,25.0,,,tracked,,0.35\n"
    + "s2,m1,1,101,,1,55,0,80.0,20.0,20.0,saved,open_play,right_foot,false,25.0,10.0,,,tracked,,0.08\n");
  assert.equal(shots.length, 2);
  assert.equal(shots[0].xg, 0.35);
  assert.equal(MS.footyGoalCount(shots), 1);
  assert.equal(MS.footyScoreMismatch(ms[0], shots), false);
  assert.equal(MS.footyScoreMismatch(ms[0], shots.slice(0, 0)), true);
  assert.equal(
    MS.partDownloadUrl("11footy-2026-11-10", "england.premier-league"),
    "https://github.com/fm-devlab/11footy-dataset/releases/download/11footy-2026-11-10/england.premier-league.csv.zip");
  assert.equal(MS.latestTag(JSON.stringify({ tag_name: "11footy-2026-11-10" })), "11footy-2026-11-10");
});

test("statsbomb: real away_team_name shape parses (regression) + richer metadata", () => {
  const ms = MS.parseCatalogueMatches(JSON.stringify([
    { match_id: 8658, match_date: "2018-07-15", kick_off: "18:00:00.000", match_week: 7,
      competition: { competition_id: 43, competition_name: "FIFA World Cup", country_name: "International" },
      season: { season_id: 3, season_name: "2018" },
      home_team: { home_team_id: 771, home_team_name: "France", managers: [{ name: "Didier Deschamps" }] },
      away_team: { away_team_id: 785, away_team_name: "Croatia", managers: [{ name: "Zlatko Dalic" }] },
      home_score: 4, away_score: 2, match_status: "available",
      competition_stage: { name: "Final" }, stadium: { name: "Luzhniki Stadium" },
      referee: { name: "Nestor Pitana" }, last_updated: "2024-06-13" },
  ]));
  assert.equal(ms.length, 1);
  assert.equal(ms[0].awayTeam, "Croatia");
  assert.equal(ms[0].homeManager, "Didier Deschamps");
  assert.equal(ms[0].referee, "Nestor Pitana");
  assert.equal(MS.searchCatalogueMatches(ms, "dalic").length, 1);
  assert.equal(MS.lineupsUrl(8658), "https://raw.githubusercontent.com/hudl/open-data/master/data/lineups/8658.json");
});

test("coverage honesty: shippable catalogues, amber/excluded, no any-match claim", () => {
  assert.equal(MS.SHIPPABLE_CATALOGUES.reduce((n, c) => n + c.matches, 0), 1958);
  assert.equal(MS.provenanceFor("wyscout").shippable, true);
  assert.match(MS.provenanceFor("wyscout").attribution, /CC BY 4\.0/);
  assert.equal(MS.provenanceFor("statsbomb").shippable, false);
  assert.equal(MS.provenanceFor("metrica").shippable, false);
  assert.match(MS.coverageLine(), /does not cover every match/);
  assert.equal(MS.guidedNextStep({ hasEvents: true }).step, "analyse");
  assert.equal(MS.guidedNextStep({}).step, "unavailable");
  assert.match(MS.guidedNextStep({ hasScoresOnly: true }).detail, /do not read tactics/);
});

test("retry/cache policy: transient only, snapshots never live", () => {
  assert.equal(MS.isRetryableStatus(0), true);
  assert.equal(MS.isRetryableStatus(429), true);
  assert.equal(MS.isRetryableStatus(404), false);
  assert.ok(MS.retryDelayMs(3) > MS.retryDelayMs(0));
  assert.match(MS.cacheLabel(0, 1000), /Not cached/);
  assert.match(MS.cacheLabel(1000, 1000 + 2 * 3600 * 1000), /stale/);
});
