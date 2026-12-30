package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Game Model moments from the coach's own tagged clip: the events logged in the match log with a
 * video time (and, optionally, a tapped pitch spot). Pure Java apart from org.json.
 *
 * <p>An event without a video time cannot be placed against another event to the second, so it is
 * never used to read what happened next; a logged match with no video times gives no moments.
 * Rules, all on the logged video time:
 * <ul>
 * <li>ballLoss: our "Turnover". Counter-press when we log a "Press won", "Recovery" or "Tackle"
 *     within {@link #WINDOW_S} s, otherwise rest defence. A loss is only read when the log has at least one
 *     later event of ours or theirs with a video time, so a clip cut off at the loss stays unread.</li>
 * <li>ballWon: our "Recovery", "Press won" or "Tackle", or their "Turnover". Direct counter when we log a
 *     "Shot", "Goal", "Chance", "Key pass", "Line break" or "Cross" within {@link #ATTACK_WINDOW_S} s;
 *     otherwise unread, because a quiet log is not evidence that we kept the ball.</li>
 * </ul>
 */
final class ModelMomentLog {
    private ModelMomentLog() {
    }

    static final double WINDOW_S = 6.0;
    static final double ATTACK_WINDOW_S = 10.0;
    static final String SOURCE = "Your tagged clip";

    static final class LogEvent {
        final String type;
        final boolean ours;
        final int minute;
        final long videoMs;
        /** Pitch spot 0..100 along the length, or NaN when not tapped. */
        final double x;

        LogEvent(String type, boolean ours, int minute, long videoMs, double x) {
            this.type = type == null ? "" : type;
            this.ours = ours;
            this.minute = minute;
            this.videoMs = videoMs;
            this.x = x;
        }
    }

    static List<LogEvent> parse(JSONArray events) {
        List<LogEvent> out = new ArrayList<>();
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            out.add(new LogEvent(o.optString("type"), !"them".equals(o.optString("team")),
                    o.optInt("minute", 0), o.has("videoMs") ? o.optLong("videoMs", -1) : -1,
                    o.has("x") ? o.optDouble("x", Double.NaN) : Double.NaN));
        }
        return out;
    }

    private static boolean isWin(LogEvent e) {
        return e.ours && ("Recovery".equals(e.type) || "Press won".equals(e.type) || "Tackle".equals(e.type));
    }

    private static boolean isAttack(LogEvent e) {
        if (!e.ours) return false;
        switch (e.type) {
            case "Shot": case "Goal": case "Chance": case "Key pass": case "Line break": case "Cross": return true;
            default: return false;
        }
    }

    static List<ModelMomentCheck.Moment> moments(List<LogEvent> events) {
        return momentsFor(events, AnalysisConfidence.german());
    }

    static List<ModelMomentCheck.Moment> momentsFor(List<LogEvent> events, boolean german) {
        List<ModelMomentCheck.Moment> out = new ArrayList<>();
        List<LogEvent> timed = new ArrayList<>();
        if (events != null) for (LogEvent e : events) if (e.videoMs >= 0) timed.add(e);
        Collections.sort(timed, new Comparator<LogEvent>() {
            @Override public int compare(LogEvent a, LogEvent b) { return Long.compare(a.videoMs, b.videoMs); }
        });
        for (int i = 0; i < timed.size(); i++) {
            LogEvent e = timed.get(i);
            double t = e.videoMs / 1000.0;
            if (e.ours && "Turnover".equals(e.type)) {
                out.add(ballLoss(timed, i, t, german));
            } else if (isWin(e) || (!e.ours && "Turnover".equals(e.type))) {
                out.add(ballWon(timed, i, t, german));
            }
        }
        return out;
    }

    private static ModelMomentCheck.Moment ballLoss(List<LogEvent> timed, int i, double t,
                                                    boolean german) {
        List<String[]> facts = new ArrayList<>();
        LogEvent loss = timed.get(i);
        if (!Double.isNaN(loss.x)) facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LOG_LOST_AT),
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_ALONG_PITCH, loss.x)});
        boolean later = i + 1 < timed.size();
        for (int j = i + 1; j < timed.size(); j++) {
            LogEvent n = timed.get(j);
            double dt = n.videoMs / 1000.0 - t;
            if (dt > WINDOW_S) break;
            if (isWin(n)) {
                facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LOG_WON_BACK),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_SEC_LATER_TYPE, dt,
                                ModelMomentCopy.momentTypeText(n.type, german))});
                return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TAGGED), "ballLoss",
                        clock(loss, german), t, "counterPress",
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_LOGGED_AFTER_LOSS,
                                german ? ModelMomentCopy.momentTypeText(n.type, true)
                                        : n.type.toLowerCase(Locale.ROOT), dt), facts);
            }
        }
        if (!later) {
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TAGGED), "ballLoss",
                    clock(loss, german), t, null, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LOG_NOTHING_AFTER_LOSS), facts);
        }
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_WON_BACK_IN, (int) WINDOW_S),
                ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_NO)});
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TAGGED), "ballLoss",
                clock(loss, german), t, "restDefence",
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_NO_WIN, (int) WINDOW_S), facts);
    }

    private static ModelMomentCheck.Moment ballWon(List<LogEvent> timed, int i, double t,
                                                   boolean german) {
        List<String[]> facts = new ArrayList<>();
        LogEvent win = timed.get(i);
        if (!Double.isNaN(win.x)) facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LOG_WON_AT),
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_ALONG_PITCH, win.x)});
        for (int j = i + 1; j < timed.size(); j++) {
            LogEvent n = timed.get(j);
            double dt = n.videoMs / 1000.0 - t;
            if (dt > ATTACK_WINDOW_S) break;
            if (isAttack(n)) {
                facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_LOG_NEXT_ATTACKING),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_SEC_LATER,
                                ModelMomentCopy.momentTypeText(n.type, german), dt)});
                return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TAGGED), "ballWon",
                        clock(win, german), t, "directCounter",
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_LOGGED_AFTER_WIN,
                                german ? ModelMomentCopy.momentTypeText(n.type, true)
                                        : n.type.toLowerCase(Locale.ROOT), dt), facts);
            }
        }
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TAGGED), "ballWon",
                clock(win, german), t, null,
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_NO_ATTACKING, (int) ATTACK_WINDOW_S), facts);
    }

    private static String clock(LogEvent e, boolean german) {
        long s = e.videoMs / 1000;
        return ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_LOG_CLIP_CLOCK, s / 60, s % 60);
    }

    /** Video time text "m:ss" or "ss" to milliseconds; -1 when empty or not a time. */
    static long parseVideoTime(String text) {
        if (text == null) return -1;
        String t = text.trim();
        if (t.isEmpty()) return -1;
        try {
            String[] p = t.split(":");
            if (p.length == 1) return Integer.parseInt(p[0].trim()) * 1000L;
            if (p.length == 2) {
                int m = Integer.parseInt(p[0].trim()), s = Integer.parseInt(p[1].trim());
                if (m < 0 || s < 0 || s > 59) return -1;
                return (m * 60L + s) * 1000L;
            }
        } catch (NumberFormatException ignored) {
            return -1;
        }
        return -1;
    }
}
