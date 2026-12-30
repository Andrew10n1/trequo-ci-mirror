package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Pure logic for the planner tab: the running session, the week strip and the drill diagram frame. */
final class DJugendRun {
    static final String KEY_RUN = "djugend.run.v1";
    static final String KEY_LAST_EVAL = "djugend.lastEval.v1";
    static final String KEY_DAYS = "djugend.trainingdays.v1";
    static final String KEY_MINUTES = "djugend.plan.minutes.v1";
    static final String KEY_FOCUS = "djugend.plan.focus.v1";
    static final String KEY_PLAYERS_TONIGHT = "djugend.plan.playersTonight.v1";
    static final String KEY_REFLECTION = "djugend.reflection.v1";
    static final String KEY_GK = "djugend.plan.gk.v1";
    static final String KEY_RECENT = "djugend.recentDrills.v1";
    static final String[] DAY_LABELS = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    private DJugendRun() {
    }

    /** A session that has been started: the plan, when it started and which drills are done. */
    static final class Active {
        final DJugendSessionEngine.Session session;
        final long startedMs;
        final Set<String> done;
        // Per-drill timer (co-trainer): which drill, when its clock
        // started, accumulated pause, pause start (0 = running), bonus.
        final int currentIndex;
        final long drillStartedMs;
        final long pausedSec;
        final long pauseStartedMs;
        final long bonusSec;

        Active(DJugendSessionEngine.Session session, long startedMs, Set<String> done) {
            this(session, startedMs, done, -1, startedMs, 0, 0, 0);
        }

        Active(DJugendSessionEngine.Session session, long startedMs, Set<String> done,
                int currentIndex, long drillStartedMs, long pausedSec,
                long pauseStartedMs, long bonusSec) {
            this.session = session;
            this.startedMs = startedMs;
            this.done = done;
            this.currentIndex = currentIndex;
            this.drillStartedMs = drillStartedMs;
            this.pausedSec = pausedSec;
            this.pauseStartedMs = pauseStartedMs;
            this.bonusSec = bonusSec;
        }

        Active withTimer(int idx, long drillStart, long paused, long pauseStart, long bonus) {
            return new Active(session, startedMs, done, idx, drillStart, paused, pauseStart, bonus);
        }
    }

    static String encode(Active run) {
        try {
            DJugendSessionEngine.Session s = run.session;
            JSONObject o = new JSONObject();
            o.put("date", s.date).put("total", s.totalMinutes).put("drillMin", s.drillMinutes)
                    .put("focus", s.focusArea).put("playersTonight", s.playersTonight).put("startedMs", run.startedMs)
                    .put("currentIndex", run.currentIndex).put("drillStartedMs", run.drillStartedMs)
                    .put("pausedSec", run.pausedSec).put("pauseStartedMs", run.pauseStartedMs)
                    .put("bonusSec", run.bonusSec);
            JSONArray items = new JSONArray();
            for (DailySession.Item it : s.planItems) {
                items.put(new JSONObject().put("kind", it.kind).put("lessonId", it.lessonId)
                        .put("scenarioId", it.scenarioId).put("title", it.title).put("min", it.estMinutes));
            }
            o.put("items", items);
            JSONArray drills = new JSONArray();
            for (DJugendDrillLibrary.Drill d : s.drills) drills.put(d.id);
            o.put("drills", drills);
            JSONArray why = new JSONArray();
            for (String w : s.whyLines) why.put(w);
            o.put("why", why);
            JSONArray done = new JSONArray();
            for (String d : run.done) done.put(d);
            o.put("done", done);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Null when the text is empty or unreadable. Drills no longer in the library are dropped. */
    static Active decode(String text, List<DJugendDrillLibrary.Drill> library) {
        if (text == null || text.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(text);
            List<DailySession.Item> items = new ArrayList<>();
            JSONArray ia = o.optJSONArray("items");
            for (int i = 0; ia != null && i < ia.length(); i++) {
                JSONObject j = ia.optJSONObject(i);
                if (j == null) continue; // one damaged item must not lose the run
                DailySession.Item it = new DailySession.Item();
                it.kind = j.optString("kind");
                it.lessonId = j.optString("lessonId");
                it.scenarioId = j.optString("scenarioId");
                it.title = j.optString("title");
                it.estMinutes = j.optDouble("min", 0);
                items.add(it);
            }
            List<DJugendDrillLibrary.Drill> drills = new ArrayList<>();
            JSONArray da = o.optJSONArray("drills");
            for (int i = 0; da != null && library != null && i < da.length(); i++) {
                for (DJugendDrillLibrary.Drill d : library) {
                    if (d.id.equals(da.optString(i))) drills.add(d);
                }
            }
            List<String> why = new ArrayList<>();
            JSONArray wa = o.optJSONArray("why");
            for (int i = 0; wa != null && i < wa.length(); i++) why.add(wa.optString(i));
            Set<String> done = new HashSet<>();
            JSONArray dn = o.optJSONArray("done");
            for (int i = 0; dn != null && i < dn.length(); i++) done.add(dn.optString(i));
            DJugendSessionEngine.Session s = new DJugendSessionEngine.Session(o.optString("date"),
                    o.optInt("total", 60), o.optInt("drillMin", 0), o.optString("focus"), items, drills, why, o.optInt("playersTonight", 0));
            // Clamp the timer index to the drills that survived decoding
            // (dropped drills shift indices; a stale index pointed past the end).
            int current = o.optInt("currentIndex", -1);
            if (current >= drills.size()) current = drills.isEmpty() ? -1 : drills.size() - 1;
            return new Active(s, o.optLong("startedMs"), done, current,
                    o.optLong("drillStartedMs", o.optLong("startedMs")),
                    Math.max(0, o.optLong("pausedSec")), o.optLong("pauseStartedMs"),
                    Math.max(0, o.optLong("bonusSec")));
        } catch (JSONException e) {
            return null;
        }
    }

    /** The seven dates (yyyy-MM-dd) of the week containing {@code nowMs}, Monday first. */
    static List<String> weekDates(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        int back = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Monday = 0
        c.add(Calendar.DAY_OF_MONTH, -back);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            out.add(DailySessionStore.dateString(c.getTimeInMillis()));
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        return out;
    }

    /** Index 0..6 (Monday first) of the day containing {@code nowMs}. */
    static int dayIndex(long nowMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMs);
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    static Set<Integer> parseDays(String csv) {
        Set<Integer> out = new HashSet<>();
        if (csv == null) return out;
        for (String s : csv.split(",")) {
            try {
                int d = Integer.parseInt(s.trim());
                if (d >= 0 && d < 7) out.add(d);
            } catch (NumberFormatException ignored) {
                // skip a damaged entry
            }
        }
        return out;
    }

    static String formatDays(Set<Integer> days) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if (!days.contains(i)) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(i);
        }
        return sb.toString();
    }

    /** Field size from a setup text such as "Feld etwa 15 × 15 m"; null when none is stated. */
    static float[] fieldSize(String setup) {
        if (setup == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d{1,3})\\s*(?:[×xX]|mal)\\s*(\\d{1,3})\\s*m").matcher(setup);
        if (!m.find()) return null;
        float w = Float.parseFloat(m.group(1)), h = Float.parseFloat(m.group(2));
        return w > 0 && h > 0 ? new float[]{w, h} : null;
    }

    static int minutesSince(long startedMs, long nowMs) {
        return (int) Math.max(1, Math.round((nowMs - startedMs) / 60000.0));
    }
}
