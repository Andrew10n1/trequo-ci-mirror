package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Wyscout public dataset adapter (bulk-events lane, 5 Dec 2026; RECORD §3.6).
 *
 * <p>Source: the public Wyscout dataset of Pappalardo et al., <i>Scientific Data</i> 2019
 * (doi.org/10.1038/s41597-019-0247-7), ~1,941 matches, 3.25M tagged events — big-5 leagues
 * 2017/18, World Cup 2018, Euro 2016. Canonical DOI
 * {@code 10.6084/m9.figshare.c.4415000.v5}; CC BY 4.0 (cite the paper + the DOI). One file
 * per match (~480 KB) from the community mirror
 * {@code github.com/koenvo/wyscout-soccer-match-event-dataset} (v2 files, kloppy >= 3.14).
 * This adapter parses a raw mirror file directly — no converter, no hosted infrastructure,
 * one fetch per match.
 *
 * <p>The full 1,941-match index is searchable in Analyse
 * (WyscoutMatchIndex; events import per match on pick through this
 * adapter), with the curated classics shortlist
 * ({@code assets/wyscout-shortlist.json}, 12 famous matches) on top.
 * A fixture from any other source is refused with a reason, never guessed.
 *
 * <p>Coordinates (verified, docs/bulk-events-format.md §3): 0–100 both axes, per-team
 * attacking frame (both teams' shots sit at x >= 67 in both halves, all shooting toward
 * x=100); y=0 is the attacker's LEFT touchline, so the mapping is direct:
 * {@code x120 = x * 1.2}, {@code y120 = y * 0.8}. Proven by the full-back test
 * (Liverpool–Man City 2018: LB Robertson raw y 17.9, RB Gomez 84.6; canonical LB is LOW y).
 *
 * <p>Event mapping follows kloppy 3.19.1's Wyscout v2 deserializer
 * ({@code kloppy/domain/services/event_factory/.../wyscout/deserializer_v2.py} and
 * {@code wyscout_tags.py}), read as source on 5 Dec 2026, with TWO documented deviations:
 * (1) the Interception TAG (1401) replaces Duel/Recovery/Miscontrol and is inserted before
 * Pass/Clearance, but the preceding event is NEVER dropped (kloppy drops it when it is a
 * Duel) — Trequo keeps both events; (2) a Save event's coordinates are the keeper's own
 * location as stored ({@code positions[1]}, the keeper near his own goal at LOW x in his
 * own attacking frame) — kloppy inverts them into the SHOOTER's frame for its own model.
 * Everything else (shot result from tags, shot end from the zone tags, pass result,
 * free-kick subEventIds, card tags as extra Card events) follows kloppy exactly.
 */
final class WyscoutAdapter implements MatchDataSources.EventDataSource {

    static final String SOURCE_ID = "wyscout";
    static final String DATASET_RELEASE =
            "Wyscout public dataset (Pappalardo et al. 2019), fixed collection — "
            + "figshare DOI 10.6084/m9.figshare.c.4415000.v5";
    static final String LICENCE_NOTE =
            "Wyscout public dataset — CC BY 4.0. Cite Pappalardo et al., Scientific Data "
            + "(2019), doi.org/10.1038/s41597-019-0247-7, and the figshare DOI "
            + "10.6084/m9.figshare.c.4415000.v5.";
    static final String MIRROR_BASE =
            "https://raw.githubusercontent.com/koenvo/wyscout-soccer-match-event-dataset/main/processed-v2/files";

    // Event names (kloppy wyscout_events.py).
    static final int DUEL = 1;
    static final int FOUL = 2;
    static final int FREE_KICK = 3;
    static final int GOALKEEPER = 4;
    static final int INTERRUPTION = 5;
    static final int OFFSIDE = 6;
    static final int OTHERS_ON_BALL = 7;
    static final int PASS = 8;
    static final int SAVE = 9;
    static final int SHOT = 10;

    // Free-kick subEventIds (kloppy: PASS_TYPES / SHOT_TYPES).
    static final int FK_CORNER = 30;
    static final int FK_FREE_KICK = 31;
    static final int FK_FREE_KICK_CROSS = 32;
    static final int FK_FREE_KICK_SHOT = 33;
    static final int FK_GOAL_KICK = 34;
    static final int FK_PENALTY = 35;
    static final int FK_THROW_IN = 36;

    // Others subEventIds.
    static final int OTHERS_ACCELERATION = 70;
    static final int OTHERS_CLEARANCE = 71;
    static final int OTHERS_TOUCH = 72;

    // Tags (kloppy wyscout_tags.py) — the ones this adapter reads.
    static final int TAG_GOAL = 101;
    static final int TAG_OWN_GOAL = 102;
    static final int TAG_INTERCEPTION = 1401;
    static final int TAG_ACCURATE = 1801;
    static final int TAG_NOT_ACCURATE = 1802;
    static final int TAG_BLOCKED = 2101;
    static final int TAG_RED_CARD = 1701;
    static final int TAG_YELLOW_CARD = 1702;
    static final int TAG_SECOND_YELLOW_CARD = 1703;
    static final int TAG_LEFT_FOOT = 401;
    static final int TAG_RIGHT_FOOT = 402;
    static final int TAG_HEAD_BODY = 403;

    private final List<WyscoutShortlist.Entry> shortlist;
    private String lastReason = "";

    WyscoutAdapter(String shortlistJson) {
        this.shortlist = WyscoutShortlist.parse(shortlistJson);
    }

    @Override
    public String sourceId() {
        return SOURCE_ID;
    }

    @Override
    public String displayName() {
        return "Wyscout (public dataset)";
    }

    @Override
    public String licenceNote() {
        return LICENCE_NOTE;
    }

    @Override
    public String attribution() {
        return "Event data: Wyscout public dataset (Pappalardo et al., Scientific Data 2019) — "
                + "CC BY 4.0, figshare DOI 10.6084/m9.figshare.c.4415000.v5.";
    }

    @Override
    public MatchDataSources.Coverage coverage() {
        return new MatchDataSources.Coverage(
                true, false, true, true, true,
                "No xG — the Wyscout public dataset carries no expected-goals values. "
                + "Passes, shots, duels and cards for 2017/18 big-5 leagues, World Cup 2018 "
                + "and Euro 2016. Searchable index of 1,941 matches; events "
                + "import per match on pick (CC BY 4.0).");
    }

    @Override
    public String datasetRelease() {
        return DATASET_RELEASE;
    }

    @Override
    public String lastReason() {
        return lastReason;
    }

    /** URL of one raw per-match file on the community mirror. */
    static String rawUrlFor(String matchId) {
        return MIRROR_BASE + "/" + matchId + ".json";
    }

    /**
     * Resolves the Wyscout match id for a fixture: the fixture itself when it came from
     * the shortlist ({@code source == "wyscout"}), else the shortlist entry with the same
     * competition + date + both teams. Null when the fixture is not on the shortlist.
     */
    String matchIdFor(FixtureSearch.Fixture fixture) {
        if (fixture == null) return null;
        if (SOURCE_ID.equals(fixture.source)
                && fixture.sourceFixtureId != null && !fixture.sourceFixtureId.trim().isEmpty()) {
            return fixture.sourceFixtureId.trim();
        }
        WyscoutShortlist.Entry e = WyscoutShortlist.find(shortlist, fixture);
        return e == null ? null : e.fixture.sourceFixtureId;
    }

    @Override
    public StatsBombStore.Match importMatch(FixtureSearch.Fixture fixture,
                                            StatsBombRefresh.Fetcher fetcher) throws Exception {
        MatchDataSources.requireFixture(fixture, fetcher);
        lastReason = "";
        String matchId = matchIdFor(fixture);
        if (matchId == null) {
            lastReason = "Fixture is not on the Wyscout shortlist — the public dataset has "
                    + "no per-match index, so only the curated shortlist can be imported.";
            return null;
        }
        String url = rawUrlFor(matchId);
        String body;
        try {
            body = fetcher.fetch(url);
        } catch (Exception e) {
            lastReason = "Fetch failed: " + url;
            return null;
        }
        if (body == null || body.trim().isEmpty()) {
            lastReason = "Empty response: " + url;
            return null;
        }
        if (body.length() > BulkSnapshot.MAX_WYSCOUT_BYTES) {
            lastReason = "Mirror file too large: " + url;
            return null;
        }
        StatsBombStore.Match m = parseRaw(body, resolvedFixture(fixture, matchId));
        if (m == null) {
            lastReason = "Mirror file did not parse: " + url;
            return null;
        }
        return m;
    }

    /** A copy of the fixture carrying the resolved Wyscout match id, so the parsed
     * match's id is the Wyscout id even when the caller found the fixture by identity
     * (an API-Football fixture carries its own id, which must not become the match id). */
    static FixtureSearch.Fixture resolvedFixture(FixtureSearch.Fixture fixture, String matchId) {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.source = fixture.source;
        f.sourceFixtureId = matchId;
        f.homeTeam = fixture.homeTeam;
        f.awayTeam = fixture.awayTeam;
        f.competition = fixture.competition;
        f.season = fixture.season;
        f.stage = fixture.stage;
        f.date = fixture.date;
        f.homeScore = fixture.homeScore;
        f.awayScore = fixture.awayScore;
        f.finished = fixture.finished;
        f.venue = fixture.venue;
        return f;
    }

    /**
     * Parses one raw mirror file ({@code processed-v2/files/<id>.json}).
     * The fixture is REQUIRED: home/away are matched to the file's teams by name — the
     * raw file carries no home/away flag, and guessing from JSON key order would be wrong
     * (org.json does not preserve file order). Null when the file is not a Wyscout match
     * file or the fixture's teams do not match the file's teams.
     */
    static StatsBombStore.Match parseRaw(String rawJson, FixtureSearch.Fixture meta) {
        if (rawJson == null || rawJson.trim().isEmpty()) return null;
        if (meta == null) throw new IllegalArgumentException("meta fixture must not be null");
        try {
            return parseRawObject(new JSONObject(rawJson), meta);
        } catch (Exception e) {
            return null;
        }
    }

    static StatsBombStore.Match parseRawObject(JSONObject root, FixtureSearch.Fixture meta) {
        if (root == null) return null;
        JSONArray events = root.optJSONArray("events");
        JSONObject teams = root.optJSONObject("teams");
        JSONObject players = root.optJSONObject("players");
        if (events == null || teams == null) return null;

        // Team id -> name, and which team id is home (matched by name against the fixture).
        Map<String, String> teamNames = new HashMap<>();
        String homeTeamId = null;
        String awayTeamId = null;
        JSONArray teamIds = teams.names();
        if (teamIds != null) {
            for (int i = 0; i < teamIds.length(); i++) {
                String id = teamIds.optString(i, "");
                JSONObject t = teams.optJSONObject(id);
                if (t == null) continue;
                JSONObject team = t.optJSONObject("team");
                if (team == null) continue;
                String name = team.optString("name", "");
                if (name.isEmpty()) continue;
                teamNames.put(id, name);
                if (nameMatches(name, meta.homeTeam)) homeTeamId = id;
                if (nameMatches(name, meta.awayTeam)) awayTeamId = id;
            }
        }
        if (homeTeamId == null || awayTeamId == null || homeTeamId.equals(awayTeamId)) {
            // The fixture and the file disagree about the teams: refuse, never guess.
            return null;
        }

        // Player id -> "First Last", from the per-team player lists.
        Map<String, String> playerNames = new HashMap<>();
        if (players != null) {
            JSONArray pTeamIds = players.names();
            if (pTeamIds != null) {
                for (int i = 0; i < pTeamIds.length(); i++) {
                    JSONArray list = players.optJSONArray(pTeamIds.optString(i, ""));
                    if (list == null) continue;
                    for (int j = 0; j < list.length(); j++) {
                        JSONObject row = list.optJSONObject(j);
                        if (row == null) continue;
                        JSONObject p = row.optJSONObject("player");
                        if (p == null) continue;
                        String wyId = String.valueOf(p.optLong("wyId", 0));
                        if ("0".equals(wyId)) continue;
                        String first = p.optString("firstName", "");
                        String last = p.optString("lastName", "");
                        String full = (first + " " + last).trim();
                        if (!full.isEmpty()) playerNames.put(wyId, full);
                    }
                }
            }
        }

        StatsBombStore.Match m = new StatsBombStore.Match();
        String id = meta.sourceFixtureId == null ? "" : meta.sourceFixtureId.trim();
        try {
            // Namespaced store key (BulkEventSources): a source-native id must never
            // collide with a StatsBomb id in StatsBombStore.save.
            m.id = BulkEventSources.namespacedMatchId(SOURCE_ID, Long.parseLong(id));
        } catch (Exception e) {
            return null;
        }
        m.date = meta.date;
        m.competition = meta.competition;
        m.season = meta.season;
        m.stage = meta.stage;
        m.homeTeam = teamNames.get(homeTeamId);
        m.awayTeam = teamNames.get(awayTeamId);
        if (meta.homeScore != null) m.homeScore = meta.homeScore;
        if (meta.awayScore != null) m.awayScore = meta.awayScore;
        m.sample = false;
        m.totalEvents = events.length();
        m.refreshedAtMs = System.currentTimeMillis();

        int homeGoals = 0;
        int awayGoals = 0;
        for (int i = 0; i < events.length(); i++) {
            if (m.events.size() >= StatsBombStore.MAX_EVENTS_PER_MATCH) {
                m.truncated = true;
                break;
            }
            JSONObject raw = events.optJSONObject(i);
            if (raw == null) continue;
            JSONObject next = i + 1 < events.length() ? events.optJSONObject(i + 1) : null;
            List<StatsBombStore.Event> converted =
                    convertEvent(raw, next, i, teamNames, playerNames);
            for (StatsBombStore.Event e : converted) {
                m.events.add(e);
                if (StatsBombStore.isGoal(e)) {
                    if (e.team.equals(m.homeTeam)) homeGoals++;
                    else if (e.team.equals(m.awayTeam)) awayGoals++;
                }
            }
        }
        if (m.homeScore == null) m.homeScore = homeGoals;
        if (m.awayScore == null) m.awayScore = awayGoals;
        fillLineupMinutes(root, m, playerNames);
        return m;
    }

    /**
     * D-22: lineup minutes from match.teamsData formation (lineup +
     * substitutions with minute) when the file carries it; player ids
     * resolve through the same name map as events. No formation = no
     * lineup minutes, never guessed. End = last converted event minute.
     */
    static void fillLineupMinutes(JSONObject root, StatsBombStore.Match m,
                                  Map<String, String> playerNames) {
        try {
            JSONObject match = root == null ? null : root.optJSONObject("match");
            JSONObject teamsData = match == null ? null
                    : match.optJSONObject("teamsData");
            if (teamsData == null) return;
            double end = 0;
            for (StatsBombStore.Event e : m.events) {
                end = Math.max(end, e.minute + e.second / 60.0);
            }
            if (end <= 0) return;
            java.util.Map<String, Double> onSince = new java.util.LinkedHashMap<>();
            java.util.Map<String, Double> totals = new java.util.LinkedHashMap<>();
            JSONArray teamIds = teamsData.names();
            if (teamIds == null) return;
            for (int i = 0; i < teamIds.length(); i++) {
                JSONObject team = teamsData.optJSONObject(teamIds.optString(i, ""));
                JSONObject formation = team == null ? null
                        : team.optJSONObject("formation");
                if (formation == null) continue;
                JSONArray lineup = formation.optJSONArray("lineup");
                if (lineup != null) {
                    for (int j = 0; j < lineup.length(); j++) {
                        JSONObject row = lineup.optJSONObject(j);
                        if (row == null) continue;
                        String name = playerNames.get(
                                String.valueOf(row.optLong("playerId", 0)));
                        if (name != null && !name.isEmpty()) onSince.put(name, 0.0);
                    }
                }
                JSONArray subs = formation.optJSONArray("substitutions");
                if (subs != null) {
                    for (int j = 0; j < subs.length(); j++) {
                        JSONObject sub = subs.optJSONObject(j);
                        if (sub == null) continue;
                        double t = sub.optDouble("minute", Double.NaN);
                        if (!Double.isFinite(t)) continue;
                        String off = playerNames.get(
                                String.valueOf(sub.optLong("playerOut", 0)));
                        String on = playerNames.get(
                                String.valueOf(sub.optLong("playerIn", 0)));
                        if (off != null && onSince.containsKey(off)) {
                            double played = Math.max(0, t - onSince.remove(off));
                            Double prev = totals.get(off);
                            totals.put(off, (prev == null ? 0 : prev) + played);
                        }
                        if (on != null && !on.isEmpty()) onSince.put(on, t);
                    }
                }
            }
            if (onSince.isEmpty() && totals.isEmpty()) return;
            for (java.util.Map.Entry<String, Double> en : onSince.entrySet()) {
                double played = Math.max(0, end - en.getValue());
                Double prev = totals.get(en.getKey());
                totals.put(en.getKey(), (prev == null ? 0 : prev) + played);
            }
            m.lineupMinutes.putAll(totals);
            m.minutesSource = "lineup";
        } catch (Exception ignored) {
            // Minutes are an enhancement; a malformed formation must not
            // lose the imported match. Per-90 falls back to the estimate.
        }
    }

    /** A team name matches when it is equal or one contains the other ("Liverpool" vs
     * "Liverpool FC"). Case-insensitive. */
    static boolean nameMatches(String fileName, String fixtureName) {
        if (fileName == null || fixtureName == null) return false;
        String a = fileName.trim().toLowerCase(java.util.Locale.ROOT);
        String b = fixtureName.trim().toLowerCase(java.util.Locale.ROOT);
        return !a.isEmpty() && !b.isEmpty() && (a.equals(b) || a.contains(b) || b.contains(a));
    }

    /** One raw event -> zero, one or two canonical events (a card tag adds a Card event).
     * @param next the following raw event, or null — the pass-outcome rule reads it
     *        (next event Offside -> "Pass Offside", Interruption -> "Out", kloppy v2). */
    static List<StatsBombStore.Event> convertEvent(JSONObject raw, JSONObject next, int index,
                                                   Map<String, String> teamNames,
                                                   Map<String, String> playerNames) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        int eventId = raw.optInt("eventId", -1);
        int subEventId = raw.optInt("subEventId", -1);
        String periodRaw = raw.optString("matchPeriod", "");
        int period = periodOf(periodRaw);
        double eventSec = raw.optDouble("eventSec", 0);
        int base = periodBase(period);
        // Floor, never round: eventSec 528.586 is minute 8, second 48 (8:48.586),
        // not 8:49. StatsBomb's minute/second are the floored clock.
        int totalSec = base + (int) eventSec;
        int minute = totalSec / 60;
        int second = totalSec % 60;

        String teamId = String.valueOf(raw.optLong("teamId", 0));
        String team = teamNames.get(teamId);
        if (team == null) team = "";
        String playerId = String.valueOf(raw.optLong("playerId", 0));
        String player = "0".equals(playerId) ? "" : playerNames.get(playerId);
        if (player == null) player = "";

        List<Integer> tags = tagIds(raw.optJSONArray("tags"));
        String bodyPart = bodyPartOf(tags);
        double[] start = pos(raw, 0);
        double[] end = pos(raw, 1);

        StatsBombStore.Event e = newEvent(raw, index, period, minute, second, totalSec,
                team, player, bodyPart);
        boolean interception = tags.contains(TAG_INTERCEPTION);

        switch (eventId) {
            case PASS:
                e.type = "Pass";
                e.outcome = passOutcomeWithNext(tags, next);
                e.x = start[0];
                e.y = start[1];
                if (tags.contains(TAG_BLOCKED)) {
                    // A blocked pass ends where it started (kloppy).
                    e.endX = start[0];
                    e.endY = start[1];
                } else {
                    e.endX = end[0];
                    e.endY = end[1];
                }
                break;
            case SHOT:
                e.type = "Shot";
                e.outcome = shotOutcome(tags);
                e.x = start[0];
                e.y = start[1];
                double[] shotEnd = shotEndCoords(tags, start);
                e.endX = shotEnd[0];
                e.endY = shotEnd[1];
                // A free-kick shot is still a free kick; a penalty is "Other" (there is no
                // StatsBomb play pattern "From Penalty").
                if (subEventId == FK_FREE_KICK_SHOT) e.playPattern = "From Free Kick";
                else if (subEventId == FK_PENALTY) e.playPattern = "Other";
                break;
            case FREE_KICK:
                if (subEventId == FK_FREE_KICK_SHOT || subEventId == FK_PENALTY) {
                    // The ONLY record of a free-kick shot / penalty in both the
                    // raw figshare files and the processed-v2 mirror is this
                    // Free Kick event (verified 29 Dec 2026 on the full
                    // Wyscout WC 2018 + Euro 2016 files and mirror match
                    // 2057956: no duplicate Shot event exists). Convert it
                    // as the shot it is; dropping it silently deleted every
                    // penalty/free-kick goal from scores and VAEP labels.
                    // Shootout kicks (period P) are not match play.
                    if (period == 5) return out;
                    e.type = "Shot";
                    e.outcome = shotOutcome(tags);
                    e.x = start[0];
                    e.y = start[1];
                    double[] fkShotEnd = shotEndCoords(tags, start);
                    e.endX = fkShotEnd[0];
                    e.endY = fkShotEnd[1];
                    e.playPattern = subEventId == FK_FREE_KICK_SHOT
                            ? "From Free Kick" : "Other";
                    break;
                }
                e.type = "Pass";
                e.outcome = passOutcomeWithNext(tags, next);
                e.playPattern = freeKickPattern(subEventId);
                e.x = start[0];
                e.y = start[1];
                e.endX = end[0];
                e.endY = end[1];
                break;
            case DUEL:
                e.type = "Duel";
                if (tags.contains(703)) e.outcome = "Won";
                else if (tags.contains(701)) e.outcome = "Lost";
                else if (tags.contains(702)) e.outcome = "Neutral";
                e.x = start[0];
                e.y = start[1];
                e.endX = end[0];
                e.endY = end[1];
                break;
            case FOUL:
                e.type = "Foul Committed";
                e.x = start[0];
                e.y = start[1];
                e.endX = end[0];
                e.endY = end[1];
                // A card tag adds a second event at the same spot (kloppy).
                String card = cardOf(tags);
                if (card != null) {
                    StatsBombStore.Event cardEvent = newEvent(raw, index, period, minute,
                            second, totalSec, team, player, bodyPart);
                    cardEvent.id = e.id + "-card";
                    cardEvent.type = "Card";
                    cardEvent.outcome = card;
                    cardEvent.x = start[0];
                    cardEvent.y = start[1];
                    out.add(cardEvent);
                }
                break;
            case SAVE:
                e.type = "Goal Keeper";
                // The keeper's own location as stored (positions[1]); kloppy inverts it
                // into the shooter's frame, Trequo keeps the keeper's own frame.
                e.x = end[0];
                e.y = end[1];
                break;
            case GOALKEEPER:
                e.type = "Goal Keeper";
                e.x = start[0];
                e.y = start[1];
                e.endX = end[0];
                e.endY = end[1];
                break;
            case OTHERS_ON_BALL:
                if (subEventId == OTHERS_ACCELERATION) return out;
                if (subEventId == OTHERS_CLEARANCE) {
                    e.type = "Clearance";
                } else if (subEventId == OTHERS_TOUCH && tags.contains(1302)) {
                    e.type = "Miscontrol";
                } else {
                    e.type = "Ball Recovery";
                }
                e.x = start[0];
                e.y = start[1];
                e.endX = end[0];
                e.endY = end[1];
                break;
            case OFFSIDE:
            case INTERRUPTION:
                // Offside is consumed as a pass outcome; interruptions are ball-out markers.
                return out;
            default:
                return out;
        }

        // Own goals arrive tagged (102) on a Clearance/Touch/Pass, never as
        // a Shot; without this the goal vanished from VAEP labels (12 in
        // Wyscout WC 2018, 3 in Euro 2016). VaepModel reads a non-shot
        // "Own Goal" outcome as Result.OWN_GOAL for the acting team.
        if (tags.contains(TAG_OWN_GOAL) && !"Shot".equals(e.type)) {
            e.outcome = "Own Goal";
        }

        // The Interception tag (1401) re-types Duel / Recovery / Miscontrol and is inserted
        // BEFORE Pass / Clearance. Unlike kloppy, Trequo never drops the preceding event.
        if (interception) {
            if ("Duel".equals(e.type) || "Ball Recovery".equals(e.type)
                    || "Miscontrol".equals(e.type)) {
                e.type = "Interception";
            } else if ("Pass".equals(e.type) || "Clearance".equals(e.type)) {
                StatsBombStore.Event inter = newEvent(raw, index, period, minute, second,
                        totalSec, team, player, bodyPart);
                inter.id = e.id + "-interception";
                inter.type = "Interception";
                inter.x = start[0];
                inter.y = start[1];
                out.add(inter);
            }
        }
        out.add(e);
        return out;
    }

    static StatsBombStore.Event newEvent(JSONObject raw, int index, int period, int minute,
                                         int second, int totalSec, String team, String player,
                                         String bodyPart) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = String.valueOf(raw.optLong("id", 0));
        e.index = index;
        e.period = period;
        e.minute = minute;
        e.second = second;
        e.timestamp = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d.000",
                totalSec / 3600, (totalSec / 60) % 60, totalSec % 60);
        e.team = team;
        e.player = player;
        e.bodyPart = bodyPart;
        e.outcome = "";
        e.playPattern = "";
        e.position = "";
        e.recipient = "";
        return e;
    }

    static int periodOf(String p) {
        if ("1H".equals(p)) return 1;
        if ("2H".equals(p)) return 2;
        if ("E1".equals(p)) return 3;
        if ("E2".equals(p)) return 4;
        if ("P".equals(p)) return 5;
        return 0;
    }

    static int periodBase(int period) {
        switch (period) {
            case 1:
                return 0;
            case 2:
                return 2700;
            case 3:
                return 5400;
            case 4:
                return 6300;
            case 5:
                return 7200;
            default:
                return 0;
        }
    }

    static List<Integer> tagIds(JSONArray tags) {
        List<Integer> out = new ArrayList<>();
        if (tags == null) return out;
        for (int i = 0; i < tags.length(); i++) {
            JSONObject t = tags.optJSONObject(i);
            if (t != null) out.add(t.optInt("id", 0));
        }
        return out;
    }

    static String bodyPartOf(List<Integer> tags) {
        if (tags.contains(TAG_LEFT_FOOT)) return "Left Foot";
        if (tags.contains(TAG_RIGHT_FOOT)) return "Right Foot";
        if (tags.contains(TAG_HEAD_BODY)) return "Head";
        return "";
    }

    static String cardOf(List<Integer> tags) {
        if (tags.contains(TAG_RED_CARD)) return "Red Card";
        if (tags.contains(TAG_SECOND_YELLOW_CARD)) return "Second Yellow Card";
        if (tags.contains(TAG_YELLOW_CARD)) return "Yellow Card";
        return null;
    }

    static String freeKickPattern(int subEventId) {
        switch (subEventId) {
            case FK_CORNER:
                return "From Corner";
            case FK_FREE_KICK:
            case FK_FREE_KICK_CROSS:
                return "From Free Kick";
            case FK_GOAL_KICK:
                return "From Goal Kick";
            case FK_THROW_IN:
                return "From Throw In";
            default:
                return "From Free Kick";
        }
    }

    /**
     * Pass outcome (kloppy v2): ACCURATE -> complete (no outcome), NOT_ACCURATE -> Incomplete,
     * next event Offside -> "Pass Offside", next event Interruption / Ball Out -> "Out".
     */
    static String passOutcomeWithNext(List<Integer> tags, JSONObject next) {
        if (tags.contains(TAG_ACCURATE)) return "";
        if (tags.contains(TAG_NOT_ACCURATE)) return "Incomplete";
        if (next != null) {
            int nextId = next.optInt("eventId", -1);
            if (nextId == OFFSIDE) return "Pass Offside";
            if (nextId == INTERRUPTION) return "Out";
        }
        return "";
    }

    /** Shot result from the tags (kloppy v2): GOAL -> Goal, BLOCKED -> Blocked, POST zones ->
     * Saved to Post, OFF_TARGET zones -> Off T, ON_GOAL zones -> Saved. */
    static String shotOutcome(List<Integer> tags) {
        if (tags.contains(TAG_GOAL)) return "Goal";
        if (tags.contains(TAG_OWN_GOAL)) return "Own Goal";
        if (tags.contains(TAG_BLOCKED)) return "Blocked";
        for (int t : tags) {
            if (t >= 1217 && t <= 1223) return "Saved to Post";
        }
        for (int t : tags) {
            if (t >= 1210 && t <= 1216) return "Off T";
        }
        for (int t : tags) {
            if (t >= 1201 && t <= 1209) return "Saved";
        }
        return "Off T";
    }

    /**
     * Shot end point, estimated from the shot-zone tags (kloppy v2's
     * {@code _create_shot_result_coordinates}). The raw file's positions[1] is a
     * (0,0)/(100,100) placeholder for shots and must NOT be used. The tag numbers do NOT
     * group by arithmetic: the sets below are kloppy's {@code wyscout_tags.py} constants
     * verbatim (GOAL_LOW_CENTER 1201, GOAL_LOW_RIGHT 1202, GOAL_CENTER 1203,
     * GOAL_CENTER_LEFT 1204, GOAL_LOW_LEFT 1205, GOAL_CENTER_RIGHT 1206,
     * GOAL_HIGH_CENTER 1207, GOAL_HIGH_LEFT 1208, GOAL_HIGH_RIGHT 1209; OUT 1210–1216;
     * POST 1217–1223). The y in kloppy's 0–100 frame is the zone's position ACROSS the
     * goal mouth (left/centre/right), not its height: centre -> 50, right -> 55 (60 off
     * target), left -> 45 (40 off target); post left -> 55.38, post right -> 44.62.
     * Returned in the canonical frame (x 120, y scaled by 0.8).
     */
    static double[] shotEndCoords(List<Integer> tags, double[] start) {
        if (hasAny(tags, 1201, 1203, 1207, 1214, 1221)) return new double[]{120.0, 40.0};
        if (hasAny(tags, 1202, 1206, 1209)) return new double[]{120.0, 44.0};
        if (hasAny(tags, 1204, 1205, 1208)) return new double[]{120.0, 36.0};
        if (hasAny(tags, 1210, 1213, 1216)) return new double[]{120.0, 48.0};
        if (hasAny(tags, 1211, 1212, 1215)) return new double[]{120.0, 32.0};
        if (hasAny(tags, 1218, 1219, 1222)) return new double[]{120.0, 44.304};
        if (hasAny(tags, 1217, 1220, 1223)) return new double[]{120.0, 35.696};
        if (tags.contains(TAG_BLOCKED)) return new double[]{start[0], start[1]};
        return new double[]{120.0, 40.0};
    }

    static boolean hasAny(List<Integer> tags, int... ids) {
        for (int id : ids) {
            if (tags.contains(id)) return true;
        }
        return false;
    }

    /**
     * One raw positions entry mapped to the canonical frame. Returns NaN coords when the
     * entry is missing — the caller then keeps a location-less event, never (0, 0).
     * A (0,0)/(100,100) placeholder is kept as-is for non-shot events only where it is a
     * real coordinate; shots never call this for their end point.
     */
    static double[] pos(JSONObject raw, int which) {
        JSONArray positions = raw.optJSONArray("positions");
        if (positions == null || positions.length() <= which) {
            return new double[]{Double.NaN, Double.NaN};
        }
        JSONObject p = positions.optJSONObject(which);
        if (p == null) return new double[]{Double.NaN, Double.NaN};
        double x = p.optDouble("x", Double.NaN);
        double y = p.optDouble("y", Double.NaN);
        if (Double.isNaN(x) || Double.isNaN(y)) return new double[]{Double.NaN, Double.NaN};
        return new double[]{
                PitchNormalizer.clamp(x * 120.0 / 100.0, 120.0),
                PitchNormalizer.clamp(y * 80.0 / 100.0, 80.0)};
    }
}
