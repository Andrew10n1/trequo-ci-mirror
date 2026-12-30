package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The StatsBomb open-data catalogue (match search-and-import, 5 Dec 2026): competitions →
 * seasons → matches, with free-text search over team names and dates.
 *
 * <p>Layout verified live 5 Dec 2026 against the real files (see
 * docs/match-search/search-design-2026-12-05.md): {@code data/competitions.json} is an array
 * of {competition_id, season_id, country_name, competition_name, competition_gender,
 * competition_youth, competition_international, season_name, match_updated,
 * match_available}; {@code data/matches/&lt;competitionId&gt;/&lt;seasonId&gt;.json} is an array
 * of {match_id, match_date, kick_off, competition{competition_id, country_name,
 * competition_name}, season{season_id, season_name}, home_team{home_team_id, home_team_name},
 * away_team{...}, home_score, away_score, match_status, match_week,
 * competition_stage{name}, stadium{name}, referee{name}}. Only {@code match_status ==
 * "available"} has event data to import.
 *
 * <p>Repo move (verified live 5 Dec 2026): the canonical repo is now
 * {@code github.com/hudl/open-data} (Hudl acquired StatsBomb); the old
 * {@code github.com/statsbomb/open-data} path redirects and both raw hosts serve
 * byte-identical content. New code uses the hudl host; the existing
 * {@code StatsBombRefresh.eventsUrl} (old host) still works via the redirect and is left alone.
 *
 * <p>Licence (verified live 5 Dec 2026 against LICENSE.pdf in hudl/open-data): the governing
 * document is the "StatsBomb Public Data User Agreement" (last updated 8 Sep 2023) —
 * non-commercial, attribution with the StatsBomb brand logo. NOT CC-BY 4.0 and NOT
 * CC BY-NC-SA 4.0: the state-of-the-art study's "CC BY-NC-SA 4.0" claim is wrong.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner. The JS mirror is js/match-search.js; the two must agree.
 */
final class StatsBombCatalogue {
    /** Canonical raw host (see the class Javadoc on the repo move). */
    static final String BASE = "https://raw.githubusercontent.com/hudl/open-data/master/data";
    static final String SOURCE = "StatsBomb Open Data";
    static final String SOURCE_URL = "https://github.com/hudl/open-data";
    /** Licence note shown where the import lives. */
    static final String LICENCE =
            "StatsBomb Open Data — StatsBomb Public Data User Agreement (non-commercial, "
            + "attribution with logo; no redistribution, no commercial use of the data or "
            + "derived analysis). Data: github.com/hudl/open-data.";
    /** Personal research under the StatsBomb agreement: fetch/cache/analyse
        on this device, attribution with logo. Not shippable/redistributable
        or commercial (incl. derived analysis) without written permission. */
    static final boolean SHIPPABLE = false;
    /** Plain-words honesty line: never "any match". */
    static final String HONESTY_LINE =
            "Search covers Wyscout 1,941 matches, IDSSE 7 tracking, SkillCorner "
            + "10 tracking, StatsBomb events (personal research, this device "
            + "only) plus matches you import. A match outside these catalogues "
            + "has no event data here unless you import it or save it video-only.";

    static String competitionsUrl() {
        return BASE + "/competitions.json";
    }

    static String matchesUrl(int competitionId, int seasonId) {
        return BASE + "/matches/" + competitionId + "/" + seasonId + ".json";
    }

    static String eventsUrl(long matchId) {
        return BASE + "/events/" + matchId + ".json";
    }

    static String lineupsUrl(long matchId) {
        return BASE + "/lineups/" + matchId + ".json";
    }

    /**
     * 360 freeze-frame file for one match (Phase 2). Exists only for
     * some matches: a missing file (fetch returns null) means "no 360
     * for this match" — checked per match on import via
     * {@link UserImportRoutes#importStatsBomb360}, never assumed from
     * the competition. Freeze frames are event data, not tracking.
     */
    static String threeSixtyUrl(long matchId) {
        return BASE + "/three-sixty/" + matchId + ".json";
    }

    static final class Competition {
        int competitionId;
        int seasonId;
        String countryName = "";
        String competitionName = "";
        String gender = "";
        boolean youth;
        boolean international;
        String seasonName = "";
        String matchAvailable = "";

        String label() {
            return competitionName + (seasonName.isEmpty() ? "" : " " + seasonName)
                    + (countryName.isEmpty() ? "" : " · " + countryName);
        }
    }

    static final class CatalogueMatch {
        long matchId;
        String date = "";
        String kickOff = "";
        int competitionId;
        String competitionName = "";
        String countryName = "";
        int seasonId;
        String seasonName = "";
        String homeTeam = "";
        String awayTeam = "";
        Integer homeScore;
        Integer awayScore;
        /** "available" means event data exists; anything else cannot import with data. */
        String status = "";
        int matchWeek;
        String stage = "";
        String stadium = "";
        String referee = "";
        String homeManager = "";
        String awayManager = "";
        String lastUpdated = "";

        boolean hasData() {
            return "available".equalsIgnoreCase(status);
        }

        String title() {
            return homeTeam + " v " + awayTeam;
        }

        String label() {
            String score = homeScore != null && awayScore != null
                    ? " " + homeScore + "–" + awayScore : "";
            String comp = competitionName.isEmpty() ? "" : " · " + competitionName
                    + (seasonName.isEmpty() ? "" : " " + seasonName)
                    + (stage.isEmpty() ? "" : ", " + stage);
            return title() + score + (date.isEmpty() ? "" : " · " + date) + comp;
        }

        /** Richer metadata where the catalogue actually carries it; absent fields are omitted, never invented. */
        String detailLabel() {
            StringBuilder b = new StringBuilder(label());
            if (!kickOff.isEmpty()) b.append(" · kick-off ").append(kickOff);
            if (matchWeek > 0) b.append(" · matchweek ").append(matchWeek);
            if (!stadium.isEmpty()) b.append(" · ").append(stadium);
            if (!countryName.isEmpty()) b.append(" · ").append(countryName);
            if (!homeManager.isEmpty() || !awayManager.isEmpty()) {
                b.append(" · managers: ").append(homeManager.isEmpty() ? "?" : homeManager)
                        .append(" v ").append(awayManager.isEmpty() ? "?" : awayManager);
            }
            if (!referee.isEmpty()) b.append(" · referee ").append(referee);
            if (!lastUpdated.isEmpty()) b.append(" · data updated ").append(lastUpdated);
            b.append(hasData() ? " · event data available (personal research)" : " · no event data");
            return b.toString();
        }

        String provenanceLabel() {
            return "Source: " + SOURCE + " match " + matchId + " · " + LICENCE;
        }
    }

    private StatsBombCatalogue() {
    }

    /** Parses competitions.json. Entries without ids or names are skipped, never crash. */
    static List<Competition> parseCompetitions(String json) {
        List<Competition> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json.trim());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Competition c = new Competition();
                c.competitionId = o.optInt("competition_id", 0);
                c.seasonId = o.optInt("season_id", 0);
                c.countryName = o.optString("country_name", "");
                c.competitionName = o.optString("competition_name", "");
                c.gender = o.optString("competition_gender", "");
                c.youth = o.optBoolean("competition_youth", false);
                c.international = o.optBoolean("competition_international", false);
                c.seasonName = o.optString("season_name", "");
                c.matchAvailable = o.optString("match_available", "");
                if (c.competitionId == 0 || c.seasonId == 0 || c.competitionName.isEmpty()) continue;
                out.add(c);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Seasons of one competition, in file order, de-duplicated by season id. Never null. */
    static List<Competition> seasonsFor(List<Competition> all, int competitionId) {
        List<Competition> out = new ArrayList<>();
        if (all == null) return out;
        for (Competition c : all) {
            if (c == null || c.competitionId != competitionId) continue;
            boolean seen = false;
            for (Competition d : out) if (d.seasonId == c.seasonId) { seen = true; break; }
            if (!seen) out.add(c);
        }
        return out;
    }

    /** Competitions whose name, country or season contains every query token (AND). Never null. */
    static List<Competition> searchCompetitions(List<Competition> all, String query) {
        List<String> tokens = tokens(query);
        List<Competition> out = new ArrayList<>();
        if (all == null) return out;
        for (Competition c : all) {
            if (c == null) continue;
            String hay = (c.competitionName + " " + c.countryName + " " + c.seasonName)
                    .toLowerCase(Locale.ROOT);
            if (matchesAll(hay, tokens)) out.add(c);
        }
        return out;
    }

    /**
     * D-19: team filter over fetched catalogue matches (competition-name
     * search alone cannot answer "Arsenal 2018"). Every query token that is
     * not a year must appear in a team name.
     */
    static List<CatalogueMatch> filterByTeam(List<CatalogueMatch> matches, String query) {
        List<String> tokens = new ArrayList<>();
        for (String t : tokens(query)) {
            if (!t.matches("\\d{4}")) tokens.add(t);
        }
        List<CatalogueMatch> out = new ArrayList<>();
        if (matches == null) return out;
        if (tokens.isEmpty()) { out.addAll(matches); return out; }
        for (CatalogueMatch m : matches) {
            String hay = (m.homeTeam + " " + m.awayTeam).toLowerCase(Locale.ROOT);
            if (matchesAll(hay, tokens)) out.add(m);
        }
        return out;
    }

    /** Competitions whose season name contains the year (team-search scope). */
    static List<Competition> competitionsInYear(List<Competition> all, int year) {
        List<Competition> out = new ArrayList<>();
        if (all == null || year < 0) return out;
        for (Competition c : all) {
            if (c != null && c.seasonName != null
                    && c.seasonName.contains(String.valueOf(year))) out.add(c);
        }
        return out;
    }

    /** Parses a matches file. Entries without an id or teams are skipped, never crash. */
    static List<CatalogueMatch> parseMatches(String json) {
        List<CatalogueMatch> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json.trim());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                CatalogueMatch m = new CatalogueMatch();
                m.matchId = o.optLong("match_id", 0);
                m.date = o.optString("match_date", "");
                m.kickOff = o.optString("kick_off", "");
                JSONObject comp = o.optJSONObject("competition");
                if (comp != null) {
                    m.competitionId = comp.optInt("competition_id", 0);
                    m.competitionName = comp.optString("competition_name", "");
                    m.countryName = comp.optString("country_name", "");
                }
                JSONObject season = o.optJSONObject("season");
                if (season != null) {
                    m.seasonId = season.optInt("season_id", 0);
                    m.seasonName = season.optString("season_name", "");
                }
                JSONObject home = o.optJSONObject("home_team");
                if (home != null) m.homeTeam = home.optString("home_team_name", "");
                JSONObject away = o.optJSONObject("away_team");
                if (away != null) m.awayTeam = away.optString("away_team_name", "");
                if (o.has("home_score") && !o.isNull("home_score")) m.homeScore = o.optInt("home_score");
                if (o.has("away_score") && !o.isNull("away_score")) m.awayScore = o.optInt("away_score");
                m.status = o.optString("match_status", "");
                m.matchWeek = o.optInt("match_week", 0);
                JSONObject stage = o.optJSONObject("competition_stage");
                if (stage != null) m.stage = stage.optString("name", "");
                JSONObject stadium = o.optJSONObject("stadium");
                if (stadium != null) m.stadium = stadium.optString("name", "");
                JSONObject referee = o.optJSONObject("referee");
                if (referee != null) m.referee = referee.optString("name", "");
                if (home != null) m.homeManager = managerNames(home);
                if (away != null) m.awayManager = managerNames(away);
                m.lastUpdated = o.optString("last_updated", "");
                if (m.matchId == 0 || m.homeTeam.isEmpty() || m.awayTeam.isEmpty()) continue;
                out.add(m);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Only matches with event data (match_status "available"). Never null. */
    static List<CatalogueMatch> availableOnly(List<CatalogueMatch> all) {
        List<CatalogueMatch> out = new ArrayList<>();
        if (all == null) return out;
        for (CatalogueMatch m : all) if (m != null && m.hasData()) out.add(m);
        return out;
    }

    /**
     * Free-text search over team names, date, competition, stage and stadium. Every
     * whitespace-separated token must appear somewhere (AND). Empty query returns the list.
     */
    static List<CatalogueMatch> search(List<CatalogueMatch> all, String query) {
        List<String> tokens = tokens(query);
        List<CatalogueMatch> out = new ArrayList<>();
        if (all == null) return out;
        for (CatalogueMatch m : all) {
            if (m == null) continue;
            String hay = (m.homeTeam + " v " + m.awayTeam + " " + m.date + " "
                    + m.competitionName + " " + m.seasonName + " " + m.stage + " " + m.stadium
                    + " " + m.countryName + " " + m.referee + " " + m.homeManager + " " + m.awayManager)
                    .toLowerCase(Locale.ROOT);
            if (matchesAll(hay, tokens)) out.add(m);
        }
        return out;
    }

    /** A catalogue match as a Fixture for the shared search/import flow. */
    static FixtureSearch.Fixture toFixture(CatalogueMatch m) {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        if (m == null) return f;
        f.source = "statsbomb";
        f.sourceFixtureId = String.valueOf(m.matchId);
        f.homeTeam = m.homeTeam;
        f.awayTeam = m.awayTeam;
        f.competition = m.competitionName;
        f.season = m.seasonName;
        f.stage = m.stage;
        f.date = m.date;
        f.homeScore = m.homeScore;
        f.awayScore = m.awayScore;
        f.finished = m.hasData() && m.homeScore != null && m.awayScore != null;
        return f;
    }

    /** URL-encoded query part for a YouTube search, or "" when there is nothing to search. */
    static String youtubeQuery(CatalogueMatch m) {
        if (m == null || m.homeTeam.isEmpty() || m.awayTeam.isEmpty()) return "";
        String q = m.homeTeam + " v " + m.awayTeam + " highlights"
                + (m.competitionName.isEmpty() ? "" : " " + m.competitionName)
                + (m.seasonName.isEmpty() ? "" : " " + m.seasonName);
        try {
            return URLEncoder.encode(q, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }

    private static String managerNames(JSONObject team) {
        JSONArray ms = team.optJSONArray("managers");
        if (ms == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ms.length(); i++) {
            JSONObject m = ms.optJSONObject(i);
            String name = m == null ? "" : m.optString("name", "");
            if (name.isEmpty()) continue;
            if (b.length() > 0) b.append(", ");
            b.append(name);
        }
        return b.toString();
    }

    static List<String> tokens(String query) {
        List<String> out = new ArrayList<>();
        if (query == null) return out;
        for (String t : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    static boolean matchesAll(String haystack, List<String> tokens) {
        for (String t : tokens) if (!haystack.contains(t)) return false;
        return true;
    }
}
