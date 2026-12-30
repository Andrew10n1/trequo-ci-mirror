package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Step 1 of match search: FIND THE FIXTURE (5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §3.3).
 *
 * <p>One {@link Fixture} model whatever source found it. Source ids never match across sources;
 * cross-source matching is by (competition, date, home team, away team) only.
 *
 * <p>Two keyed APIs, both parsed tolerantly (unknown fields ignored, missing fields read as
 * empty — a shape drift degrades to "no results", never a crash):
 * <ul>
 *   <li>API-Football — base {@code https://v3.football.api-sports.io/}, key in the
 *       {@code x-apisports-key} header. Free tier 100 requests/day, all endpoints, no card,
 *       but seasons 2022-2024 only (verified with the owner's key 21 Dec 2026: the current
 *       2026 season returns a plan error) — archive on the free plan, fresh needs a paid
 *       current-season plan.
 *       Response shape verified live from the provider's own blog 5 Dec 2026:
 *       {@code "response": [{fixture: {id, referee, timezone, periods, venue, status: {long,
 *       short, ...}}, league: {id, name, country, ...}, teams: {home: {id, ...}, away: {...}},
 *       goals: {...}, score: {...}}]}. {@code status.short == "FT"} (long "Match Finished")
 *       means finished. No live call was made (no key yet) — see the class Javadoc on keys.</li>
 *   <li>football-data.org — base {@code https://api.football-data.org/v4}, key in the
 *       {@code X-Auth-Token} header. Free forever, 10 calls/minute, delayed scores, current
 *       season only, 13 competitions. Response verified via the provider's docs 5 Dec 2026:
 *       {@code {"matches": [{id, utcDate, status, homeTeam: {name}, awayTeam: {name},
 *       score: {fullTime: {home, away}}, competition: {name}, season: {...}}]}}.
 *       {@code status == "FINISHED"} means finished.</li>
 * </ul>
 *
 * <p>Keys: never in the binary. They come from {@link ApiKeyStore} (per-user settings) or the
 * search proxy (see api/match-search-proxy.js) at call time; this class never holds one.
 * Cache aggressively, never poll in a loop: API-Football's free tier is 100/day and the
 * provider warns bursting can get access blocked; football-data.org asks users not to poll
 * resources more often than they change.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner.
 */
final class FixtureSearch {
    /** API-Football free tier: 100 requests/day, all endpoints. */
    static final int API_FOOTBALL_DAILY_LIMIT = 100;
    /** football-data.org free tier: 10 requests/minute. */
    static final int FOOTBALL_DATA_PER_MINUTE = 10;

    static final class Fixture {
        String source = "";
        String sourceFixtureId = "";
        String homeTeam = "";
        String awayTeam = "";
        String competition = "";
        String season = "";
        String stage = "";
        /** ISO local date yyyy-MM-dd (API-Football: date part of fixture.date). */
        String date = "";
        Integer homeScore;
        Integer awayScore;
        /** True only when the source says the match is over. */
        boolean finished;
        String venue = "";

        String title() {
            return homeTeam + " v " + awayTeam;
        }

        String label() {
            String score = homeScore != null && awayScore != null
                    ? " " + homeScore + "–" + awayScore : "";
            String comp = competition.isEmpty() ? "" : " · " + competition
                    + (season.isEmpty() ? "" : " " + season)
                    + (stage.isEmpty() ? "" : ", " + stage);
            return title() + score + (date.isEmpty() ? "" : " · " + date) + comp;
        }

        /** Same fixture by the only cross-source identity: competition, date, both teams. */
        boolean sameFixture(Fixture other) {
            if (other == null) return false;
            return same(competition, other.competition) && same(date, other.date)
                    && homeTeam.equalsIgnoreCase(other.homeTeam)
                    && awayTeam.equalsIgnoreCase(other.awayTeam);
        }

        private static boolean same(String a, String b) {
            String x = a == null ? "" : a.trim();
            String y = b == null ? "" : b.trim();
            return !x.isEmpty() && x.equalsIgnoreCase(y);
        }
    }

    private FixtureSearch() {
    }

    /**
     * Free-text search over a fixture list. Every whitespace-separated token must appear
     * somewhere in "home v away date competition season stage" (AND). Empty query returns
     * the list. Never null, never throws.
     */
    static List<Fixture> search(List<Fixture> all, String query) {
        List<String> tokens = StatsBombCatalogue.tokens(query);
        List<Fixture> out = new ArrayList<>();
        if (all == null) return out;
        for (Fixture f : all) {
            if (f == null) continue;
            String hay = (f.homeTeam + " v " + f.awayTeam + " " + f.date + " "
                    + f.competition + " " + f.season + " " + f.stage).toLowerCase(Locale.ROOT);
            if (StatsBombCatalogue.matchesAll(hay, tokens)) out.add(f);
        }
        return out;
    }

    /** Fixtures on one ISO date. Never null. */
    static List<Fixture> onDate(List<Fixture> all, String dateIso) {
        List<Fixture> out = new ArrayList<>();
        if (all == null || dateIso == null) return out;
        for (Fixture f : all) if (f != null && dateIso.equals(f.date)) out.add(f);
        return out;
    }

    /** Fixtures of one team (either side), case-insensitive substring. Never null. */
    static List<Fixture> forTeam(List<Fixture> all, String team) {
        List<Fixture> out = new ArrayList<>();
        if (all == null || team == null || team.trim().isEmpty()) return out;
        String needle = team.trim().toLowerCase(Locale.ROOT);
        for (Fixture f : all) {
            if (f == null) continue;
            if (f.homeTeam.toLowerCase(Locale.ROOT).contains(needle)
                    || f.awayTeam.toLowerCase(Locale.ROOT).contains(needle)) out.add(f);
        }
        return out;
    }

    // ---- API-Football -------------------------------------------------------

    static final class ApiFootball {
        static final String BASE = "https://v3.football.api-sports.io";
        static final String KEY_HEADER = "x-apisports-key";

        // Exact catalogue IDs, verified 21 Dec 2026 with the owner's key
        // (the key itself is never in the app, repo or chat).
        static final int ZAMALEK_TEAM_ID = 1040;
        static final int EGYPT_PREMIER_LEAGUE_ID = 233;
        static final int CAF_CHAMPIONS_LEAGUE_ID = 12;
        static final int AFCON_LEAGUE_ID = 6;
        /** Free-plan season window, verified 21 Dec 2026. */
        static final int FREE_PLAN_FIRST_SEASON = 2022;
        static final int FREE_PLAN_LAST_SEASON = 2024;
        /** Provenance label for rows from this source; archive on free plan. */
        static final String PROVENANCE =
                "Fixtures/scores: API-Football (your key, season-labelled; "
                + "free plan seasons 2022-2024, not fresh)";

        /** True when the free plan can serve this season; fresh seasons cannot. */
        static boolean freePlanCoversSeason(int season) {
            return season >= FREE_PLAN_FIRST_SEASON && season <= FREE_PLAN_LAST_SEASON;
        }

        /**
         * The provider plan error in a response body, or "" when there is
         * none. API-Football can return HTTP 200 with a non-empty
         * {@code errors} field; a {@code plan} error means the season is
         * outside the key's plan and must be shown honestly, never as an
         * empty fresh catalogue.
         */
        static String planError(String json) {
            if (json == null || json.trim().isEmpty()) return "";
            try {
                JSONObject errors = new JSONObject(json.trim()).optJSONObject("errors");
                if (errors == null) return "";
                return errors.optString("plan", "");
            } catch (Exception e) {
                return "";
            }
        }

        private ApiFootball() {
        }

        static String fixturesUrl(int leagueId, int season, String fromIso, String toIso) {
            return BASE + "/fixtures?league=" + leagueId + "&season=" + season
                    + "&from=" + encode(fromIso) + "&to=" + encode(toIso);
        }

        static String fixturesByLeagueUrl(int leagueId, int season) {
            return BASE + "/fixtures?league=" + leagueId + "&season=" + season;
        }

        static String fixturesByTeamUrl(int teamId, int season) {
            return BASE + "/fixtures?team=" + teamId + "&season=" + season;
        }

        static String fixturesByDateUrl(String dateIso) {
            return BASE + "/fixtures?date=" + encode(dateIso);
        }

        /** D-05 catalogue entries the picker offers, by exact verified ID. */
        static final String[][] CATALOGUE = {
                {"team", String.valueOf(ZAMALEK_TEAM_ID), "Zamalek SC (team 1040)"},
                {"league", String.valueOf(EGYPT_PREMIER_LEAGUE_ID), "Egypt Premier League (233)"},
                {"league", String.valueOf(CAF_CHAMPIONS_LEAGUE_ID), "CAF Champions League (12)"},
                {"league", String.valueOf(AFCON_LEAGUE_ID), "Africa Cup of Nations (6)"}};

        static String catalogueUrl(String kind, int id, int season) {
            return "team".equals(kind) ? fixturesByTeamUrl(id, season)
                    : fixturesByLeagueUrl(id, season);
        }

        /** Plain plan-block message; never render a plan block as "no fixtures". */
        static String planBlockMessage(String planError, int season) {
            return "API-Football plan block for season " + season + ": " + planError
                    + " Free plan covers seasons " + FREE_PLAN_FIRST_SEASON + "-"
                    + FREE_PLAN_LAST_SEASON + " (100/day); pick one of those, or "
                    + "use the Koora fresh catalogue for current Egypt/CAF/Zamalek.";
        }

        static String fixtureUrl(long fixtureId) {
            return BASE + "/fixtures?id=" + fixtureId;
        }

        /** Parses a /fixtures response body. Envelope "response" array; anything else → empty. */
        static List<Fixture> parse(String json) {
            List<Fixture> out = new ArrayList<>();
            if (json == null || json.trim().isEmpty()) return out;
            try {
                JSONObject root = new JSONObject(json.trim());
                JSONArray arr = root.optJSONArray("response");
                if (arr == null) return out;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    Fixture f = new Fixture();
                    f.source = "api-football";
                    JSONObject fx = item.optJSONObject("fixture");
                    if (fx != null) {
                        f.sourceFixtureId = String.valueOf(fx.optLong("id", 0));
                        String dateTime = fx.optString("date", "");
                        f.date = dateTime.length() >= 10 ? dateTime.substring(0, 10) : "";
                        JSONObject venue = fx.optJSONObject("venue");
                        if (venue != null) f.venue = venue.optString("name", "");
                        JSONObject status = fx.optJSONObject("status");
                        if (status != null) {
                            String shortStatus = status.optString("short", "");
                            f.finished = "FT".equals(shortStatus)
                                    || "Match Finished".equals(status.optString("long", ""));
                        }
                    }
                    JSONObject league = item.optJSONObject("league");
                    if (league != null) {
                        f.competition = league.optString("name", "");
                        f.season = String.valueOf(league.optInt("season", 0));
                        if ("0".equals(f.season)) f.season = "";
                        f.stage = league.optString("round", "");
                    }
                    JSONObject teams = item.optJSONObject("teams");
                    if (teams != null) {
                        JSONObject home = teams.optJSONObject("home");
                        if (home != null) f.homeTeam = home.optString("name", "");
                        JSONObject away = teams.optJSONObject("away");
                        if (away != null) f.awayTeam = away.optString("name", "");
                    }
                    JSONObject goals = item.optJSONObject("goals");
                    if (goals != null) {
                        if (goals.has("home") && !goals.isNull("home")) f.homeScore = goals.optInt("home");
                        if (goals.has("away") && !goals.isNull("away")) f.awayScore = goals.optInt("away");
                    }
                    if (f.sourceFixtureId.isEmpty() || "0".equals(f.sourceFixtureId)
                            || f.homeTeam.isEmpty() || f.awayTeam.isEmpty()) continue;
                    out.add(f);
                }
            } catch (Exception e) {
                return new ArrayList<>();
            }
            return out;
        }
    }

    // ---- football-data.org --------------------------------------------------

    static final class FootballDataOrg {
        static final String BASE = "https://api.football-data.org/v4";
        static final String KEY_HEADER = "X-Auth-Token";
        /** Free-tier competitions (12), by code. */
        static final String[] FREE_COMPETITION_CODES = {"CL", "PL", "ELC", "BL1", "SA",
                "PD", "FL1", "DED", "PPL", "BSA", "WC", "EC"};

        private FootballDataOrg() {
        }

        static String matchesUrl(String dateFromIso, String dateToIso) {
            return BASE + "/matches?dateFrom=" + encode(dateFromIso)
                    + "&dateTo=" + encode(dateToIso);
        }

        static String competitionMatchesUrl(String code) {
            return BASE + "/competitions/" + encode(code) + "/matches";
        }

        static String teamMatchesUrl(int teamId) {
            return BASE + "/teams/" + teamId + "/matches";
        }

        /** Parses a /matches (or /competitions/{code}/matches) response body. */
        static List<Fixture> parse(String json) {
            List<Fixture> out = new ArrayList<>();
            if (json == null || json.trim().isEmpty()) return out;
            try {
                JSONObject root = new JSONObject(json.trim());
                JSONArray arr = root.optJSONArray("matches");
                if (arr == null) return out;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    Fixture f = new Fixture();
                    f.source = "football-data.org";
                    f.sourceFixtureId = String.valueOf(item.optLong("id", 0));
                    String utcDate = item.optString("utcDate", "");
                    f.date = utcDate.length() >= 10 ? utcDate.substring(0, 10) : "";
                    f.finished = "FINISHED".equals(item.optString("status", ""));
                    f.stage = item.optString("stage", "");
                    JSONObject comp = item.optJSONObject("competition");
                    if (comp != null) f.competition = comp.optString("name", "");
                    JSONObject season = item.optJSONObject("season");
                    if (season != null) {
                        String start = season.optString("startDate", "");
                        if (start.length() >= 4) f.season = start.substring(0, 4);
                    }
                    JSONObject home = item.optJSONObject("homeTeam");
                    if (home != null) f.homeTeam = home.optString("name", "");
                    JSONObject away = item.optJSONObject("awayTeam");
                    if (away != null) f.awayTeam = away.optString("name", "");
                    JSONObject score = item.optJSONObject("score");
                    if (score != null) {
                        JSONObject full = score.optJSONObject("fullTime");
                        if (full != null) {
                            if (full.has("home") && !full.isNull("home")) f.homeScore = full.optInt("home");
                            if (full.has("away") && !full.isNull("away")) f.awayScore = full.optInt("away");
                        }
                    }
                    if (f.sourceFixtureId.isEmpty() || "0".equals(f.sourceFixtureId)
                            || f.homeTeam.isEmpty() || f.awayTeam.isEmpty()) continue;
                    out.add(f);
                }
            } catch (Exception e) {
                return new ArrayList<>();
            }
            return out;
        }
    }

    private static String encode(String s) {
        if (s == null) return "";
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }
}
