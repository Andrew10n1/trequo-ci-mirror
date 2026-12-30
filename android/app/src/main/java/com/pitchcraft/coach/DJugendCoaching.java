package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * The D-Jugend team's coaching engine: individual feedback per player, team indicators and the
 * next actions, all read from the player files the coach already keeps (check-ins and goals).
 * Pure logic, no Android imports.
 *
 * <p>Honest limits: every number here is a count or a plain average of logged check-ins. It is not
 * a rating of the coach or a player, and it is only as complete as the logs. A player with no
 * check-ins is reported as having none, never as weak.
 */
final class DJugendCoaching {
    /**
     * Stored age bands the tab covers (same as DJugendScreen.PLAYER_BANDS). Content is
     * U12/U13, but the stored player vocabulary (PlayerDevelopmentLogic.AGE_IDS and
     * js/player-development-data.js PD_AGE_BANDS: u8/u10/u12/u14/u16/u18) has no "u13",
     * so U13 children are stored as "u14". "u13" is accepted for when that vocabulary
     * gains it, and "u14" stays as legacy compatibility: removing it would drop every
     * stored U13 player from the tab. A stored "u14" cannot yet be told apart from a
     * real U14 (C-Jugend) child; that needs a stored team age / an AGE_IDS change.
     */
    static final List<String> BANDS = Arrays.asList("u12", "u13", "u14");
    /** A check-in older than this many days counts as overdue. */
    static final int CHECKIN_DUE_DAYS = 14;
    /** Enjoyment change (1–5 scale) that counts as a trend. */
    static final double TREND_STEP = 0.5;
    /** Controls for today's actions are kept under this key, cleared on a new day. */
    static final String CONTROLS_KEY = "djugend.controls.v1";
    static final String PIN = "pin";
    static final String SKIP = "skip";

    private static final String DATE_FORMAT = "yyyy-MM-dd";

    private DJugendCoaching() {
    }

    /** The youth players among the stored player files, in file order. */
    static List<JSONObject> youthPlayers(JSONObject data) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray arr = data == null ? null : data.optJSONArray("players");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject p = arr.optJSONObject(i);
            if (p != null && BANDS.contains(p.optString("ageBand"))) out.add(p);
        }
        return out;
    }

    /** Whole days from {@code from} to {@code to} (both yyyy-MM-dd); -1 when either is unreadable. */
    static int daysBetween(String from, String to) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat(DATE_FORMAT, Locale.ROOT);
            fmt.setLenient(false);
            long a = fmt.parse(from).getTime();
            long b = fmt.parse(to).getTime();
            return (int) Math.round((b - a) / (24.0 * 60 * 60 * 1000));
        } catch (ParseException | NullPointerException e) {
            return -1;
        }
    }

    /** Check-ins sorted oldest to newest by their date string. Unreadable entries are dropped. */
    static List<JSONObject> checkins(JSONObject player) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray arr = player == null ? null : player.optJSONArray("checkins");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject c = arr.optJSONObject(i);
            if (c != null && daysBetween(c.optString("at"), c.optString("at")) == 0) out.add(c);
        }
        Collections.sort(out, (x, y) -> x.optString("at").compareTo(y.optString("at")));
        return out;
    }

    /** One player's feedback: facts from the check-ins and goals, one line each. */
    static final class PlayerFeedback {
        final String alias;
        /** Days since the newest check-in, or -1 when there is none. */
        final int daysSince;
        final int checkinCount;
        final int openGoals;
        final int doneGoals;
        final String trend;
        final String nextStep;
        final List<String> lines = new ArrayList<>();

        PlayerFeedback(String alias, int daysSince, int checkinCount, int openGoals, int doneGoals,
                       String trend, String nextStep) {
            this.alias = alias;
            this.daysSince = daysSince;
            this.checkinCount = checkinCount;
            this.openGoals = openGoals;
            this.doneGoals = doneGoals;
            this.trend = trend;
            this.nextStep = nextStep;
        }

        boolean overdue() {
            return daysSince < 0 || daysSince > CHECKIN_DUE_DAYS;
        }
    }

    /** Feedback for one player as of {@code today} (yyyy-MM-dd). */
    static PlayerFeedback forPlayer(JSONObject p, String today) {
        List<JSONObject> cs = checkins(p);
        int days = -1;
        String next = "";
        if (!cs.isEmpty()) {
            JSONObject last = cs.get(cs.size() - 1);
            days = daysBetween(last.optString("at"), today);
            next = last.optString("nextStep", "").trim();
        }
        int open = 0, done = 0;
        JSONArray goals = p == null ? null : p.optJSONArray("goals");
        if (goals != null) {
            for (int i = 0; i < goals.length(); i++) {
                JSONObject g = goals.optJSONObject(i);
                if (g == null) continue;
                if ("done".equals(g.optString("status"))) done++;
                else open++;
            }
        }
        String trend = trend(cs);
        PlayerFeedback f = new PlayerFeedback(p == null ? "" : p.optString("alias"),
                days, cs.size(), open, done, trend, next);
        if (cs.isEmpty()) {
            f.lines.add("Noch keine Check-ins.");
        } else {
            f.lines.add(days == 0 ? "Letzter Check-in heute." : "Letzter Check-in vor " + days + " Tagen.");
            f.lines.add("Spaß, letzte drei Check-ins: " + trend);
        }
        f.lines.add("Ziele: " + open + " offen, " + done + " erledigt.");
        if (!next.isEmpty()) f.lines.add("Nächster Schritt aus dem letzten Check-in: " + next);
        return f;
    }

    /** Trend of enjoyment: average of the last three against the three before, when both exist. */
    static String trend(List<JSONObject> cs) {
        if (cs.size() < 2) return "noch nicht genug Check-ins";
        int n = Math.min(3, cs.size());
        double recent = average(cs.subList(cs.size() - n, cs.size()));
        if (cs.size() < 4) return String.format(Locale.ROOT, "%.1f von 5 (keine früheren Check-ins zum Vergleich)", recent);
        int priorEnd = cs.size() - n;
        int priorStart = Math.max(0, priorEnd - 3);
        double prior = average(cs.subList(priorStart, priorEnd));
        String word = recent - prior >= TREND_STEP ? "steigend"
                : prior - recent >= TREND_STEP ? "fallend" : "gleichbleibend";
        return String.format(Locale.ROOT, "%.1f von 5, %s", recent, word);
    }

    private static double average(List<JSONObject> cs) {
        double sum = 0;
        for (JSONObject c : cs) sum += c.optInt("enjoyment", 0);
        return cs.isEmpty() ? 0 : sum / cs.size();
    }

    /** Team indicators: each one a count with its denominator. */
    static List<String> teamIndicators(List<JSONObject> players, String today) {
        List<String> out = new ArrayList<>();
        int total = players.size();
        if (total == 0) return out;
        int checkedIn = 0, overdue = 0, goalsDone = 0, openWithoutCheckin = 0;
        for (JSONObject p : players) {
            PlayerFeedback f = forPlayer(p, today);
            if (!f.overdue()) checkedIn++;
            else overdue++;
            goalsDone += f.doneGoals;
            if (f.overdue() && f.openGoals > 0) openWithoutCheckin++;
        }
        out.add(checkedIn + " von " + total + " Kindern haben innerhalb von " + CHECKIN_DUE_DAYS + " Tagen eingecheckt.");
        out.add(goalsDone + " Ziele im Team erledigt.");
        if (overdue > 0) out.add(overdue + " Kinder sind für einen Check-in fällig.");
        if (openWithoutCheckin > 0) out.add(openWithoutCheckin + " Kinder haben offene Ziele, aber keinen aktuellen Check-in.");
        return out;
    }

    /** The next actions for the team, most urgent first: never checked in, then overdue, then the rest. */
    static List<String> nextActions(List<JSONObject> players, String today) {
        List<String> never = new ArrayList<>();
        List<String> overdue = new ArrayList<>();
        for (JSONObject p : players) {
            PlayerFeedback f = forPlayer(p, today);
            if (f.checkinCount == 0) never.add("Erster Check-in mit " + f.alias + ".");
            else if (f.overdue()) overdue.add("Check-in mit " + f.alias + " (letzter vor " + f.daysSince + " Tagen).");
        }
        List<String> out = new ArrayList<>(never);
        out.addAll(overdue);
        return out;
    }

    /** Stored pin/skip controls for the given date, or empty when the stored date differs. */
    static Map<String, String> controls(KeyValueStore kv, String today) {
        Map<String, String> out = new LinkedHashMap<>();
        if (kv == null) return out;
        try {
            JSONObject o = new JSONObject(kv.get(CONTROLS_KEY, "{}"));
            if (!today.equals(o.optString("date"))) return out;
            JSONObject c = o.optJSONObject("controls");
            if (c == null) return out;
            java.util.Iterator<String> keys = c.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String v = c.optString(k, "");
                if (PIN.equals(v) || SKIP.equals(v)) out.put(k, v);
            }
        } catch (JSONException ignored) {
            // corrupt controls: treat as none
        }
        return out;
    }

    /** Sets or clears (empty value) one action's control for today. */
    static void setControl(KeyValueStore kv, String today, String actionId, String control) {
        if (kv == null || actionId == null || actionId.isEmpty()) return;
        if (!control.isEmpty() && !PIN.equals(control) && !SKIP.equals(control)) return;
        Map<String, String> current = controls(kv, today);
        if (control.isEmpty()) current.remove(actionId);
        else current.put(actionId, control);
        try {
            JSONObject c = new JSONObject();
            for (Map.Entry<String, String> e : current.entrySet()) c.put(e.getKey(), e.getValue());
            JSONObject o = new JSONObject();
            o.put("date", today);
            o.put("controls", c);
            kv.put(CONTROLS_KEY, o.toString());
        } catch (JSONException ignored) {
            // nothing stored; the action list stays as the engine built it
        }
    }

    /** Applies today's controls to the actions: skipped are removed, pinned go first, the rest keep order. */
    static List<String> applyControls(List<String> actions, Map<String, String> controls) {
        List<String> pinned = new ArrayList<>();
        List<String> rest = new ArrayList<>();
        for (String a : actions) {
            String c = controls.getOrDefault(a, "");
            if (SKIP.equals(c)) continue;
            if (PIN.equals(c)) pinned.add(a);
            else rest.add(a);
        }
        pinned.addAll(rest);
        return pinned;
    }
}
