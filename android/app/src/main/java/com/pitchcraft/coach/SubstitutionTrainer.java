package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Data-backed substitution practice. Bundled records are explicitly a sample, never a live feed. */
final class SubstitutionTrainer {
    private SubstitutionTrainer() {}

    static final class BenchPlayer {
        final String name;
        final int number;

        BenchPlayer(String name, int number) {
            this.name = name;
            this.number = number;
        }
    }

    static final class Shot {
        final int minute;
        final int second;
        final String team;
        final String player;
        final String outcome;
        final double xg;

        Shot(int minute, int second, String team, String player, String outcome, double xg) {
            this.minute = minute;
            this.second = second;
            this.team = team;
            this.player = player;
            this.outcome = outcome;
            this.xg = xg;
        }
    }

    static final class Totals {
        int shots;
        double xg;
    }

    static final class Sample {
        final JSONObject match;
        final JSONObject moment;
        final JSONObject actual;
        final JSONObject window;
        final String source;
        final String sourceUrl;
        final int sampleEventCount;
        final int fullMatchEventCount;
        final int sampleShotCount;
        final List<BenchPlayer> bench;
        final List<Shot> shots;

        Sample(JSONObject match, JSONObject moment, JSONObject actual, JSONObject window,
               String source, String sourceUrl, int sampleEventCount, int fullMatchEventCount,
               int sampleShotCount, List<BenchPlayer> bench, List<Shot> shots) {
            this.match = match;
            this.moment = moment;
            this.actual = actual;
            this.window = window;
            this.source = source;
            this.sourceUrl = sourceUrl;
            this.sampleEventCount = sampleEventCount;
            this.fullMatchEventCount = fullMatchEventCount;
            this.sampleShotCount = sampleShotCount;
            this.bench = bench;
            this.shots = shots;
        }

        Totals totalsFor(String team, int startMinuteInclusive, int endMinuteExclusive) {
            Totals totals = new Totals();
            for (Shot shot : shots) {
                if (!team.equals(shot.team) || shot.minute < startMinuteInclusive || shot.minute >= endMinuteExclusive) continue;
                totals.shots++;
                totals.xg += shot.xg;
            }
            return totals;
        }

        List<Shot> shotsBetween(int startMinuteInclusive, int endMinuteExclusive) {
            List<Shot> selected = new ArrayList<>();
            for (Shot shot : shots) {
                if (shot.minute >= startMinuteInclusive && shot.minute < endMinuteExclusive) selected.add(shot);
            }
            return selected;
        }
    }

    static Sample parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (!root.optBoolean("sample", false) || root.optBoolean("live", true)) {
            throw new IllegalArgumentException("Substitution practice must identify its data as an offline sample.");
        }
        String source = requiredString(root, "source");
        if (!"StatsBomb Open Data".equals(source)) {
            throw new IllegalArgumentException("The sample source label is missing or unexpected.");
        }
        JSONObject match = requiredObject(root, "match");
        JSONObject moment = requiredObject(root, "moment");
        JSONObject actual = requiredObject(root, "actual");
        JSONObject window = requiredObject(root, "window");
        int sampleEvents = root.optInt("sampleEventCount", 0);
        int fullEvents = root.optInt("fullMatchEventCount", 0);
        if (sampleEvents <= 0 || fullEvents < sampleEvents) {
            throw new IllegalArgumentException("The sample event counts are not valid.");
        }
        if (window.optInt("startMinute", -1) < 0
                || window.optInt("endMinuteExclusive", -1) <= window.optInt("startMinute", -1)) {
            throw new IllegalArgumentException("The xG window is not valid.");
        }

        JSONArray benchJson = moment.optJSONArray("bench");
        if (benchJson == null || benchJson.length() == 0) throw new IllegalArgumentException("The real bench is missing.");
        List<BenchPlayer> bench = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < benchJson.length(); i++) {
            JSONObject item = benchJson.optJSONObject(i);
            if (item == null) continue;
            String name = requiredString(item, "name");
            int number = item.optInt("number", 0);
            if (number < 1 || number > 99 || !names.add(name)) throw new IllegalArgumentException("The bench contains an invalid player.");
            bench.add(new BenchPlayer(name, number));
        }
        String actualOn = requiredString(actual, "playerOn");
        if (!names.contains(actualOn)) throw new IllegalArgumentException("The recorded replacement is not on the supplied bench.");

        JSONArray shotsJson = root.optJSONArray("shots");
        if (shotsJson == null || shotsJson.length() == 0 || root.optInt("sampleShotCount", -1) != shotsJson.length()) {
            throw new IllegalArgumentException("The sample shot records are incomplete.");
        }
        List<Shot> shots = new ArrayList<>();
        String home = requiredString(match, "home");
        String away = requiredString(match, "away");
        for (int i = 0; i < shotsJson.length(); i++) {
            JSONObject item = shotsJson.optJSONObject(i);
            if (item == null) continue;
            int minute = item.optInt("minute", -1);
            int second = item.optInt("second", -1);
            String team = requiredString(item, "team");
            String player = requiredString(item, "player");
            String outcome = requiredString(item, "outcome");
            double xg = item.optDouble("xg", Double.NaN);
            if (minute < 0 || minute > 130 || second < 0 || second > 59
                    || (!home.equals(team) && !away.equals(team))
                    || Double.isNaN(xg) || Double.isInfinite(xg) || xg < 0 || xg > 1) {
                throw new IllegalArgumentException("A sample shot record is invalid.");
            }
            shots.add(new Shot(minute, second, team, player, outcome, xg));
        }
        return new Sample(match, moment, actual, window, source, requiredString(root, "sourceUrl"),
                sampleEvents, fullEvents, shotsJson.length(), bench, shots);
    }

    private static JSONObject requiredObject(JSONObject parent, String key) {
        JSONObject value = parent.optJSONObject(key);
        if (value == null) throw new IllegalArgumentException("Missing sample object: " + key);
        return value;
    }

    private static String requiredString(JSONObject parent, String key) {
        String value = parent.optString(key, "").trim();
        if (value.isEmpty() || "null".equals(value)) throw new IllegalArgumentException("Missing sample value: " + key);
        return value;
    }
}
