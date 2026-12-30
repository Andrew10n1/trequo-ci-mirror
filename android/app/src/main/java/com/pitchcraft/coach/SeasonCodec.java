package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Lane S5 — persistence for season state (season, objectives, reviews, squad,
 * portfolio) as one JSON document.
 *
 * Android org.json rules honoured (learned the hard way, PR #22):
 * JSONException is CHECKED in android.jar, so every call site handles it;
 * optString on a JSON-null field returns the literal string "null" on
 * Android, so nullable values are read via opt() with a type check, and
 * nulls are encoded by omitting the key.
 *
 * Storage itself is deliberately not owned here: the caller persists the
 * string through the app's existing store (PitchCraftStore) under
 * {@link #STORE_KEY}. That keeps this lane out of hot files and lets the
 * merge queue wire storage in one line.
 */
final class SeasonCodec {
    private SeasonCodec() {}

    static final String STORE_KEY = "season.campaign.v1";
    static final int SCHEMA_VERSION = 1;

    static final class State {
        SeasonCampaign.Season season;
        SeasonBoard.Objectives objectives;
        final List<SeasonBoard.Review> reviews = new ArrayList<>();
        List<SeasonDevelopment.PlayerState> squad = new ArrayList<>();
        SeasonPortfolio.Portfolio portfolio = new SeasonPortfolio.Portfolio();
        double budgetHealth = 60; // modelled index, labelled wherever shown
        int lastReviewMatchweek = 0;
        int ultimatumsSeen = 0;
    }

    static State newSeason(String seasonId, String learnerClubName) {
        State st = new State();
        st.season = SeasonCampaign.defaultSeason(seasonId, learnerClubName);
        st.objectives = SeasonBoard.objectivesFor(st.season);
        st.squad = SeasonDevelopment.defaultSquad();
        return st;
    }

    // ---------------------------------------------------------------- encode

    static String encode(State st) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", SCHEMA_VERSION);
            root.put("budgetHealth", st.budgetHealth);
            root.put("lastReviewMatchweek", st.lastReviewMatchweek);
            root.put("ultimatumsSeen", st.ultimatumsSeen);

            JSONObject season = new JSONObject();
            season.put("id", st.season.id);
            season.put("promotionPlaces", st.season.promotionPlaces);
            season.put("playoffPlaces", st.season.playoffPlaces);
            season.put("relegationPlaces", st.season.relegationPlaces);
            season.put("nextFixtureId", st.season.nextFixtureId);
            JSONArray clubs = new JSONArray();
            for (SeasonCampaign.Club c : st.season.clubs) {
                JSONObject o = new JSONObject();
                o.put("id", c.id); o.put("name", c.name);
                o.put("strength", c.strength); o.put("learner", c.learnerClub);
                clubs.put(o);
            }
            season.put("clubs", clubs);
            JSONArray fixtures = new JSONArray();
            for (SeasonCampaign.Fixture f : st.season.fixtures) {
                JSONObject o = new JSONObject();
                o.put("id", f.id);
                o.put("competition", f.competition.name());
                o.put("round", f.round);
                o.put("home", f.homeId); o.put("away", f.awayId);
                o.put("played", f.played);
                o.put("hg", f.homeGoals); o.put("ag", f.awayGoals);
                o.put("settledBy", f.settledBy);
                o.put("hp", f.homePens); o.put("ap", f.awayPens);
                o.put("hxg", f.homeXg); o.put("axg", f.awayXg);
                fixtures.put(o);
            }
            season.put("fixtures", fixtures);
            root.put("season", season);

            JSONObject obj = new JSONObject();
            obj.put("targetPosition", st.objectives.targetPosition);
            obj.put("cupTarget", st.objectives.cupTarget);
            obj.put("youthTarget", st.objectives.youthMinutesShareTarget);
            obj.put("budgetFloor", st.objectives.budgetHealthFloor);
            root.put("objectives", obj);

            JSONArray reviews = new JSONArray();
            for (SeasonBoard.Review r : st.reviews) {
                JSONObject o = new JSONObject();
                o.put("matchweek", r.matchweek);
                o.put("verdict", r.verdict.name());
                o.put("resultsScore", r.resultsScore);
                o.put("processScore", r.processScore);
                o.put("newDecisionType", r.newDecisionType);
                o.put("lines", stringArray(r.lines));
                o.put("consequences", stringArray(r.consequences));
                reviews.put(o);
            }
            root.put("reviews", reviews);

            JSONArray squad = new JSONArray();
            for (SeasonDevelopment.PlayerState p : st.squad) {
                JSONObject o = new JSONObject();
                o.put("id", p.id); o.put("name", p.name); o.put("age", p.age);
                o.put("group", p.positionGroup);
                o.put("rating", p.rating); o.put("potential", p.potential);
                o.put("morale", p.morale); o.put("form", p.form);
                o.put("injuryWeeksLeft", p.injuryWeeksLeft);
                o.put("minutes", p.minutesThisSeason);
                o.put("minutesLastWeek", p.minutesLastWeek);
                o.put("roleFit", p.roleFit);
                JSONArray hist = new JSONArray();
                for (Double d : p.ratingHistory) hist.put(d.doubleValue());
                o.put("ratingHistory", hist);
                squad.put(o);
            }
            root.put("squad", squad);

            JSONObject portfolio = new JSONObject();
            portfolio.put("nextId", st.portfolio.nextId);
            JSONArray entries = new JSONArray();
            for (SeasonPortfolio.Entry e : st.portfolio.entries) {
                JSONObject o = new JSONObject();
                o.put("id", e.id); o.put("type", e.type.name());
                o.put("matchweek", e.matchweek);
                o.put("context", e.context); o.put("decision", e.decision);
                o.put("prediction", e.prediction);
                o.put("predictedProbability", e.predictedProbability);
                o.put("outcome", e.outcome);
                // Null predictionHeld is encoded by omitting the key: avoids
                // JSONObject.NULL and the Android optString "null" trap alike.
                if (e.predictionHeld != null) {
                    o.put("predictionHeld", e.predictionHeld.booleanValue());
                }
                o.put("rubricScore", e.rubricScore);
                o.put("coachKChallenge", e.coachKChallenge);
                entries.put(o);
            }
            portfolio.put("entries", entries);
            root.put("portfolio", portfolio);
            return root.toString();
        } catch (JSONException e) {
            // Encoding our own in-memory state should never fail; if it does,
            // surface empty rather than persisting a corrupt half-document.
            return "";
        }
    }

    // ---------------------------------------------------------------- decode

    /** Returns null on absent/corrupt/foreign data — caller starts fresh. */
    static State decode(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (root.optInt("v", -1) != SCHEMA_VERSION) return null;
            State st = new State();
            st.budgetHealth = root.optDouble("budgetHealth", 60);
            st.lastReviewMatchweek = root.optInt("lastReviewMatchweek", 0);
            st.ultimatumsSeen = root.optInt("ultimatumsSeen", 0);

            JSONObject season = root.optJSONObject("season");
            if (season == null) return null;
            SeasonCampaign.Season s = new SeasonCampaign.Season(
                    optString(season, "id", "season"),
                    season.optInt("promotionPlaces", 2),
                    season.optInt("playoffPlaces", 2),
                    season.optInt("relegationPlaces", 3));
            JSONArray clubs = season.optJSONArray("clubs");
            if (clubs == null) return null;
            for (int i = 0; i < clubs.length(); i++) {
                JSONObject o = clubs.optJSONObject(i);
                if (o == null) continue;
                s.clubs.add(new SeasonCampaign.Club(
                        optString(o, "id", "club" + i),
                        optString(o, "name", "Fictional FC"),
                        o.optDouble("strength", 65),
                        o.optBoolean("learner", false)));
            }
            JSONArray fixtures = season.optJSONArray("fixtures");
            if (fixtures == null) return null;
            int maxFixtureId = 0;
            for (int i = 0; i < fixtures.length(); i++) {
                JSONObject o = fixtures.optJSONObject(i);
                if (o == null) continue;
                SeasonCampaign.Fixture f = new SeasonCampaign.Fixture(
                        o.optInt("id", i + 1),
                        "CUP".equals(optString(o, "competition", "LEAGUE"))
                                ? SeasonCampaign.Competition.CUP
                                : SeasonCampaign.Competition.LEAGUE,
                        o.optInt("round", 1),
                        optString(o, "home", ""), optString(o, "away", ""));
                f.played = o.optBoolean("played", false);
                f.homeGoals = o.optInt("hg", 0); f.awayGoals = o.optInt("ag", 0);
                f.settledBy = optString(o, "settledBy", "");
                f.homePens = o.optInt("hp", 0); f.awayPens = o.optInt("ap", 0);
                f.homeXg = o.optDouble("hxg", -1); f.awayXg = o.optDouble("axg", -1);
                s.fixtures.add(f);
                maxFixtureId = Math.max(maxFixtureId, f.id);
            }
            s.nextFixtureId = Math.max(season.optInt("nextFixtureId", 1), maxFixtureId + 1);
            st.season = s;

            JSONObject obj = root.optJSONObject("objectives");
            st.objectives = obj == null ? SeasonBoard.objectivesFor(s)
                    : new SeasonBoard.Objectives(
                            obj.optInt("targetPosition", 6),
                            optString(obj, "cupTarget", "Reach the cup quarter-final"),
                            obj.optDouble("youthTarget", 0.18),
                            obj.optDouble("budgetFloor", 45));

            JSONArray reviews = root.optJSONArray("reviews");
            if (reviews != null) {
                for (int i = 0; i < reviews.length(); i++) {
                    JSONObject o = reviews.optJSONObject(i);
                    if (o == null) continue;
                    SeasonBoard.Review r = new SeasonBoard.Review();
                    r.matchweek = o.optInt("matchweek", 0);
                    r.verdict = parseVerdict(optString(o, "verdict", "ON_TRACK"));
                    r.resultsScore = o.optDouble("resultsScore", 0);
                    r.processScore = o.optDouble("processScore", 0);
                    r.newDecisionType = o.optBoolean("newDecisionType", false);
                    readStrings(o.optJSONArray("lines"), r.lines);
                    readStrings(o.optJSONArray("consequences"), r.consequences);
                    st.reviews.add(r);
                }
            }

            JSONArray squad = root.optJSONArray("squad");
            if (squad != null) {
                for (int i = 0; i < squad.length(); i++) {
                    JSONObject o = squad.optJSONObject(i);
                    if (o == null) continue;
                    SeasonDevelopment.PlayerState p = new SeasonDevelopment.PlayerState(
                            optString(o, "id", "p" + i),
                            optString(o, "name", "Fictional Player"),
                            o.optInt("age", 24),
                            optString(o, "group", "MID"),
                            o.optDouble("rating", 65),
                            o.optDouble("potential", 70));
                    p.morale = o.optDouble("morale", 60);
                    p.form = o.optDouble("form", 0);
                    p.injuryWeeksLeft = o.optInt("injuryWeeksLeft", 0);
                    p.minutesThisSeason = o.optInt("minutes", 0);
                    p.minutesLastWeek = o.optInt("minutesLastWeek", 0);
                    p.roleFit = o.optDouble("roleFit", 0.8);
                    JSONArray hist = o.optJSONArray("ratingHistory");
                    if (hist != null && hist.length() > 0) {
                        p.ratingHistory.clear();
                        for (int j = 0; j < hist.length(); j++) {
                            p.ratingHistory.add(hist.optDouble(j, p.rating));
                        }
                    }
                    st.squad.add(p);
                }
            }

            JSONObject portfolio = root.optJSONObject("portfolio");
            if (portfolio != null) {
                JSONArray entries = portfolio.optJSONArray("entries");
                int maxId = 0;
                if (entries != null) {
                    for (int i = 0; i < entries.length(); i++) {
                        JSONObject o = entries.optJSONObject(i);
                        if (o == null) continue;
                        SeasonPortfolio.Entry e = new SeasonPortfolio.Entry(
                                o.optInt("id", i + 1),
                                parseType(optString(o, "type", "SELECTION")),
                                o.optInt("matchweek", 0),
                                optString(o, "context", ""),
                                optString(o, "decision", ""),
                                optString(o, "prediction", ""),
                                o.optDouble("predictedProbability", -1));
                        e.outcome = optString(o, "outcome", "");
                        Object held = o.opt("predictionHeld");
                        if (held instanceof Boolean) e.predictionHeld = (Boolean) held;
                        e.rubricScore = o.optDouble("rubricScore", -1);
                        e.coachKChallenge = optString(o, "coachKChallenge", "");
                        st.portfolio.entries.add(e);
                        maxId = Math.max(maxId, e.id);
                    }
                }
                st.portfolio.nextId = Math.max(portfolio.optInt("nextId", 1), maxId + 1);
            }
            return st;
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * JSON-null-safe string read: Android optString returns the literal
     * string "null" for a JSON-null field, so read via opt() and type-check
     * instead. A stored literal "null" string still round-trips correctly.
     */
    private static String optString(JSONObject o, String key, String fallback) {
        if (o == null) return fallback;
        Object v = o.opt(key);
        return v instanceof String ? (String) v : fallback;
    }

    private static JSONArray stringArray(List<String> values) {
        JSONArray arr = new JSONArray();
        for (String v : values) arr.put(v);
        return arr;
    }

    private static void readStrings(JSONArray arr, List<String> into) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            Object v = arr.opt(i);
            if (v instanceof String) into.add((String) v);
        }
    }

    private static SeasonBoard.Verdict parseVerdict(String name) {
        try { return SeasonBoard.Verdict.valueOf(name); }
        catch (IllegalArgumentException e) { return SeasonBoard.Verdict.ON_TRACK; }
    }

    private static SeasonPortfolio.DecisionType parseType(String name) {
        try { return SeasonPortfolio.DecisionType.valueOf(name); }
        catch (IllegalArgumentException e) { return SeasonPortfolio.DecisionType.SELECTION; }
    }
}
