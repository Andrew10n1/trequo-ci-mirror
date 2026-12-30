package com.pitchcraft.coach;

/* Daily session persistence (audit P0 #2, 4 Dec 2026; lane F "Daily session" 6/15).
   Owns the SharedPreferences key "trequo.daily.v1": one JSON object with one
   entry per date. A date entry records the planned session, the minutes of
   planned work actually completed, the streak, and the debrief focus that
   feeds tomorrow's planner — the memory the audit found missing (HomeHub:
   "No streak is shown because none is stored").
   RE-SCOPE 4 Dec 2026 ~20:29 CET: the planner, the budgets and the Heute
   routing belong to PR #14 (engine-optimization, DailySession.java) and are
   NOT rebuilt here. This store lands ON TOP of PR #14: recordPlan takes
   DailySessionPlanner plan (List<DailySession.Item>), the budget stays
   PR #14's key (DailySession.KEY_BUDGET), and prioritizeFocus() is the
   hook that moves yesterday's debrief focus to the front of tomorrow's
   plan. MERGE ORDER: this branch merges AFTER PR #14 — it does not compile
   on main alone, because DailySession only exists once #14 lands. If #14
   is reworked or dropped, recordPlan must be re-typed to neutral params
   (plannedMinutes, focusLessonId, reviewIds, decisionIds); the extraction
   below is the adapter.
   Honest-storage rules, matching the rest of the codebase: a streak is only
   ever counted from stored entries, a zero streak is never shown (the caller
   hides it), and minutes count planned work for phases the learner actually
   completed — never a stopwatch the app does not run.
   The store takes a KeyValueStore (like DecisionEngine) so it runs on the
   plain JVM; JSON handling lives here only. Writes return false instead of
   throwing when the payload cannot be persisted, so a lost debrief never
   looks saved. */
import org.json.JSONArray;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class DailySessionStore {

    static final String STORE_KEY = "trequo.daily.v1";
    static final int MAX_ENTRIES = 90;
    /** A debrief focus older than this stops steering the day. */
    static final int FOCUS_LOOKBACK_DAYS = 7;
    /** The debrief phase itself: two minutes, credited when the debrief is stored. */
    static final int DEBRIEF_MINUTES = 2;

    private final KeyValueStore store;

    DailySessionStore(KeyValueStore store) {
        this.store = store;
    }

    /** Yesterday's debrief focus, in words and (when it names one) as a lesson id. */
    static final class Focus {
        final String text;
        final String lessonId;

        Focus(String text, String lessonId) {
            this.text = text == null ? "" : text;
            this.lessonId = lessonId == null ? "" : lessonId;
        }

        boolean present() {
            return !text.isEmpty();
        }
    }

    /** yyyy-MM-dd for an epoch instant, in the device's local day. */
    static String dateString(long now) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(now));
    }

    /** The calendar day before the given yyyy-MM-dd, or "" when it cannot be parsed. */
    static String prevDate(String date) {
        Date parsed = parse(date);
        if (parsed == null) return "";
        Calendar cal = Calendar.getInstance();
        cal.setTime(parsed);
        cal.add(Calendar.DATE, -1);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(cal.getTime());
    }

    static boolean isValidDate(String date) {
        return parse(date) != null;
    }

    private static Date parse(String date) {
        if (date == null) return null;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            fmt.setLenient(false);
            return fmt.parse(date.trim());
        } catch (ParseException e) {
            return null;
        }
    }

    /** The stored entry for a date, or null when the day has no entry yet. */
    JSONObject entryFor(String date) {
        if (!isValidDate(date)) return null;
        JSONArray entries = loadRoot().optJSONArray("entries");
        if (entries == null) return null;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e != null && date.equals(e.optString("date"))) return e;
        }
        return null;
    }

    /** Consecutive days with a stored entry, ending on the given date (0 when today has none). */
    int streak(String date) {
        if (!isValidDate(date)) return 0;
        return streakInRoot(loadRoot(), date);
    }

    /** Same count, but against an in-memory root that is not persisted yet — so a
        fresh entry counts itself on the day it is written. */
    private int streakInRoot(JSONObject root, String date) {
        if (!isValidDate(date)) return 0;
        JSONArray entries = root.optJSONArray("entries");
        if (entries == null) return 0;
        int n = 0;
        String day = date;
        while (findEntry(entries, day) != null) {
            n++;
            day = prevDate(day);
            if (day.isEmpty()) break;
        }
        return n;
    }

    /** Minutes of planned work completed on the date, 0 when there is no entry. */
    int minutesToday(String date) {
        JSONObject e = entryFor(date);
        return e == null ? 0 : Math.max(0, e.optInt("minutesDone", 0));
    }

    /** Moves yesterday's debrief focus to the front of tomorrow's plan, so the day
        starts with what the debrief named. Re-orders only — it never invents an
        item: when the focus lesson is not in the plan, the plan is returned
        unchanged. The caller (Heute routing, post-PR-#14) applies this between
        DailySessionPlanner.plan() and recordPlan(); adaptive need overrides the
        value-density order, the way Sonare's adaptive need overrides its weekly rhythm. */
    static List<DailySession.Item> prioritizeFocus(List<DailySession.Item> plan, Focus focus) {
        if (plan == null || plan.isEmpty() || focus == null || focus.lessonId.isEmpty()) return plan;
        int at = -1;
        for (int i = 0; i < plan.size(); i++) {
            DailySession.Item item = plan.get(i);
            if (item != null && focus.lessonId.equals(item.lessonId)) {
                at = i;
                break;
            }
        }
        if (at <= 0) return plan;
        List<DailySession.Item> out = new ArrayList<>(plan);
        out.add(0, out.remove(at));
        return out;
    }

    /** Records today's planned session (DailySessionPlanner plan, as Heute built
        it). Re-recording the same day updates the plan in place and keeps the
        stored streak; a first entry for a new day extends the streak only when
        yesterday has an entry. */
    boolean recordPlan(String date, List<DailySession.Item> plan, int budgetMin) {
        if (!isValidDate(date) || plan == null || store == null) return false;
        JSONObject root = loadRoot();
        try {
            JSONArray entries = root.optJSONArray("entries");
            if (entries == null) {
                entries = new JSONArray();
                root.put("entries", entries);
            }
            JSONObject entry = findEntry(entries, date);
            boolean fresh = entry == null;
            if (fresh) {
                entry = new JSONObject();
                entry.put("date", date);
                entries.put(entry);
            }
            String focusLessonId = "";
            int studyMinutes = 0;
            JSONArray reviewIds = new JSONArray();
            JSONArray decisionIds = new JSONArray();
            for (DailySession.Item item : plan) {
                if (item == null) continue;
                if (DailySession.KIND_LESSON.equals(item.kind)) {
                    if (focusLessonId.isEmpty() && !item.lessonId.isEmpty()) {
                        focusLessonId = item.lessonId;
                        studyMinutes = (int) Math.round(item.estMinutes);
                    }
                } else if (DailySession.KIND_DUE.equals(item.kind)
                        || DailySession.KIND_RETRIEVAL.equals(item.kind)) {
                    if (!item.lessonId.isEmpty()) reviewIds.put(item.lessonId);
                } else if (DailySession.KIND_DECISION.equals(item.kind)) {
                    if (!item.scenarioId.isEmpty()) decisionIds.put(item.scenarioId);
                }
            }
            entry.put("budgetMinutes", budgetMin);
            entry.put("plannedMinutes", (int) Math.round(DailySession.totalMinutes(plan)));
            entry.put("focusLessonId", focusLessonId);
            entry.put("focusText", DailySession.summaryLine(plan));
            entry.put("studyMinutes", studyMinutes);
            entry.put("reviewIds", reviewIds);
            entry.put("decisionIds", decisionIds);
            if (fresh) {
                entry.put("minutesDone", 0);
                entry.put("completed", false);
                entry.put("streak", streakInRoot(root, date));
            }
            trimEntries(entries);
            return saveRoot(root);
        } catch (Exception e) {
            return false;
        }
    }

    /** Adds completed planned-work minutes to the date's entry (creates a bare
        entry when the day has no plan yet, so work done outside Heute still counts). */
    boolean addMinutes(String date, int minutes) {
        if (!isValidDate(date) || minutes <= 0 || store == null) return false;
        JSONObject root = loadRoot();
        try {
            JSONArray entries = root.optJSONArray("entries");
            if (entries == null) {
                entries = new JSONArray();
                root.put("entries", entries);
            }
            JSONObject entry = findEntry(entries, date);
            if (entry == null) {
                entry = new JSONObject();
                entry.put("date", date);
                entry.put("budgetMinutes", 0);
                entry.put("plannedMinutes", 0);
                entry.put("studyMinutes", 0);
                entry.put("minutesDone", 0);
                entry.put("completed", false);
                entries.put(entry);
                entry.put("streak", streakInRoot(root, date));
            }
            entry.put("minutesDone", Math.max(0, entry.optInt("minutesDone", 0)) + minutes);
            trimEntries(entries);
            return saveRoot(root);
        } catch (Exception e) {
            return false;
        }
    }

    /** Marks one issue part done for the date (top-5 item 5, 5 Dec 2026):
        the explicit tick behind the issue contents list. Creates a bare
        entry when the day has no plan yet, so work done outside Heute still
        ticks. Idempotent — marking the same part twice stores it once and
        still returns true. recordPlan never clears this list: re-recording
        the day's plan keeps the ticks, so returning home mid-issue never
        loses progress. Part ids are DailyIssue ids ("lesson:<id>",
        "review:<id>", "decision:<id>"). */
    boolean markPartDone(String date, String partId) {
        if (!isValidDate(date) || partId == null || partId.trim().isEmpty() || store == null) return false;
        String id = partId.trim();
        JSONObject root = loadRoot();
        try {
            JSONArray entries = root.optJSONArray("entries");
            if (entries == null) {
                entries = new JSONArray();
                root.put("entries", entries);
            }
            JSONObject entry = findEntry(entries, date);
            if (entry == null) {
                entry = new JSONObject();
                entry.put("date", date);
                entry.put("budgetMinutes", 0);
                entry.put("plannedMinutes", 0);
                entry.put("studyMinutes", 0);
                entry.put("minutesDone", 0);
                entry.put("completed", false);
                entries.put(entry);
                entry.put("streak", streakInRoot(root, date));
            }
            JSONArray done = entry.optJSONArray("partsDone");
            if (done == null) {
                done = new JSONArray();
                entry.put("partsDone", done);
            }
            for (int i = 0; i < done.length(); i++) {
                if (id.equals(done.optString(i))) return saveRoot(root);
            }
            done.put(id);
            trimEntries(entries);
            return saveRoot(root);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Sets the learner's control on one part for the date: {@link DailySessionControls#PIN},
     * {@link DailySessionControls#SKIP}, or "" to clear. Controls apply to that day only.
     */
    boolean setPartControl(String date, String partId, String control) {
        if (!isValidDate(date) || partId == null || partId.trim().isEmpty() || store == null) return false;
        if (!"".equals(control) && !DailySessionControls.PIN.equals(control)
                && !DailySessionControls.SKIP.equals(control)) return false;
        String id = partId.trim();
        JSONObject root = loadRoot();
        try {
            JSONArray entries = root.optJSONArray("entries");
            if (entries == null) {
                entries = new JSONArray();
                root.put("entries", entries);
            }
            JSONObject entry = findEntry(entries, date);
            if (entry == null) {
                entry = new JSONObject();
                entry.put("date", date);
                entry.put("budgetMinutes", 0);
                entry.put("plannedMinutes", 0);
                entry.put("studyMinutes", 0);
                entry.put("minutesDone", 0);
                entry.put("completed", false);
                entries.put(entry);
                entry.put("streak", streakInRoot(root, date));
            }
            JSONObject controls = entry.optJSONObject("partControls");
            if (controls == null) {
                controls = new JSONObject();
                entry.put("partControls", controls);
            }
            if (control.isEmpty()) controls.remove(id);
            else controls.put(id, control);
            trimEntries(entries);
            return saveRoot(root);
        } catch (Exception e) {
            return false;
        }
    }

    /** The learner's part controls for the date (part id to PIN or SKIP). Empty when none. */
    Map<String, String> partControls(String date) {
        Map<String, String> out = new LinkedHashMap<>();
        if (!isValidDate(date)) return out;
        JSONObject e = entryFor(date);
        JSONObject controls = e == null ? null : e.optJSONObject("partControls");
        if (controls == null) return out;
        java.util.Iterator<String> keys = controls.keys();
        while (keys.hasNext()) {
            String id = keys.next();
            String value = controls.optString(id, "");
            if (!id.isEmpty() && (DailySessionControls.PIN.equals(value) || DailySessionControls.SKIP.equals(value))) {
                out.put(id, value);
            }
        }
        return out;
    }

    /** Part ids marked done for the date, in the order they were marked. */
    List<String> completedParts(String date) {
        List<String> out = new ArrayList<>();
        if (!isValidDate(date)) return out;
        JSONObject e = entryFor(date);
        if (e == null) return out;
        JSONArray done = e.optJSONArray("partsDone");
        if (done == null) return out;
        for (int i = 0; i < done.length(); i++) {
            String id = done.optString(i);
            if (!id.isEmpty()) out.add(id);
        }
        return out;
    }

    /** The issue number for the date: one more than the number of stored
        issue days before it. A count of stored days, not a streak — a missed
        day costs nothing the learner has learned, the next issue simply
        takes the next number. */
    int issueNumber(String date) {
        if (!isValidDate(date)) return 1;
        int n = 0;
        for (String d : entryDates()) {
            if (d.compareTo(date) < 0) n++;
        }
        return n + 1;
    }

    /** Stores the debrief for the date and marks the day complete. The
        debrief's tomorrow focus is what the next day's planner reads (via
        yesterdayFocus + prioritizeFocus); a target-minutes hint ("shorter")
        becomes the planner's stored budget (DailySession.KEY_BUDGET), so the
        adjustment reaches tomorrow's plan without touching any evidence. */
    boolean recordDebrief(String date, DebriefPlan.Debrief debrief, long now) {
        return recordDebrief(date, debrief, now, null);
    }

    /** Stores the debrief together with the agreed policy (enhancement P0-7).
        The policy is advice to the planner, stored on the same entry and free of
        any copied evidence. */
    boolean recordDebrief(String date, DebriefPlan.Debrief debrief, long now, DebriefPolicy.Policy policy) {
        return recordDebrief(date, debrief, now, policy, null);
    }

    /** Stores the debrief with the agreed policy and the causal attribution
        (enhancement P0-7). The attribution names one cause and the rival that was
        rejected; it is a note about the session's own observations, stored beside
        the debrief and never folded back into the evidence. */
    boolean recordDebrief(String date, DebriefPlan.Debrief debrief, long now,
                          DebriefPolicy.Policy policy, DebriefAttribution.Attribution attribution) {
        if (!isValidDate(date) || debrief == null || store == null) return false;
        JSONObject root = loadRoot();
        try {
            JSONArray entries = root.optJSONArray("entries");
            if (entries == null) {
                entries = new JSONArray();
                root.put("entries", entries);
            }
            JSONObject entry = findEntry(entries, date);
            if (entry == null) {
                entry = new JSONObject();
                entry.put("date", date);
                entry.put("budgetMinutes", 0);
                entry.put("plannedMinutes", 0);
                entry.put("studyMinutes", 0);
                entry.put("minutesDone", 0);
                entries.put(entry);
                entry.put("streak", streakInRoot(root, date));
            }
            JSONObject d = new JSONObject();
            d.put("strength", debrief.strength);
            d.put("weakness", debrief.weakness);
            d.put("pattern", debrief.pattern);
            d.put("changeNext", debrief.changeNext);
            d.put("tomorrowFocus", debrief.tomorrowFocus);
            d.put("tomorrowFocusLessonId", debrief.tomorrowFocusId);
            d.put("adjustedBy", debrief.adjustedBy);
            d.put("at", now);
            entry.put("debrief", d);
            if (policy != null && policy.present()) entry.put("policy", policy.toJson());
            if (attribution != null && attribution.present()) {
                entry.put("attribution", attribution.toJson());
            }
            entry.put("completed", true);
            trimEntries(entries);
            boolean saved = saveRoot(root);
            if (saved && debrief.targetMinutesHint >= 5 && debrief.targetMinutesHint <= 120) {
                // PR #14's budget key is a top-level store key, not a field of this
                // store's JSON root: DailySession.budgetMin() reads it straight from
                // the store and clamps to the same 5–120 range. Written only when
                // the debrief itself persisted.
                store.put(DailySession.KEY_BUDGET, String.valueOf(debrief.targetMinutesHint));
            }
            return saved;
        } catch (Exception e) {
            return false;
        }
    }

    /** The policy agreed on that day's debrief, or null. Validation is in
        DebriefPolicy.fromJson: a corrupt or undated block is ignored. */
    DebriefPolicy.Policy policyFor(String date) {
        if (!isValidDate(date)) return null;
        JSONObject e = entryFor(date);
        return e == null ? null : DebriefPolicy.fromJson(e.optJSONObject("policy"));
    }

    /** The stored cause and rejected rival for that day's debrief, or null. */
    DebriefAttribution.Attribution attributionFor(String date) {
        if (!isValidDate(date)) return null;
        JSONObject e = entryFor(date);
        return e == null ? null : DebriefAttribution.fromJson(e.optJSONObject("attribution"));
    }

    /** The newest policy at or before the date (up to a week back). A focus that
        was not reinforced inside its window comes back without the focus line
        (P0-7 guard: a focus expires after three days without new evidence), so
        the planner never keeps nudging a theme the evidence has left behind. */
    DebriefPolicy.Policy latestPolicy(String date) {
        if (!isValidDate(date)) return null;
        String day = date;
        for (int i = 0; i <= FOCUS_LOOKBACK_DAYS && !day.isEmpty(); i++) {
            DebriefPolicy.Policy p = policyFor(day);
            if (p != null) {
                return p.focusExpired(date, null) ? p.withoutFocus() : p;
            }
            day = prevDate(day);
        }
        return null;
    }

    /** Marks the deferred item as re-offered once, so it is not nudged again. */
    boolean markPolicyReoffered(String date) {
        if (!isValidDate(date) || store == null) return false;
        JSONObject root = loadRoot();
        try {
            JSONObject entry = findEntry(root.optJSONArray("entries"), date);
            if (entry == null) return false;
            JSONObject p = entry.optJSONObject("policy");
            if (p == null) return false;
            p.put("reoffered", true);
            return saveRoot(root);
        } catch (Exception e) {
            return false;
        }
    }

    /** Weekly review verdict key: JSON {"verdict","at"} with verdict agree, disagree or modify. */
    static final String WEEKLY_REVIEW_KEY = "review.week.v1";

    /** {completedDays, minutesDone} over the window ending at {@code date}. */
    int[] weekStats(String date, int windowDays) {
        int completed = 0, minutes = 0;
        if (isValidDate(date)) {
            String day = date;
            for (int i = 0; i < windowDays && !day.isEmpty(); i++) {
                JSONObject e = entryFor(day);
                if (e != null) {
                    if (e.optBoolean("completed", false)) completed++;
                    minutes += Math.max(0, e.optInt("minutesDone", 0));
                }
                day = prevDate(day);
            }
        }
        return new int[]{completed, minutes};
    }

    /** Records the learner's verdict on the engine's week (agree, disagree or modify). */
    boolean recordWeeklyVerdict(String verdict, long now) {
        if (store == null || !WeeklyReview.isVerdict(verdict)) return false;
        try {
            JSONObject o = new JSONObject();
            o.put("verdict", verdict);
            o.put("at", now);
            store.put(WEEKLY_REVIEW_KEY, o.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The stored weekly verdict, or null when none has been given. */
    WeeklyReview.Verdict weeklyVerdict() {
        if (store == null) return null;
        try {
            JSONObject o = new JSONObject(store.get(WEEKLY_REVIEW_KEY, ""));
            return WeeklyReview.Verdict.of(o.optString("verdict", ""), o.optLong("at", 0));
        } catch (Exception e) {
            return null;
        }
    }

    /** The completed debrief days in the window ending at {@code date}, newest first; each carries the
        lesson that debrief named as focus ("" when none). Feeds MistakePatterns. */
    List<MistakePatterns.Day> recentDebriefDays(String date, int windowDays) {
        List<MistakePatterns.Day> out = new ArrayList<>();
        if (!isValidDate(date)) return out;
        String day = date;
        for (int i = 0; i < windowDays && !day.isEmpty(); i++) {
            JSONObject e = entryFor(day);
            JSONObject d = e == null ? null : e.optJSONObject("debrief");
            if (d != null) out.add(new MistakePatterns.Day(day, d.optString("tomorrowFocusLessonId", "")));
            day = prevDate(day);
        }
        return out;
    }

    /** The most recent debrief focus before the given date (up to a week back),
        or an absent focus when no recent debrief set one. */
    Focus yesterdayFocus(String date) {
        if (!isValidDate(date)) return new Focus("", "");
        String day = prevDate(date);
        for (int i = 0; i < FOCUS_LOOKBACK_DAYS && !day.isEmpty(); i++) {
            JSONObject e = entryFor(day);
            if (e != null) {
                JSONObject d = e.optJSONObject("debrief");
                if (d != null) {
                    String text = d.optString("tomorrowFocus", "").trim();
                    if (!text.isEmpty()) {
                        return new Focus(text, d.optString("tomorrowFocusLessonId", ""));
                    }
                }
            }
            day = prevDate(day);
        }
        return new Focus("", "");
    }

    /** Lesson ids that were a debrief's tomorrow focus at least minCount times
        in the days before the given date: a topic that keeps coming back is
        stable evidence, not a one-day blip — the debrief treats it as
        recurring even from a single observation today (the state-of-the-art
        version of the pattern line: a week of debriefs, not just yesterday).
        Ordered by most recent occurrence first (the scan walks backwards
        from the given date); callers only need the set. */
    List<String> recurringFocusTopics(String date, int days, int minCount) {
        List<String> out = new ArrayList<>();
        if (!isValidDate(date) || days < 1 || minCount < 1) return out;
        Map<String, Integer> counts = new LinkedHashMap<>();
        String day = prevDate(date);
        for (int i = 0; i < days && !day.isEmpty(); i++) {
            JSONObject e = entryFor(day);
            if (e != null) {
                JSONObject d = e.optJSONObject("debrief");
                if (d != null) {
                    String id = d.optString("tomorrowFocusLessonId", "").trim();
                    if (!id.isEmpty()) counts.put(id, counts.getOrDefault(id, 0) + 1);
                }
            }
            day = prevDate(day);
        }
        for (Map.Entry<String, Integer> c : counts.entrySet()) {
            if (c.getValue() >= minCount) out.add(c.getKey());
        }
        return out;
    }

    private JSONObject findEntry(JSONArray entries, String date) {
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e != null && date.equals(e.optString("date"))) return e;
        }
        return null;
    }

    /** Keeps the newest MAX_ENTRIES days: the entry with the oldest date goes,
        whichever position it was appended at (days are normally recorded in
        order, but a late debrief must never evict today). */
    private void trimEntries(JSONArray entries) {
        while (entries.length() > MAX_ENTRIES) {
            int oldest = -1;
            String oldestDate = null;
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i);
                if (e == null) continue;
                String date = e.optString("date");
                if (oldest < 0 || date.compareTo(oldestDate) < 0) {
                    oldest = i;
                    oldestDate = date;
                }
            }
            if (oldest < 0) return;
            entries.remove(oldest);
        }
    }

    private JSONObject loadRoot() {
        if (store == null) return new JSONObject();
        try {
            String raw = store.get(STORE_KEY, "");
            if (raw == null || raw.trim().isEmpty()) return new JSONObject();
            return new JSONObject(raw);
        } catch (Exception e) {
            // A corrupt store degrades to empty, like DecisionEngine.load: the day is rebuilt, nothing crashes.
            return new JSONObject();
        }
    }

    private boolean saveRoot(JSONObject root) {
        if (store == null) return false;
        try {
            store.put(STORE_KEY, root.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Dates with stored entries, oldest first — for debugging and tests. */
    List<String> entryDates() {
        List<String> out = new ArrayList<>();
        JSONArray entries = loadRoot().optJSONArray("entries");
        if (entries == null) return out;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e != null && !e.optString("date").isEmpty()) out.add(e.optString("date"));
        }
        return out;
    }
}
