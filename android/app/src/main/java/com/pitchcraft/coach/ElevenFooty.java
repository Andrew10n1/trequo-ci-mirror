package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 11footy — the second event-data source (match search-and-import, 5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §3.2).
 *
 * <p>Format verified live 5 Dec 2026 from the repo's README + docs/VESTA_DATA_FORMAT.md
 * (VDF 1): per-competition {@code &lt;part&gt;.csv.zip} files, released from
 * {@code github.com/fm-devlab/11footy-dataset}. Latest release at verification:
 * {@code 11footy-2026-11-10} (published 2026-11-11T00:13:37Z). Parts include
 * {@code england.premier-league} (csv.zip 33.8 MB), {@code england.championship} (3.5 MB),
 * {@code european-cups.champions-league} (15.9 MB). The whole {@code 11footy} file is
 * 267 MB — never fetch it; fetch one competition part at a time.
 *
 * <p>CSV rules (VDF 1): UTF-8, comma-separated, header row, empty means unknown, dates ISO
 * 8601 UTC. {@code format_version} carries {@code built_at} — the snapshot date; the app
 * shows it on every import (snapshots are labelled with their age, never presented as live).
 * {@code matches}: match_id, season_id, competition_code, competition_name, stage,
 * local_date, home_team_id, away_team_id, status, home_goals, away_goals; status is a
 * closed vocabulary (played/awarded/scheduled/postponed/suspended/cancelled/abandoned) and
 * only played/awarded with goals set is a result. {@code teams}: team_id, name,
 * short_name — names live here, matches carry ids only. {@code players}: player_id, name,
 * short_name. {@code shots}: shot_id, match_id, team_id, player_id, assist_player_id,
 * period, minute, added_minute, x_m, y_m, goal_mouth_y, result, situation, body_part,
 * is_penalty, distance_m, angle_degrees, zone, zone_side, layer, also_in_commentary, xg;
 * result is a closed vocabulary (goal, saved, blocked, woodwork, off_target); situation
 * (open_play, corner, set_piece, direct_free_kick, penalty); body_part (right_foot,
 * left_foot, head, other, unknown); layer is tracked (position + context) or commentary.
 * {@code match_events}: event_id, match_id, sequence, period, minute, added_minute,
 * clock_seconds, wall_clock_utc, kind, detail, team_id, related_team_id, player_id,
 * related_player_id, shot_id, score_home_after, score_away_after, layer; kind includes
 * goal, penalty_goal, own_goal, yellow_card, second_yellow_card, red_card (other values
 * allowed and ignored); layer is summary / play_by_play / correction — goals and cards
 * are read from ONE layer only (correction &gt; summary &gt; play_by_play).
 *
 * <p>Coordinates (verified live): shots are metres on a 105 x 68 pitch, x_m 0 = shooter's
 * own goal line → 105 = the goal attacked, y_m 0 = the attacker's left touchline → 68; the
 * attacked goal's centre is (105, 34). That is the per-team attacking frame, so import
 * scales with {@link PitchNormalizer#from11Footy} and flips the away team's shots with
 * {@link PitchNormalizer#flip} — exactly the StatsBomb rule.
 *
 * <p>COVERAGE HONESTY — 11footy has NO pass positions. Only shots carry coordinates. It
 * supplies shots + xG + goals + cards: no pass network, no pressing triggers. The import
 * records that in the match (see {@link StatsBombStore.Match}) and the picker shows it;
 * the analysis screens must not present a pass network for an 11footy match.
 *
 * <p>GOALS RULE — goals come ONLY from the shots table (result=goal). If the shot-goal
 * count mismatches the match score, the import records a {@code scoreMismatch} note and
 * never invents a goal event.
 *
 * <p>Licence: CC BY-NC 4.0, credit "11footy". Personal use only (Trequo is personal use);
 * if the app were ever published commercially, 11footy would need replacing.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner. The zip is never downloaded by this class — the caller fetches one
 * part (cap {@link #MAX_ZIP_BYTES}) and hands this class the extracted CSV text.
 */
final class ElevenFooty {
    static final String REPO = "github.com/fm-devlab/11footy-dataset";
    static final String RELEASES_API = "https://api.github.com/repos/fm-devlab/11footy-dataset/releases/latest";
    static final String SOURCE = "11footy";
    static final String LICENCE =
            "11footy — CC BY-NC 4.0, credit \"11footy\". Personal use only; "
            + "replace before any commercial publication.";
    /** Never fetch the whole 267 MB file; one competition part at a time, capped. */
    static final long MAX_ZIP_BYTES = 60L * 1024L * 1024L;
    /** Per-CSV row cap for the extraction the caller hands us (a part has ~115k matches max). */
    static final int MAX_ROWS = 200_000;

    /** Part names verified live 5 Dec 2026 (a subset; the releases API lists them all). */
    static final String[] KNOWN_PARTS = {
            "england.premier-league", "england.championship",
            "european-cups.champions-league", "european-cups.europa-league",
            "germany.bundesliga", "spain.la-liga", "italy.serie-a", "france.ligue-1"};

    static String partDownloadUrl(String tag, String part) {
        return "https://github.com/fm-devlab/11footy-dataset/releases/download/"
                + tag + "/" + part + ".csv.zip";
    }

    /** The latest release tag (e.g. "11footy-2026-11-10") from a releases-API body. */
    static String latestTag(String releasesJson) {
        if (releasesJson == null || releasesJson.trim().isEmpty()) return "";
        try {
            return new JSONObject(releasesJson.trim()).optString("tag_name", "");
        } catch (Exception e) {
            return "";
        }
    }

    // ---- CSV ---------------------------------------------------------------

    /**
     * Minimal CSV parser: comma-separated, double-quote quoting, doubled quotes inside a
     * quoted field, CRLF or LF line endings. No header skipping — the caller checks the
     * header row. Never throws; a malformed tail is dropped, never crash.
     */
    static List<String[]> parseCsv(String csv) {
        List<String[]> rows = new ArrayList<>();
        if (csv == null || csv.isEmpty()) return rows;
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        int i = 0;
        int n = csv.length();
        while (i < n) {
            char c = csv.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && csv.charAt(i + 1) == '"') {
                        cur.append('"');
                        i += 2;
                    } else {
                        inQuotes = false;
                        i++;
                    }
                } else {
                    cur.append(c);
                    i++;
                }
            } else if (c == '"') {
                inQuotes = true;
                i++;
            } else if (c == ',') {
                fields.add(cur.toString());
                cur.setLength(0);
                i++;
            } else if (c == '\r') {
                i++;
            } else if (c == '\n') {
                fields.add(cur.toString());
                cur.setLength(0);
                rows.add(fields.toArray(new String[0]));
                fields = new ArrayList<>();
                i++;
                if (rows.size() > MAX_ROWS) break;
            } else {
                cur.append(c);
                i++;
            }
        }
        if (!inQuotes && (cur.length() > 0 || !fields.isEmpty())) {
            fields.add(cur.toString());
            rows.add(fields.toArray(new String[0]));
        }
        return rows;
    }

    /** Column index of a header name, or -1 when the header does not have it. */
    static int col(String[] header, String name) {
        if (header == null || name == null) return -1;
        for (int i = 0; i < header.length; i++) {
            if (name.equals(header[i] == null ? "" : header[i].trim())) return i;
        }
        return -1;
    }

    static String cell(String[] row, int idx) {
        if (row == null || idx < 0 || idx >= row.length) return "";
        return row[idx] == null ? "" : row[idx].trim();
    }

    static Integer intCell(String[] row, int idx) {
        String s = cell(row, idx);
        if (s.isEmpty()) return null;
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Double doubleCell(String[] row, int idx) {
        String s = cell(row, idx);
        if (s.isEmpty()) return null;
        try {
            double d = Double.parseDouble(s);
            return Double.isFinite(d) ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- format_version -----------------------------------------------------

    static final class Snapshot {
        String formatVersion = "";
        /** ISO date the snapshot was built, e.g. "2026-11-10" — shown on every import. */
        String builtAt = "";
        String part = "";
    }

    /** Parses format_version.csv (one data row: format_version, built_at, part). */
    static Snapshot parseFormatVersion(String csv) {
        Snapshot s = new Snapshot();
        List<String[]> rows = parseCsv(csv);
        if (rows.size() < 2) return s;
        String[] header = rows.get(0);
        String[] row = rows.get(1);
        s.formatVersion = cell(row, col(header, "format_version"));
        s.builtAt = cell(row, col(header, "built_at"));
        s.part = cell(row, col(header, "part"));
        return s;
    }

    /** "Dataset from 2026-11-10" — the snapshot-age label; "" when unknown. */
    static String snapshotLabel(Snapshot s) {
        if (s == null || s.builtAt.isEmpty()) return "";
        return "Dataset from " + s.builtAt;
    }

    // ---- teams / players ----------------------------------------------------

    /** team_id → name, from teams.csv. Names live here; matches carry ids only. */
    static Map<String, String> parseTeams(String csv) {
        Map<String, String> out = new LinkedHashMap<>();
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty()) return out;
        String[] header = rows.get(0);
        int id = col(header, "team_id");
        int name = col(header, "name");
        if (id < 0 || name < 0) return out;
        for (int i = 1; i < rows.size(); i++) {
            String tid = cell(rows.get(i), id);
            String tname = cell(rows.get(i), name);
            if (!tid.isEmpty() && !tname.isEmpty()) out.put(tid, tname);
        }
        return out;
    }

    /** player_id → name, from players.csv. Unknown id → "" (never invented). */
    static Map<String, String> parsePlayers(String csv) {
        Map<String, String> out = new LinkedHashMap<>();
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty()) return out;
        String[] header = rows.get(0);
        int id = col(header, "player_id");
        int name = col(header, "name");
        if (id < 0 || name < 0) return out;
        for (int i = 1; i < rows.size(); i++) {
            String pid = cell(rows.get(i), id);
            String pname = cell(rows.get(i), name);
            if (!pid.isEmpty() && !pname.isEmpty()) out.put(pid, pname);
        }
        return out;
    }

    // ---- matches ------------------------------------------------------------

    static final class FootyMatch {
        String matchId = "";
        String seasonId = "";
        String competitionCode = "";
        String competitionName = "";
        String stage = "";
        /** ISO local date. */
        String date = "";
        String homeTeamId = "";
        String awayTeamId = "";
        String status = "";
        Integer homeGoals;
        Integer awayGoals;

        boolean isResult() {
            return ("played".equals(status) || "awarded".equals(status))
                    && homeGoals != null && awayGoals != null;
        }
    }

    /** Parses matches.csv. Rows without an id or teams are skipped, never crash. */
    static List<FootyMatch> parseMatches(String csv) {
        List<FootyMatch> out = new ArrayList<>();
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty()) return out;
        String[] header = rows.get(0);
        int id = col(header, "match_id");
        int season = col(header, "season_id");
        int code = col(header, "competition_code");
        int comp = col(header, "competition_name");
        int stage = col(header, "stage");
        int date = col(header, "local_date");
        int home = col(header, "home_team_id");
        int away = col(header, "away_team_id");
        int status = col(header, "status");
        int hg = col(header, "home_goals");
        int ag = col(header, "away_goals");
        if (id < 0 || home < 0 || away < 0) return out;
        for (int i = 1; i < rows.size(); i++) {
            String[] row = rows.get(i);
            FootyMatch m = new FootyMatch();
            m.matchId = cell(row, id);
            m.seasonId = cell(row, season);
            m.competitionCode = cell(row, code);
            m.competitionName = cell(row, comp);
            m.stage = cell(row, stage);
            m.date = cell(row, date);
            m.homeTeamId = cell(row, home);
            m.awayTeamId = cell(row, away);
            m.status = cell(row, status);
            m.homeGoals = intCell(row, hg);
            m.awayGoals = intCell(row, ag);
            if (m.matchId.isEmpty() || m.homeTeamId.isEmpty() || m.awayTeamId.isEmpty()) continue;
            out.add(m);
        }
        return out;
    }

    /** Free-text search over matches: every token must appear in teams/date/competition/stage. */
    static List<FootyMatch> search(List<FootyMatch> all, Map<String, String> teams, String query) {
        List<String> tokens = StatsBombCatalogue.tokens(query);
        List<FootyMatch> out = new ArrayList<>();
        if (all == null) return out;
        for (FootyMatch m : all) {
            String hay = (name(teams, m.homeTeamId) + " v " + name(teams, m.awayTeamId) + " "
                    + m.date + " " + m.competitionName + " " + m.stage)
                    .toLowerCase(java.util.Locale.ROOT);
            if (StatsBombCatalogue.matchesAll(hay, tokens)) out.add(m);
        }
        return out;
    }

    static String name(Map<String, String> map, String id) {
        if (map == null || id == null) return "";
        String v = map.get(id);
        return v == null ? "" : v;
    }

    // ---- shots --------------------------------------------------------------

    static final class Shot {
        String shotId = "";
        String matchId = "";
        String teamId = "";
        String playerId = "";
        int period;
        int minute;
        int addedMinute;
        Double xM;
        Double yM;
        /** goal / saved / blocked / woodwork / off_target (closed vocabulary). */
        String result = "";
        String situation = "";
        String bodyPart = "";
        boolean penalty;
        Double xg;
        String layer = "";
    }

    /** Parses shots.csv. Rows without an id or match are skipped, never crash. */
    static List<Shot> parseShots(String csv) {
        List<Shot> out = new ArrayList<>();
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty()) return out;
        String[] header = rows.get(0);
        int id = col(header, "shot_id");
        int match = col(header, "match_id");
        int team = col(header, "team_id");
        int player = col(header, "player_id");
        int period = col(header, "period");
        int minute = col(header, "minute");
        int added = col(header, "added_minute");
        int xm = col(header, "x_m");
        int ym = col(header, "y_m");
        int result = col(header, "result");
        int situation = col(header, "situation");
        int body = col(header, "body_part");
        int penalty = col(header, "is_penalty");
        int xg = col(header, "xg");
        int layer = col(header, "layer");
        if (id < 0 || match < 0) return out;
        for (int i = 1; i < rows.size(); i++) {
            String[] row = rows.get(i);
            Shot s = new Shot();
            s.shotId = cell(row, id);
            s.matchId = cell(row, match);
            s.teamId = cell(row, team);
            s.playerId = cell(row, player);
            Integer p = intCell(row, period);
            s.period = p == null ? 0 : p;
            Integer min = intCell(row, minute);
            s.minute = min == null ? 0 : min;
            Integer add = intCell(row, added);
            s.addedMinute = add == null ? 0 : add;
            s.xM = doubleCell(row, xm);
            s.yM = doubleCell(row, ym);
            s.result = cell(row, result);
            s.situation = cell(row, situation);
            s.bodyPart = cell(row, body);
            s.penalty = "true".equalsIgnoreCase(cell(row, penalty)) || "1".equals(cell(row, penalty));
            s.xg = doubleCell(row, xg);
            s.layer = cell(row, layer);
            if (s.shotId.isEmpty() || s.matchId.isEmpty()) continue;
            out.add(s);
        }
        return out;
    }

    static List<Shot> shotsFor(List<Shot> all, String matchId) {
        List<Shot> out = new ArrayList<>();
        if (all == null || matchId == null) return out;
        for (Shot s : all) if (matchId.equals(s.matchId)) out.add(s);
        return out;
    }

    // ---- match_events (cards) ------------------------------------------------

    static final class CardEvent {
        int period;
        int minute;
        int addedMinute;
        /** yellow_card / second_yellow_card / red_card. */
        String kind = "";
        String teamId = "";
        String playerId = "";
        String layer = "";
    }

    /**
     * Parses match_events.csv for card kinds only. Goals are NOT read here — they come from
     * the shots table (result=goal); reading them from match_events as well would double
     * count. One layer only: correction &gt; summary &gt; play_by_play — the first layer
     * present for the match wins, the others are ignored.
     */
    static List<CardEvent> parseCards(String csv, String matchId) {
        List<CardEvent> out = new ArrayList<>();
        List<String[]> rows = parseCsv(csv);
        if (rows.isEmpty() || matchId == null) return out;
        String[] header = rows.get(0);
        int match = col(header, "match_id");
        int kind = col(header, "kind");
        int period = col(header, "period");
        int minute = col(header, "minute");
        int added = col(header, "added_minute");
        int team = col(header, "team_id");
        int player = col(header, "player_id");
        int layer = col(header, "layer");
        if (match < 0 || kind < 0) return out;
        // First pass: which layers exist for this match.
        boolean hasCorrection = false;
        boolean hasSummary = false;
        for (int i = 1; i < rows.size(); i++) {
            if (!matchId.equals(cell(rows.get(i), match))) continue;
            String l = cell(rows.get(i), layer);
            if ("correction".equals(l)) hasCorrection = true;
            else if ("summary".equals(l)) hasSummary = true;
        }
        String chosen = hasCorrection ? "correction" : hasSummary ? "summary" : "play_by_play";
        for (int i = 1; i < rows.size(); i++) {
            String[] row = rows.get(i);
            if (!matchId.equals(cell(row, match))) continue;
            String k = cell(row, kind);
            if (!"yellow_card".equals(k) && !"second_yellow_card".equals(k)
                    && !"red_card".equals(k)) continue;
            if (!chosen.equals(cell(row, layer))) continue;
            CardEvent c = new CardEvent();
            Integer p = intCell(row, period);
            c.period = p == null ? 0 : p;
            Integer min = intCell(row, minute);
            c.minute = min == null ? 0 : min;
            Integer add = intCell(row, added);
            c.addedMinute = add == null ? 0 : add;
            c.kind = k;
            c.teamId = cell(row, team);
            c.playerId = cell(row, player);
            c.layer = chosen;
            out.add(c);
        }
        return out;
    }

    // ---- import --------------------------------------------------------------

    static final class ImportResult {
        StatsBombStore.Match match;
        /** Non-null when the import was refused (e.g. not a result, no shots). */
        String refusal;
        /** True when the shot-goal count does not match the match score. */
        boolean scoreMismatch;
        int shotCount;
        int goalCount;
        int cardCount;
        /** The coverage note the picker shows: no pass network, no pressing triggers. */
        static final String COVERAGE_NOTE =
                "11footy: shots + xG + cards only — no pass network, no pressing triggers.";
    }

    /**
     * Builds a StatsBombStore.Match from one 11footy match: shots become Shot events
     * (normalised to the 120 x 80 pitch, away team flipped), cards become Card events.
     * Goals come ONLY from shots (result=goal). A match that is not a result, or has no
     * shots at all, is refused — never import an empty match. Player names resolve via the
     * players map; an unknown id leaves the player blank, never invented.
     *
     * <p>The returned match has a negative id namespace collision guard: 11footy ids are
     * strings, so the stored id is a hash of the source + match id, kept positive and
     * distinct from StatsBomb numeric ids by the "11footy:" prefix in the imported record
     * (see {@link ImportedMatches}); the store id itself is the hash.
     */
    static ImportResult importMatch(FootyMatch m, List<Shot> shots, List<CardEvent> cards,
                                    Map<String, String> teams, Map<String, String> players,
                                    Snapshot snapshot) {
        ImportResult r = new ImportResult();
        if (m == null || !m.isResult()) {
            r.refusal = "Match is not a finished result (status: "
                    + (m == null ? "null" : m.status) + ").";
            return r;
        }
        if (shots == null || shots.isEmpty()) {
            r.refusal = "No shot data for this match in the 11footy snapshot.";
            return r;
        }
        StatsBombStore.Match match = new StatsBombStore.Match();
        match.id = Math.abs((long) ("11footy:" + m.matchId).hashCode()) + 1L;
        match.date = m.date;
        match.competition = m.competitionName;
        match.season = m.seasonId;
        match.stage = m.stage;
        match.homeTeam = name(teams, m.homeTeamId);
        match.awayTeam = name(teams, m.awayTeamId);
        match.homeScore = m.homeGoals;
        match.awayScore = m.awayGoals;
        match.sample = false;
        match.totalEvents = 0;
        int index = 0;
        int goals = 0;
        for (Shot s : shots) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.id = "11f-" + s.shotId;
            e.index = index++;
            e.period = s.period;
            // Added time is not folded into the minute (45+2 must not read as 47');
            // StatsBomb's Event has no added-minute field, so it is dropped here.
            e.minute = s.minute;
            e.second = 0;
            e.type = "Shot";
            boolean away = s.teamId != null && s.teamId.equals(m.awayTeamId);
            e.team = away ? match.awayTeam : match.homeTeam;
            e.player = name(players, s.playerId);
            double[] pt = PitchNormalizer.from11Footy(s.xM, s.yM);
            if (Double.isNaN(pt[0]) || Double.isNaN(pt[1])) {
                e.x = null;
                e.y = null;
            } else {
                double[] fixed = PitchNormalizer.toFixed(pt[0], pt[1], away);
                e.x = fixed[0];
                e.y = fixed[1];
            }
            e.outcome = "goal".equals(s.result) ? "Goal" : "Saved";
            e.xg = s.xg;
            e.bodyPart = bodyPartLabel(s.bodyPart);
            e.playPattern = s.situation;
            if ("goal".equals(s.result)) goals++;
            match.events.add(e);
        }
        if (cards != null) {
            for (CardEvent c : cards) {
                StatsBombStore.Event e = new StatsBombStore.Event();
                e.id = "11f-card-" + c.kind + "-" + c.minute + "-" + index;
                e.index = index++;
                e.period = c.period;
                // Added time is not folded into the minute; see the shot branch above.
                e.minute = c.minute;
                e.second = 0;
                e.type = "Card";
                boolean away = c.teamId != null && c.teamId.equals(m.awayTeamId);
                e.team = away ? match.awayTeam : match.homeTeam;
                e.player = name(players, c.playerId);
                e.outcome = c.kind;
                match.events.add(e);
            }
            r.cardCount = cards.size();
        }
        match.totalEvents = match.events.size();
        r.match = match;
        r.shotCount = shots.size();
        r.goalCount = goals;
        int expected = (m.homeGoals == null ? 0 : m.homeGoals) + (m.awayGoals == null ? 0 : m.awayGoals);
        r.scoreMismatch = goals != expected;
        return r;
    }

    /** Serialises an imported match to the normalized JSON {@link StatsBombStore#save} takes. */
    static String toNormalizedJson(StatsBombStore.Match m) {
        if (m == null) return "";
        try {
            return StatsBombStore.toJson(m).toString();
        } catch (JSONException e) {
            return "";
        }
    }

    private static String bodyPartLabel(String raw) {
        if ("right_foot".equals(raw)) return "Right Foot";
        if ("left_foot".equals(raw)) return "Left Foot";
        if ("head".equals(raw)) return "Head";
        if ("other".equals(raw)) return "Other";
        return "";
    }
}
