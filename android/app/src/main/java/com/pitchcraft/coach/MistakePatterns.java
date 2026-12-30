package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Recurring weak spots across recent debriefs. Pure logic, no Android imports.
 *
 * <p>Input is one record per completed debrief day: the date and the lesson the debrief named as
 * tomorrow's focus (empty when it named none). A lesson is a PATTERN only when it was named on at
 * least {@link #MIN_DAYS} different days inside the window. One day is a note, never a pattern —
 * the same evidence rule as DebriefPlan. Output is sorted most-recurring first, with the day count
 * and whether it appeared in the more recent half of the window (a rising or fading signal).
 */
final class MistakePatterns {
    /** Days of debriefs to look back over. */
    static final int WINDOW_DAYS = 7;
    /** A lesson named on this many days is a pattern. */
    static final int MIN_DAYS = 2;

    private MistakePatterns() {
    }

    /** One debrief day: its date (yyyy-MM-dd), and the lesson it named as focus ("" if none). */
    static final class Day {
        final String date;
        final String focusLessonId;

        Day(String date, String focusLessonId) {
            this.date = date == null ? "" : date;
            this.focusLessonId = focusLessonId == null ? "" : focusLessonId.trim();
        }
    }

    /** One recurring lesson. {@code recent} is true when it appeared in the newer half of the window. */
    static final class Pattern {
        final String lessonId;
        final int days;
        final boolean recent;

        Pattern(String lessonId, int days, boolean recent) {
            this.lessonId = lessonId;
            this.days = days;
            this.recent = recent;
        }
    }

    /**
     * Patterns over the days given. {@code days} is any list of debrief days; only days whose
     * date string sorts within the window ending at {@code today} count. Dates compare as strings
     * because they are yyyy-MM-dd.
     */
    static List<Pattern> detect(List<Day> days, String today, int windowDays) {
        List<Pattern> out = new ArrayList<>();
        if (days == null || today == null || today.isEmpty() || windowDays <= 0) return out;
        if (!DailySessionStore.isValidDate(today)) return out;
        String earliest = today;
        for (int i = 0; i < windowDays; i++) earliest = DailySessionStore.prevDate(earliest);
        String midpoint = today;
        for (int i = 0; i < windowDays / 2; i++) midpoint = DailySessionStore.prevDate(midpoint);
        Map<String, Integer> count = new LinkedHashMap<>();
        Map<String, Boolean> recent = new LinkedHashMap<>();
        for (Day d : days) {
            if (d == null || d.focusLessonId.isEmpty()) continue;
            if (d.date.compareTo(earliest) < 0 || d.date.compareTo(today) > 0) continue;
            Integer n = count.get(d.focusLessonId);
            count.put(d.focusLessonId, n == null ? 1 : n + 1);
            if (d.date.compareTo(midpoint) >= 0) recent.put(d.focusLessonId, true);
        }
        for (Map.Entry<String, Integer> e : count.entrySet()) {
            if (e.getValue() < MIN_DAYS) continue;
            out.add(new Pattern(e.getKey(), e.getValue(), recent.containsKey(e.getKey())));
        }
        out.sort((x, y) -> x.days != y.days ? Integer.compare(y.days, x.days) : x.lessonId.compareTo(y.lessonId));
        return out;
    }

    /** The one-line learner-facing sentence for the top pattern, or "" when none. */
    static String summaryLine(List<Pattern> patterns, String lessonLabel) {
        if (patterns == null || patterns.isEmpty()) return "";
        Pattern top = patterns.get(0);
        String label = lessonLabel == null || lessonLabel.isEmpty() ? top.lessonId : lessonLabel;
        return "Recurring: " + label + " was your debrief focus on " + top.days + " of the last "
                + WINDOW_DAYS + " days" + (top.recent ? ", still coming up." : ".");
    }
}
