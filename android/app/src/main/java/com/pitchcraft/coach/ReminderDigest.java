package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure decision logic for retrieval-practice reminders and the daily briefing
 * (upgrade lane 8, 12 Dec 2026). No Android imports: every rule that decides
 * whether a notification is sent, what it says and where it deep-links is
 * unit-testable on a plain JVM. {@link ReviewReminderWorker} only gathers
 * stored state at fire time, asks this class, and posts the result.
 *
 * <p>Learning design, in three stages. GUIDED: the briefing frames today's
 * session and names one mission. TRY OWN: the digest notification itself is
 * the first retrieval attempt — it cues the top due lesson by title only and
 * asks the learner to recall before opening; the answer is never in the
 * notification, and no question is invented when stored data cannot supply
 * one (the lesson is named, nothing more). FEEDBACK: opening lands straight
 * in that lesson's graded recall, whose result reschedules through
 * {@link AdaptiveReview} as before. Cue detail fades as recall evidence
 * (AdaptiveReview reps) grows: a guided prompt early, a bare title later.
 *
 * <p>Copy rules: never guilt, never a streak threat, never a promised minute
 * (WorkManager is inexact, so copy says "today"). One digest covers every
 * due lesson; the briefing replaces the digest on days it already carried
 * the due count, so the two never stack the same recall twice in one day.
 */
final class ReminderDigest {

    private ReminderDigest() {
    }

    /** One due lesson as stored state describes it at fire time. */
    static final class DueLesson {
        final String id;
        final String title;
        final long dueAtMs;
        /** Graded recall repetitions so far (AdaptiveReview reps); drives cue fading. */
        final int recallEvidence;

        DueLesson(String id, String title, long dueAtMs, int recallEvidence) {
            this.id = id == null ? "" : id.trim();
            this.title = title == null ? "" : title.trim();
            this.dueAtMs = dueAtMs;
            this.recallEvidence = Math.max(0, recallEvidence);
        }

        /** Display name: the stored title, or the id when no title is stored. Never invented. */
        String displayName() {
            return title.isEmpty() ? id : title;
        }
    }

    /** What the worker should do. {@code send=false} always carries a reason for tests/logs. */
    static final class Decision {
        final boolean send;
        final String reason;
        final String title;
        final String body;
        /** Lesson the tap opens (digest / briefing recall action), or "" for the session. */
        final String openLessonId;
        final int dueCount;
        /** 0 = guided cue, 1 = short cue, 2 = bare title. Fades with recall evidence. */
        final int cueLevel;

        private Decision(boolean send, String reason, String title, String body,
                         String openLessonId, int dueCount, int cueLevel) {
            this.send = send;
            this.reason = reason;
            this.title = title;
            this.body = body;
            this.openLessonId = openLessonId;
            this.dueCount = dueCount;
            this.cueLevel = cueLevel;
        }

        static Decision skip(String reason) {
            return new Decision(false, reason, "", "", "", 0, 0);
        }

        /**
         * Deep-link extras for MainActivity's existing intent contract:
         * "openLesson" opens that lesson's recall, "openPage" opens a page
         * ("session" for the briefing). Pure so tests can assert routing
         * without Android.
         */
        Map<String, String> intentExtras() {
            Map<String, String> extras = new LinkedHashMap<>();
            if (!openLessonId.isEmpty()) extras.put("openLesson", openLessonId);
            return extras;
        }
    }

    /** Stored daily-cap state, read/written by the worker around a decision. */
    static final class DayState {
        /** yyyy-MM-dd the digest last sent, or "". */
        final String digestSentDay;
        /** yyyy-MM-dd the briefing last sent, or "". */
        final String briefingSentDay;
        /** Due count the briefing carried that day; -1 when it carried none. */
        final int briefingDueCount;
        /** yyyy-MM-dd the learner tapped "Done for today", or "". */
        final String doneForDay;

        DayState(String digestSentDay, String briefingSentDay, int briefingDueCount,
                 String doneForDay) {
            this.digestSentDay = digestSentDay == null ? "" : digestSentDay;
            this.briefingSentDay = briefingSentDay == null ? "" : briefingSentDay;
            this.briefingDueCount = briefingDueCount;
            this.doneForDay = doneForDay == null ? "" : doneForDay;
        }

        static DayState empty() {
            return new DayState("", "", -1, "");
        }
    }

    // ------------------------------------------------------------------ digest

    /**
     * The one daily digest for every due lesson. Rules, in order: nothing due
     * sends nothing; "Done for today" suppresses the rest of the day; the cap
     * is one digest per day (a user-tapped snooze re-fire passes
     * {@code snoozeRefire=true} and is the only exception); a briefing that
     * already carried today's due count replaces the digest. Quiet hours are
     * handled at schedule time ({@link #nextFireMs}), not by dropping a due
     * recall here.
     */
    static Decision digest(List<DueLesson> due, String today, DayState state,
                           boolean snoozeRefire) {
        List<DueLesson> ordered = orderedDue(due);
        if (ordered.isEmpty()) return Decision.skip("nothing-due");
        DayState s = state == null ? DayState.empty() : state;
        if (today != null && today.equals(s.doneForDay)) return Decision.skip("done-for-today");
        if (!snoozeRefire && today != null && today.equals(s.digestSentDay)) {
            return Decision.skip("daily-cap");
        }
        if (!snoozeRefire && today != null && today.equals(s.briefingSentDay)
                && s.briefingDueCount > 0) {
            return Decision.skip("briefing-already-carried-due");
        }
        DueLesson top = ordered.get(0);
        int cue = cueLevel(top.recallEvidence);
        String body = recallCue(top, cue);
        if (ordered.size() > 1) {
            body += " " + ordered.size() + " recall checks are due today; this one is first.";
        } else {
            body += " One recall check is due today.";
        }
        return new Decision(true, "due", "Recall, before you open it", body,
                top.id, ordered.size(), cue);
    }

    /** Oldest due first (ties by id), blanks and duplicates removed. */
    static List<DueLesson> orderedDue(List<DueLesson> due) {
        List<DueLesson> out = new ArrayList<>();
        if (due == null) return out;
        List<String> seen = new ArrayList<>();
        for (DueLesson lesson : due) {
            if (lesson == null || lesson.id.isEmpty() || seen.contains(lesson.id)) continue;
            seen.add(lesson.id);
            out.add(lesson);
        }
        Collections.sort(out, new Comparator<DueLesson>() {
            @Override public int compare(DueLesson a, DueLesson b) {
                int byDue = Long.compare(a.dueAtMs, b.dueAtMs);
                return byDue != 0 ? byDue : a.id.compareTo(b.id);
            }
        });
        return out;
    }

    /**
     * Cue fading: with little recall evidence the notification guides the
     * attempt; as graded reps accumulate it says less, so the retrieval is
     * increasingly the learner's own. The cue names the lesson and asks for
     * recall — it never contains the answer or an invented question.
     */
    static int cueLevel(int recallEvidence) {
        if (recallEvidence >= 4) return 2;
        if (recallEvidence >= 2) return 1;
        return 0;
    }

    static String recallCue(DueLesson top, int cue) {
        String name = top.displayName();
        if (cue >= 2) return "“" + name + "” — recall it from memory, then check.";
        if (cue == 1) return "Before you open it: what do you remember from “" + name + "”?";
        return "Before you open it, bring “" + name + "” to mind: what were its key points, "
                + "in your own words? Then open it and check yourself.";
    }

    // ---------------------------------------------------------------- briefing

    /** Stored inputs for the briefing, gathered at fire time; all may be absent. */
    static final class BriefingInput {
        /** Today's stored session summary (DailySessionStore focusText), or "". */
        final String sessionHeadline;
        /** True when today's stored session is already completed. */
        final boolean sessionCompleted;
        final List<DueLesson> due;
        /** One mission / weak-axis line from stored state (yesterday's debrief focus), or "". */
        final String mission;
        /** Unfinished Coach K thread/revision label from stored state, or "". */
        final String coachKOpen;

        BriefingInput(String sessionHeadline, boolean sessionCompleted, List<DueLesson> due,
                      String mission, String coachKOpen) {
            this.sessionHeadline = clean(sessionHeadline);
            this.sessionCompleted = sessionCompleted;
            this.due = due;
            this.mission = clean(mission);
            this.coachKOpen = clean(coachKOpen);
        }

        private static String clean(String value) {
            return value == null ? "" : value.trim();
        }
    }

    /**
     * The opt-in daily briefing. Computed at fire time from stored state and
     * re-checked there: when nothing is due, no session is waiting and no
     * thread is open, it sends nothing. One per day; "Done for today" on the
     * digest also quiets the briefing. The tap deep-links today's session;
     * when lessons are due the worker adds a recall action for the top one
     * (see {@link Decision#openLessonId}), and that briefing then replaces
     * today's digest.
     */
    static Decision briefing(BriefingInput input, String today, DayState state) {
        if (input == null) return Decision.skip("no-input");
        DayState s = state == null ? DayState.empty() : state;
        if (today != null && today.equals(s.doneForDay)) return Decision.skip("done-for-today");
        if (today != null && today.equals(s.briefingSentDay)) return Decision.skip("daily-cap");

        List<DueLesson> ordered = orderedDue(input.due);
        boolean sessionWaiting = !input.sessionHeadline.isEmpty() && !input.sessionCompleted;
        if (ordered.isEmpty() && !sessionWaiting && input.mission.isEmpty()
                && input.coachKOpen.isEmpty()) {
            return Decision.skip("nothing-due");
        }

        List<String> lines = new ArrayList<>();
        if (sessionWaiting) lines.add("Today: " + input.sessionHeadline);
        if (!ordered.isEmpty()) {
            DueLesson top = ordered.get(0);
            lines.add(ordered.size() == 1
                    ? "One recall check is due today — first, “" + top.displayName() + "”."
                    : ordered.size() + " recall checks are due today — first, “"
                            + top.displayName() + "”.");
        }
        if (!input.mission.isEmpty()) lines.add("Mission: " + input.mission);
        if (!input.coachKOpen.isEmpty()) {
            lines.add("Coach K thread still open: " + input.coachKOpen);
        }
        StringBuilder body = new StringBuilder();
        for (String line : lines) {
            if (body.length() > 0) body.append('\n');
            body.append(line);
        }
        String openLesson = ordered.isEmpty() ? "" : ordered.get(0).id;
        int cue = ordered.isEmpty() ? 0 : cueLevel(ordered.get(0).recallEvidence);
        return new Decision(true, "briefing", "Today in Trequo", body.toString(),
                openLesson, ordered.size(), cue);
    }

    /** Briefing tap routing: today's session, always (recall is its action). */
    static Map<String, String> briefingIntentExtras() {
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("openPage", "session");
        return extras;
    }

    // ------------------------------------------------------------- time rules

    static final int DEFAULT_QUIET_START_HOUR = 22;
    static final int DEFAULT_QUIET_END_HOUR = 7;
    /** "Snooze to evening" target hour, local time. */
    static final int SNOOZE_EVENING_HOUR = 19;

    static int clampHour(int hour, int fallback) {
        return hour < 0 || hour > 23 ? fallback : hour;
    }

    /** True when {@code hour} falls in [quietStart, quietEnd), wrapping midnight. */
    static boolean inQuietHours(int hour, int quietStart, int quietEnd) {
        int h = clampHour(hour, 12);
        int start = clampHour(quietStart, DEFAULT_QUIET_START_HOUR);
        int end = clampHour(quietEnd, DEFAULT_QUIET_END_HOUR);
        if (start == end) return false;
        if (start < end) return h >= start && h < end;
        return h >= start || h < end;
    }

    /**
     * Next fire instant for a daily notification at {@code hour}: today at
     * that hour if still ahead, else tomorrow — then pushed out of quiet
     * hours to the quiet-end hour. WorkManager delivery is inexact around
     * this instant, which is why copy promises "today", never a minute.
     */
    static long nextFireMs(long now, int hour, int quietStart, int quietEnd) {
        int h = clampHour(hour, ReviewReminders.DEFAULT_HOUR);
        if (inQuietHours(h, quietStart, quietEnd)) {
            h = clampHour(quietEnd, DEFAULT_QUIET_END_HOUR);
        }
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(now);
        next.set(Calendar.HOUR_OF_DAY, h);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= now) next.add(Calendar.DAY_OF_YEAR, 1);
        return next.getTimeInMillis();
    }

    /**
     * Snooze-to-evening target: today at {@link #SNOOZE_EVENING_HOUR} when
     * that is at least 30 minutes away, otherwise the next regular reminder
     * fire (tomorrow at the picked hour, outside quiet hours).
     */
    static long snoozeTargetMs(long now, int reminderHour, int quietStart, int quietEnd) {
        Calendar evening = Calendar.getInstance();
        evening.setTimeInMillis(now);
        evening.set(Calendar.HOUR_OF_DAY, SNOOZE_EVENING_HOUR);
        evening.set(Calendar.MINUTE, 0);
        evening.set(Calendar.SECOND, 0);
        evening.set(Calendar.MILLISECOND, 0);
        if (evening.getTimeInMillis() >= now + 30L * 60L * 1000L
                && !inQuietHours(SNOOZE_EVENING_HOUR, quietStart, quietEnd)) {
            return evening.getTimeInMillis();
        }
        return nextFireMs(now, reminderHour, quietStart, quietEnd);
    }
}
