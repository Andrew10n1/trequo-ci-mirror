package com.pitchcraft.coach;

import com.pitchcraft.coach.upgrade.PeriodisationWeekBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Match-week microcycle (state-of-art lane A, 22 Dec 2026): the guided
 * MD-4..MD+1 planner the pro tools (XPS/Sideline class) are built around and
 * Trequo lacked as a wired surface — {@link PeriodisationWeekBuilder} existed
 * as an unwired pure engine, opposition/session/board lived apart, and no
 * planned-vs-actual load or readiness was ever recorded.
 *
 * <p>One week = opponent + one tactical focus (from the opposition scout) +
 * six day entries. Planned load comes from PeriodisationWeekBuilder (ASSUMED
 * heuristic, UNREVIEWED — labelled, never medical/performance advice).
 * Actual load is session-RPE x minutes, entered by the coach. Readiness is
 * three 1..5 self-ratings (sleep, soreness reversed, mood); 0 = not entered.
 * No health details, diagnoses or player names are stored (same rule as
 * {@link PlayerDevelopmentLogic}). Pure logic + JSON; corrupt blob is never
 * overwritten (same rule as {@link OppositionWorkflow}).
 */
final class MatchWeek {
    static final String KEY = "matchweek.v1";
    static final String ARCHIVE_KEY = "matchweek.v1.archive";
    static final int MAX_WEEKS = 26;
    static final int MAX_ARCHIVE = 200;
    static final int MAX_TEXT = 200;
    static final String[] DAY_CODES = {"MD-4", "MD-3", "MD-2", "MD-1", "MD", "MD+1"};

    static final class Day {
        String code = "";
        String focus = "";
        int plannedLoad;
        int minutes;      // actual, 0 = not logged
        int rpe;          // actual 1..10, 0 = not logged
        int sleep;        // 1..5, 0 = not entered
        int soreness;     // 1..5 (5 = fresh), 0 = not entered
        int mood;         // 1..5, 0 = not entered
        boolean done;
        String note = "";

        int actualLoad() { return minutes > 0 && rpe > 0 ? minutes * rpe : 0; }

        /** Mean of entered readiness items, or -1 when none entered. */
        double readiness() {
            int sum = 0, n = 0;
            if (sleep > 0) { sum += sleep; n++; }
            if (soreness > 0) { sum += soreness; n++; }
            if (mood > 0) { sum += mood; n++; }
            return n == 0 ? -1 : (double) sum / n;
        }
    }

    static final class Week {
        String id = "";
        String opponent = "";
        String tacticalFocus = "";
        int previousWeekLoad;
        boolean congested;
        long createdAt;
        String matchDate = ""; // yyyy-MM-dd of MD, "" = not set (F-07)
        final List<Day> days = new ArrayList<>();

        int plannedTotal() { int s = 0; for (Day d : days) s += d.plannedLoad; return s; }
        int actualTotal() { int s = 0; for (Day d : days) s += d.actualLoad(); return s; }
        int loggedDays() { int n = 0; for (Day d : days) if (d.actualLoad() > 0) n++; return n; }

        /** Foster monotony over logged training days (match excluded); 0 when <2 logged. */
        double monotony() {
            List<Double> loads = new ArrayList<>();
            for (Day d : days) if (!"MD".equals(d.code) && d.actualLoad() > 0) loads.add((double) d.actualLoad());
            if (loads.size() < 2) return 0;
            double mean = 0; for (double v : loads) mean += v; mean /= loads.size();
            double var = 0; for (double v : loads) var += (v - mean) * (v - mean); var /= loads.size();
            return var == 0 ? 0 : mean / Math.sqrt(var);
        }

        /** Honest flags, each labelled ASSUMED where it rests on a heuristic. */
        List<String> warnings(boolean german) {
            List<String> out = new ArrayList<>();
            Day md1 = day("MD-1"), md2 = day("MD-2");
            if (md1 != null && md2 != null && md1.actualLoad() > 0 && md2.actualLoad() > 0
                    && md1.actualLoad() > md2.actualLoad()) {
                out.add(german ? "MD-1 Belastung über MD-2: Taper gebrochen (ASSUMED-Regel)."
                        : "MD-1 load above MD-2: taper broken (ASSUMED rule).");
            }
            if (monotony() > 2.0) {
                out.add(german ? "Hohe Monotonie >2,0 (ASSUMED): harte und leichte Tage stärker variieren."
                        : "High monotony >2.0 (ASSUMED): vary hard and easy days more.");
            }
            for (Day d : days) {
                if (d.readiness() >= 0 && d.readiness() < 2.5 && d.actualLoad() > 400) {
                    out.add((german ? d.code + ": niedrige Bereitschaft bei hoher Belastung — "
                            + "Einheit kürzen oder streichen, keine medizinische Aussage."
                            : d.code + ": low readiness with high load — shorten or cut the "
                            + "session; this is not a medical judgement."));
                }
            }
            if (previousWeekLoad > 0 && actualTotal() > previousWeekLoad * 1.10 && loggedDays() >= 4) {
                out.add(german ? "Ist-Belastung >10% über Vorwoche (ASSUMED-Deckel)."
                        : "Actual load >10% above last week (ASSUMED cap).");
            }
            return out;
        }

        /** Guided next step: first unfinished day, else the MD+1 review. Never a dead end. */
        String nextStep(boolean german) {
            for (Day d : days) {
                if (!d.done) {
                    return german ? "Nächster Schritt: " + d.code + " — " + d.focus
                            + ". Danach Minuten, RPE und Bereitschaft eintragen."
                            : "Next step: " + d.code + " — " + d.focus
                            + ". Then log minutes, RPE and readiness.";
                }
            }
            return german ? "Woche abgeschlossen. Nächster Schritt: MD+1-Review — "
                    + "was hat im Spiel funktioniert, was ändert die nächste Woche?"
                    : "Week complete. Next step: MD+1 review — what transferred to the "
                    + "match, and what changes next week?";
        }

        Day day(String code) {
            for (Day d : days) if (code.equals(d.code)) return d;
            return null;
        }
    }

    /** Build a week from the periodisation engine; focus text is the coach's own. */
    static Week build(String opponent, String tacticalFocus, int previousWeekLoad,
                      double risePercent, boolean congested, boolean german) {
        // F-07: unknown previous load = relative shape only. Build the shape
        // from a neutral 1000-unit reference and scale planned loads to
        // percentages of that shape (sum ~100), labelled no-baseline in the
        // UI — never a degenerate ~1 total, never an invented baseline.
        boolean noBaseline = previousWeekLoad <= 0;
        PeriodisationWeekBuilder.WeekPlan plan =
                PeriodisationWeekBuilder.build(noBaseline ? 1000 : previousWeekLoad,
                        risePercent, congested);
        Week w = new Week();
        w.opponent = clean(opponent);
        w.tacticalFocus = clean(tacticalFocus);
        w.previousWeekLoad = Math.max(0, previousWeekLoad); // 0 = unknown, never invented (F-07)
        w.congested = congested;
        w.createdAt = System.currentTimeMillis();
        String[] focusDe = {"Zweikampf & Kraft, kleine Räume", "Größte Spiellast — Teamidee",
                "Schnell & scharf, Spielbild klar", "Nur Aktivierung — hungrig lassen",
                "Spiel: der echte Test der Woche", "Regenerieren, ein Clip, nächste Woche planen"};
        for (int i = 0; i < plan.days().size() && i < DAY_CODES.length; i++) {
            Day d = new Day();
            d.code = DAY_CODES[i];
            d.focus = german ? focusDe[i] : plan.days().get(i).cue();
            d.plannedLoad = noBaseline
                    ? Math.round(plan.days().get(i).loadUnits() / 10f)
                    : plan.days().get(i).loadUnits();
            w.days.add(d);
        }
        return w;
    }

    private final KeyValueStore store;
    MatchWeek(KeyValueStore store) { this.store = store; }

    List<Week> all() {
        List<Week> w = parseStrict(store.get(KEY, ""));
        return w == null ? new ArrayList<Week>() : w;
    }

    /** Save new/updated week; null when empty or stored blob unreadable (left untouched). */
    Week save(Week week) {
        if (week == null || week.opponent == null || week.opponent.trim().isEmpty()) return null;
        List<Week> list = parseStrict(store.get(KEY, ""));
        if (list == null) return null;
        week.opponent = clean(week.opponent);
        week.tacticalFocus = clean(week.tacticalFocus);
        for (Day d : week.days) {
            d.minutes = clamp(d.minutes, 0, 300);
            d.rpe = clamp(d.rpe, 0, 10);
            d.sleep = clamp(d.sleep, 0, 5);
            d.soreness = clamp(d.soreness, 0, 5);
            d.mood = clamp(d.mood, 0, 5);
            d.note = clean(d.note);
        }
        if (week.id == null || week.id.isEmpty()) {
            if (week.createdAt == 0) week.createdAt = System.currentTimeMillis();
            week.id = week.createdAt + "-" + Math.abs(week.opponent.toLowerCase(Locale.ROOT).hashCode());
        }
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (week.id.equals(list.get(i).id)) { list.set(i, week); replaced = true; }
        }
        if (!replaced) {
            list.add(week);
            if (list.size() > MAX_WEEKS) {
                List<Week> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
                if (archived == null || !CoachingHandoffs.archiveCanHold(
                        archived.size(),
                        CoachingHandoffs.overflowOf(list.size(), MAX_WEEKS),
                        MAX_ARCHIVE)) return null;
                CoachingHandoffs.archiveOverflow(list, MAX_WEEKS, archived);
                if (!writeTo(ARCHIVE_KEY, archived)) return null;
            }
        }
        return write(list) ? week : null;
    }

    /**
     * Reopen a history week as current (F-07): one write that moves it to
     * the end, keeping id and createdAt. No delete-then-save window in
     * which a failed save loses the week.
     */
    boolean reopen(String id) {
        if (id == null) return false;
        List<Week> list = parseStrict(store.get(KEY, ""));
        if (list == null) return false;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id)) {
                Week w = list.remove(i);
                list.add(w);
                return write(list);
            }
        }
        return false;
    }

    /** Full archived-week export: every day, not a 3-line summary (F-04). */
    static String exportText(Week w, boolean german) {
        if (w == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Matchwoche vs " : "Match week vs ").append(w.opponent);
        if (!w.matchDate.isEmpty()) sb.append(" \u00b7 ").append(w.matchDate);
        sb.append("\n").append(german ? "Fokus: " : "Focus: ").append(w.tacticalFocus);
        sb.append("\n").append(german ? "Vorwoche: " : "Previous week load: ")
                .append(w.previousWeekLoad <= 0
                        ? (german ? "unbekannt (relative Form, ASSUMED)"
                                  : "unknown (relative shape, ASSUMED)")
                        : String.valueOf(w.previousWeekLoad));
        for (Day d : w.days) {
            sb.append("\n").append(d.code).append(" \u00b7 ").append(d.focus)
                    .append(" \u00b7 ").append(german ? "geplant " : "planned ")
                    .append(d.plannedLoad)
                    .append(" \u00b7 ").append(d.minutes).append(" min")
                    .append(" \u00b7 RPE ").append(d.rpe)
                    .append(" \u00b7 ").append(german ? "tats\u00e4chlich " : "actual ")
                    .append(d.actualLoad());
            if (!d.note.isEmpty()) sb.append(" \u00b7 ").append(d.note);
        }
        sb.append("\n").append(german
                ? "ASSUMED-Belastungsheuristik, keine medizinische Aussage."
                : "ASSUMED load heuristic, not a medical judgement.");
        return sb.toString();
    }

    void delete(String id) {
        if (id == null) return;
        List<Week> list = parseStrict(store.get(KEY, ""));
        if (list == null) return;
        for (int i = list.size() - 1; i >= 0; i--) if (id.equals(list.get(i).id)) list.remove(i);
        write(list);
    }

    int archivedCount() {
        List<Week> a = parseStrict(store.get(ARCHIVE_KEY, ""));
        return a == null ? 0 : a.size();
    }

    List<Week> archivedWeeks() {
        List<Week> a = parseStrict(store.get(ARCHIVE_KEY, ""));
        return a == null ? new ArrayList<Week>() : a;
    }

    /** Restore an archived week (F-04); refuses when the active list is full. */
    boolean restoreArchived(String id) {
        if (id == null) return false;
        List<Week> list = parseStrict(store.get(KEY, ""));
        List<Week> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
        if (list == null || archived == null || list.size() >= MAX_WEEKS) return false;
        for (int i = 0; i < archived.size(); i++) {
            if (id.equals(archived.get(i).id)) {
                list.add(archived.remove(i));
                return write(list) && writeTo(ARCHIVE_KEY, archived);
            }
        }
        return false;
    }

    boolean deleteArchived(String id) {
        if (id == null) return false;
        List<Week> archived = parseStrict(store.get(ARCHIVE_KEY, ""));
        if (archived == null) return false;
        boolean removed = false;
        for (int i = archived.size() - 1; i >= 0; i--) {
            if (id.equals(archived.get(i).id)) { archived.remove(i); removed = true; }
        }
        return removed && writeTo(ARCHIVE_KEY, archived);
    }

    /** Delete also covers the archive, so a deleted week cannot resurface. */
    void deleteEverywhere(String id) {
        delete(id);
        deleteArchived(id);
    }

    boolean corrupt() { return parseStrict(store.get(KEY, "")) == null; }

    private boolean write(List<Week> list) { return writeTo(KEY, list); }

    private boolean writeTo(String key, List<Week> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Week w : list) {
                JSONObject o = new JSONObject()
                        .put("id", w.id).put("opponent", w.opponent)
                        .put("focus", w.tacticalFocus).put("prev", w.previousWeekLoad)
                        .put("congested", w.congested).put("createdAt", w.createdAt).put("matchDate", w.matchDate);
                JSONArray days = new JSONArray();
                for (Day d : w.days) {
                    days.put(new JSONObject().put("code", d.code).put("focus", d.focus)
                            .put("planned", d.plannedLoad).put("minutes", d.minutes)
                            .put("rpe", d.rpe).put("sleep", d.sleep).put("soreness", d.soreness)
                            .put("mood", d.mood).put("done", d.done).put("note", d.note));
                }
                arr.put(o.put("days", days));
            }
            store.put(key, arr.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Null on corrupt blob (caller must not overwrite); empty list when nothing stored. */
    static List<Week> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            List<Week> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Week w = new Week();
                w.id = o.optString("id", "");
                w.opponent = o.optString("opponent", "");
                w.tacticalFocus = o.optString("focus", "");
                w.previousWeekLoad = o.optInt("prev", 0);
                w.congested = o.optBoolean("congested", false);
                w.createdAt = o.optLong("createdAt", 0);
                w.matchDate = o.optString("matchDate", "");
                JSONArray days = o.optJSONArray("days");
                if (days == null) return null;
                for (int j = 0; j < days.length(); j++) {
                    JSONObject d = days.getJSONObject(j);
                    Day day = new Day();
                    day.code = d.optString("code", "");
                    day.focus = d.optString("focus", "");
                    day.plannedLoad = d.optInt("planned", 0);
                    day.minutes = d.optInt("minutes", 0);
                    day.rpe = d.optInt("rpe", 0);
                    day.sleep = d.optInt("sleep", 0);
                    day.soreness = d.optInt("soreness", 0);
                    day.mood = d.optInt("mood", 0);
                    day.done = d.optBoolean("done", false);
                    day.note = d.optString("note", "");
                    w.days.add(day);
                }
                out.add(w);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static String clean(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t;
    }
}
