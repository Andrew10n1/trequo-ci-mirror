package com.pitchcraft.coach;

import android.app.Activity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The study-match sample: France 4–2 Croatia, World Cup Final, Luzhniki, 15 July 2018.
 *
 * Data is real StatsBomb Open Data (competition 43, season 3, match 8658), extracted — never
 * invented — by tools/extract_france_croatia_2018.py from data/events/8658.json and
 * data/matches/43/3.json, and bundled as the asset study_france_croatia_2018.json.
 *
 * The numbers, checked against the source file on 3 Dec 2026:
 * 23 shots (France 8, xG 1.098; Croatia 15, xG 1.48), 846 passes (France 292, 202 complete;
 * Croatia 554, 448 complete), 6 goals — 5 from shots plus Mandzukic's own goal at 17'.
 * The brief said "5 goals": that counts the goals from shots; the own goal makes six, and the
 * story shows all six, the own goal labelled as one.
 *
 * Minutes are StatsBomb event minutes. The broadcast clock showed one minute later for the
 * goals (Mandzukic OG 18', Perisic 28', Griezmann 38', Pogba 59', Mbappe 65', Mandzukic 69');
 * the asset carries both and the story says so.
 *
 * Pure data: no Android views, no playback. A missing or unreadable asset parses to an empty
 * sample, never a crash and never invented numbers.
 */
final class StudyMatchSample {
    static final String ASSET = "study_france_croatia_2018.json";
    /** Match identity for logged moments, the same rule clips use: moments saved against this
     * story carry this id, so they sit on this board and never on another match. */
    static final String MATCH_ID = "study:fra-cro-2018";

    static final class Shot {
        int minute;
        String timestamp = "";
        String team = ""; // "FRA" or "CRO"
        String player = "";
        double x; // StatsBomb 0..120, towards the goal on the right
        double y; // StatsBomb 0..80
        double endX;
        double endY;
        double xg;
        String outcome = "";
        String kind = "";
        String body = "";

        double x01() { return x / 120.0; }
        double y01() { return y / 80.0; }
        boolean goal() { return "Goal".equals(outcome); }
    }

    static final class Goal {
        int minute;
        int broadcast;
        String team = "";
        String scorer = "";
        String how = "";
        double xg;
    }

    /** One pass, compact: [minute, playerIndex, team, x, y, endX, endY, complete]. */
    static final class Pass {
        int minute;
        String player = "";
        String team = "";
        double x;
        double y;
        double endX;
        double endY;
        boolean complete;

        double x01() { return x / 120.0; }
        double y01() { return y / 80.0; }
        double endX01() { return endX / 120.0; }
        double endY01() { return endY / 80.0; }
    }

    static final class Counts {
        int shots;
        double xg;
        int goalsFromShots;
        int passes;
        int passesComplete;
        int duels;
        int duelsWon;
        int pressuresTotal;
        int pressuresAtt;
        int finalThirdWins;
    }

    String source = "";
    String home = "";
    String away = "";
    int homeScore;
    int awayScore;
    String date = "";
    String stage = "";
    String competition = "";
    String stadium = "";
    String referee = "";
    String homeManager = "";
    String awayManager = "";
    String homeFormation = "";
    String awayFormation = "";
    String minuteNote = "";
    final List<String> players = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Goal> goals = new ArrayList<>();
    final List<Pass> passes = new ArrayList<>();
    /** heat[team][third][band], counted from every located event in the source file. */
    final int[][][] heat = new int[2][3][6];
    final Counts fra = new Counts();
    final Counts cro = new Counts();
    /** Final-third ball wins (Ball Recovery + Interception, x >= 80), "minute · player". */
    final List<String> fraWins = new ArrayList<>();
    final List<String> croWins = new ArrayList<>();

    boolean loaded() { return !shots.isEmpty() && !home.isEmpty(); }

    Counts counts(String team) { return "CRO".equals(team) ? cro : fra; }

    List<Shot> shotsFor(String team) {
        List<Shot> out = new ArrayList<>();
        for (Shot s : shots) if (team.equals(s.team)) out.add(s);
        return out;
    }

    List<Pass> passesFor(String team, String player) {
        List<Pass> out = new ArrayList<>();
        for (Pass p : passes) {
            if (!team.equals(p.team)) continue;
            if (player != null && !player.equals(p.player)) continue;
            out.add(p);
        }
        return out;
    }

    /** Top passers for one team, "Name (n)" in pass count order — the pass-map filter chips. */
    List<String> topPassers(String team, int limit) {
        List<String> names = new ArrayList<>();
        List<Integer> totals = new ArrayList<>();
        for (Pass p : passes) {
            if (!team.equals(p.team)) continue;
            int i = names.indexOf(p.player);
            if (i < 0) { names.add(p.player); totals.add(1); }
            else totals.set(i, totals.get(i) + 1);
        }
        List<String> out = new ArrayList<>();
        for (int k = 0; k < limit && !names.isEmpty(); k++) {
            int best = 0;
            for (int i = 1; i < names.size(); i++) if (totals.get(i) > totals.get(best)) best = i;
            out.add(names.get(best) + " (" + totals.get(best) + ")");
            names.remove(best);
            totals.remove(best);
        }
        return out;
    }

    /** The decisive moment, the one gold mark on the board: Pogba's 58' goal (broadcast 59'),
     * the goal that put France two ahead again after Croatia had fought back to 2–1. The coach
     * can move the gold to another marker; this is only the default. */
    Shot decisiveDefault() {
        for (Shot s : shots) if (s.goal() && "Paul Pogba".equals(s.player)) return s;
        return shots.isEmpty() ? null : shots.get(0);
    }

    static String shotId(Shot s) {
        return "sample:shot:" + s.minute + ":" + s.player;
    }

    /** Reads the bundled asset; an empty sample when it cannot be read. */
    static StudyMatchSample load(Activity a) {
        // K10: try-with-resources — a read error no longer leaks the asset stream.
        try (InputStream in = a.getAssets().open(ASSET)) {
            byte[] bytes = new byte[in.available()];
            int read = 0;
            while (read < bytes.length) {
                int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
            return parse(new String(bytes, 0, read, "UTF-8"));
        } catch (Exception e) {
            return new StudyMatchSample();
        }
    }

    static StudyMatchSample parse(String raw) {
        StudyMatchSample s = new StudyMatchSample();
        if (raw == null || raw.trim().isEmpty()) return s;
        try {
            JSONObject root = new JSONObject(raw);
            s.source = root.optString("source", "");
            JSONObject match = root.optJSONObject("match");
            if (match != null) {
                s.home = match.optString("home", "");
                s.away = match.optString("away", "");
                s.homeScore = match.optInt("homeScore", 0);
                s.awayScore = match.optInt("awayScore", 0);
                s.date = match.optString("date", "");
                s.stage = match.optString("stage", "");
                s.competition = match.optString("competition", "");
                s.stadium = match.optString("stadium", "");
                s.referee = match.optString("referee", "");
                s.homeManager = match.optString("homeManager", "");
                s.awayManager = match.optString("awayManager", "");
                s.homeFormation = match.optString("homeFormation", "");
                s.awayFormation = match.optString("awayFormation", "");
                s.minuteNote = match.optString("minuteNote", "");
            }
            JSONArray players = root.optJSONArray("players");
            for (int i = 0; players != null && i < players.length(); i++) s.players.add(players.optString(i, ""));
            JSONArray shots = root.optJSONArray("shots");
            for (int i = 0; shots != null && i < shots.length(); i++) {
                JSONObject o = shots.optJSONObject(i);
                if (o == null) continue;
                Shot sh = new Shot();
                sh.minute = o.optInt("m", 0);
                sh.timestamp = o.optString("t", "");
                sh.team = o.optString("team", "");
                sh.player = o.optString("player", "");
                sh.x = o.optDouble("x", 0);
                sh.y = o.optDouble("y", 0);
                sh.endX = o.optDouble("ex", 0);
                sh.endY = o.optDouble("ey", 0);
                sh.xg = o.optDouble("xg", 0);
                sh.outcome = o.optString("outcome", "");
                sh.kind = o.optString("kind", "");
                sh.body = o.optString("body", "");
                s.shots.add(sh);
            }
            JSONArray goals = root.optJSONArray("goals");
            for (int i = 0; goals != null && i < goals.length(); i++) {
                JSONObject o = goals.optJSONObject(i);
                if (o == null) continue;
                Goal g = new Goal();
                g.minute = o.optInt("m", 0);
                g.broadcast = o.optInt("broadcast", 0);
                g.team = o.optString("team", "");
                g.scorer = o.optString("scorer", "");
                g.how = o.optString("how", "");
                g.xg = o.optDouble("xg", 0);
                s.goals.add(g);
            }
            JSONArray passes = root.optJSONArray("passes");
            for (int i = 0; passes != null && i < passes.length(); i++) {
                JSONArray p = passes.optJSONArray(i);
                if (p == null || p.length() < 8) continue;
                Pass pass = new Pass();
                pass.minute = p.optInt(0, 0);
                int pi = p.optInt(1, -1);
                pass.player = pi >= 0 && pi < s.players.size() ? s.players.get(pi) : "";
                pass.team = p.optString(2, "");
                pass.x = p.optDouble(3, 0);
                pass.y = p.optDouble(4, 0);
                pass.endX = p.optDouble(5, 0);
                pass.endY = p.optDouble(6, 0);
                pass.complete = p.optInt(7, 0) == 1;
                s.passes.add(pass);
            }
            JSONObject heat = root.optJSONObject("heat");
            if (heat != null) readHeat(heat.optJSONArray("FRA"), s.heat[0]);
            if (heat != null) readHeat(heat.optJSONArray("CRO"), s.heat[1]);
            JSONObject counts = root.optJSONObject("counts");
            if (counts != null) {
                readCounts(counts.optJSONObject("FRA"), s.fra, s.fraWins);
                readCounts(counts.optJSONObject("CRO"), s.cro, s.croWins);
            }
        } catch (Exception e) {
            return new StudyMatchSample();
        }
        return s;
    }

    private static void readHeat(JSONArray grid, int[][] out) {
        if (grid == null) return;
        for (int third = 0; third < 3 && third < grid.length(); third++) {
            JSONArray row = grid.optJSONArray(third);
            if (row == null) continue;
            for (int band = 0; band < 6 && band < row.length(); band++) out[third][band] = row.optInt(band, 0);
        }
    }

    private static void readCounts(JSONObject o, Counts c, List<String> wins) {
        if (o == null) return;
        c.shots = o.optInt("shots", 0);
        c.xg = o.optDouble("xg", 0);
        c.goalsFromShots = o.optInt("goalsFromShots", 0);
        c.passes = o.optInt("passes", 0);
        c.passesComplete = o.optInt("passesComplete", 0);
        c.duels = o.optInt("duels", 0);
        c.duelsWon = o.optInt("duelsWon", 0);
        JSONObject pr = o.optJSONObject("pressures");
        if (pr != null) {
            c.pressuresTotal = pr.optInt("total", 0);
            c.pressuresAtt = pr.optInt("att", 0);
        }
        JSONArray w = o.optJSONArray("finalThirdWins");
        if (w != null) {
            for (int i = 0; i < w.length(); i++) {
                JSONObject e = w.optJSONObject(i);
                if (e != null) wins.add(e.optInt("m", 0) + " · " + e.optString("player", ""));
            }
            c.finalThirdWins = w.length();
        }
    }
}
