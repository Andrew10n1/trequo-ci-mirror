package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Cross-match history (audit-fixes-data #18, 4 Dec 2026): per-match summaries, the same
 * metric across matches, and per-opponent cards that reuse the learner's scout note.
 *
 * A summary is arithmetic over a {@link MatchDataReport} — events, goals, shots, provider
 * xG when a shot carries it, thirds — never an invented number. The scout note is the
 * learner's own line, stored with the summary and shown again on the opponent's card.
 * Additive key "match.history.v1", device only. Corrupt blobs are never overwritten
 * (J11 class, same rule as MatchClipStore): archive() refuses and leaves the blob alone.
 */
final class MatchHistoryStore {
    static final String KEY = "match.history.v1";
    static final int MAX_MATCHES = 200;
    static final int MAX_OPPONENT = 60;
    static final int MAX_NOTE = 200;

    static final class Summary {
        long at;
        String opponent = "";
        int n;
        int goalsUs;
        int goalsThem;
        int shotsUs;
        int shotsThem;
        double xgUs;
        double xgThem;
        final int[] zonesUs = new int[3];
        final int[] zonesThem = new int[3];
        String note = "";
    }

    /** One point on a same-metric-across-matches trend: when, against whom, the value. */
    static final class TrendPoint {
        final long at;
        final String opponent;
        final double value;

        TrendPoint(long at, String opponent, double value) {
            this.at = at;
            this.opponent = opponent;
            this.value = value;
        }
    }

    /** The opponent card: matches, W/D/L, the last result, and the latest scout note. */
    static final class OpponentCard {
        final String opponent;
        final int matches;
        final int wins;
        final int draws;
        final int losses;
        final String lastResult;
        final String latestNote;
        final long lastAt;

        OpponentCard(String opponent, int matches, int wins, int draws, int losses,
                     String lastResult, String latestNote, long lastAt) {
            this.opponent = opponent;
            this.matches = matches;
            this.wins = wins;
            this.draws = draws;
            this.losses = losses;
            this.lastResult = lastResult;
            this.latestNote = latestNote;
            this.lastAt = lastAt;
        }
    }

    private final KeyValueStore store;

    MatchHistoryStore(KeyValueStore store) {
        this.store = store;
    }

    List<Summary> all() {
        List<Summary> p = parseStrict(store.get(KEY, ""));
        return p == null ? new ArrayList<>() : p;
    }

    Summary last() {
        List<Summary> list = all();
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    /** Archives a match report; returns the summary, or null when there is nothing to archive
     * or the stored history is unreadable (the blob is left untouched). */
    Summary archive(MatchDataReport report, String opponent, String note, long at) {
        if (report == null || report.n == 0) return null;
        List<Summary> list = parseStrict(store.get(KEY, ""));
        if (list == null) {
            android.util.Log.w("TrequoHistory", "Match not archived: stored history is unreadable, keeping the blob untouched");
            return null;
        }
        Summary s = new Summary();
        s.at = at;
        s.opponent = clean(opponent, MAX_OPPONENT);
        s.note = clean(note, MAX_NOTE);
        s.n = report.n;
        s.goalsUs = report.countOf("goal", "us");
        s.goalsThem = report.countOf("goal", "them");
        s.shotsUs = report.countOf("shot", "us") + s.goalsUs;
        s.shotsThem = report.countOf("shot", "them") + s.goalsThem;
        s.xgUs = round4(report.xgUs);
        s.xgThem = round4(report.xgThem);
        System.arraycopy(report.zonesUs, 0, s.zonesUs, 0, 3);
        System.arraycopy(report.zonesThem, 0, s.zonesThem, 0, 3);
        list.add(s);
        while (list.size() > MAX_MATCHES) list.remove(0);
        write(list);
        return s;
    }

    /** One metric across matches, oldest first. Unknown metrics read as an empty trend. */
    List<TrendPoint> trend(String metric) {
        List<TrendPoint> out = new ArrayList<>();
        if (metric == null) return out;
        for (Summary s : all()) {
            switch (metric) {
                case "n": out.add(new TrendPoint(s.at, s.opponent, s.n)); break;
                case "goalsUs": out.add(new TrendPoint(s.at, s.opponent, s.goalsUs)); break;
                case "goalsThem": out.add(new TrendPoint(s.at, s.opponent, s.goalsThem)); break;
                case "shotsUs": out.add(new TrendPoint(s.at, s.opponent, s.shotsUs)); break;
                case "shotsThem": out.add(new TrendPoint(s.at, s.opponent, s.shotsThem)); break;
                case "xgUs": out.add(new TrendPoint(s.at, s.opponent, s.xgUs)); break;
                case "xgThem": out.add(new TrendPoint(s.at, s.opponent, s.xgThem)); break;
                default: return out;
            }
        }
        return out;
    }

    /** The opponent card for one opponent (name matched case-insensitively), or null. */
    OpponentCard opponentCard(String opponent) {
        String name = opponent == null ? "" : opponent.trim().toLowerCase(java.util.Locale.ROOT);
        if (name.isEmpty()) return null;
        List<Summary> matches = new ArrayList<>();
        for (Summary s : all()) {
            if (name.equals(s.opponent.trim().toLowerCase(java.util.Locale.ROOT))) matches.add(s);
        }
        if (matches.isEmpty()) return null;
        int wins = 0, draws = 0, losses = 0;
        for (Summary m : matches) {
            if (m.goalsUs > m.goalsThem) wins++;
            else if (m.goalsUs < m.goalsThem) losses++;
            else draws++;
        }
        Summary last = matches.get(matches.size() - 1);
        String result = last.goalsUs > last.goalsThem ? "W" : last.goalsUs < last.goalsThem ? "L" : "D";
        String latestNote = "";
        for (int i = matches.size() - 1; i >= 0; i--) {
            if (!matches.get(i).note.isEmpty()) {
                latestNote = matches.get(i).note;
                break;
            }
        }
        return new OpponentCard(last.opponent, matches.size(), wins, draws, losses,
                result + " " + last.goalsUs + "-" + last.goalsThem, latestNote, last.at);
    }

    private void write(List<Summary> list) {
        try {
            JSONArray out = new JSONArray();
            for (Summary s : list) out.put(toJson(s));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("matches", out);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoHistory", "Match history not saved");
        }
    }

    private static JSONObject toJson(Summary s) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("at", s.at);
        o.put("opponent", s.opponent);
        o.put("n", s.n);
        o.put("goalsUs", s.goalsUs);
        o.put("goalsThem", s.goalsThem);
        o.put("shotsUs", s.shotsUs);
        o.put("shotsThem", s.shotsThem);
        o.put("xgUs", s.xgUs);
        o.put("xgThem", s.xgThem);
        o.put("zonesUs", new JSONArray().put(s.zonesUs[0]).put(s.zonesUs[1]).put(s.zonesUs[2]));
        o.put("zonesThem", new JSONArray().put(s.zonesThem[0]).put(s.zonesThem[1]).put(s.zonesThem[2]));
        o.put("note", s.note);
        return o;
    }

    /** Lenient read: anything unreadable is an empty list. Writers use parseStrict. */
    static List<Summary> parse(String raw) {
        List<Summary> p = parseStrict(raw);
        return p == null ? new ArrayList<>() : p;
    }

    /** Strict parse (J11 class): null when the stored blob is present but unreadable. */
    static List<Summary> parseStrict(String raw) {
        List<Summary> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("matches");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Summary s = new Summary();
                s.at = o.optLong("at", 0);
                s.opponent = o.optString("opponent", "");
                s.n = o.optInt("n", 0);
                s.goalsUs = o.optInt("goalsUs", 0);
                s.goalsThem = o.optInt("goalsThem", 0);
                s.shotsUs = o.optInt("shotsUs", 0);
                s.shotsThem = o.optInt("shotsThem", 0);
                s.xgUs = o.optDouble("xgUs", 0);
                s.xgThem = o.optDouble("xgThem", 0);
                JSONArray zu = o.optJSONArray("zonesUs");
                JSONArray zt = o.optJSONArray("zonesThem");
                for (int j = 0; j < 3; j++) {
                    if (zu != null) s.zonesUs[j] = zu.optInt(j, 0);
                    if (zt != null) s.zonesThem[j] = zt.optInt(j, 0);
                }
                s.note = o.optString("note", "");
                out.add(s);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static String clean(String value, int max) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }
}
