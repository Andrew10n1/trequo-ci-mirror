package com.pitchcraft.coach;

/**
 * Pure journey maths for the Learn path (Lane B, ui-ux-transformation, 3 Dec 2026).
 *
 * <p>A track is a section of the magazine; each lesson is one feature in it. The learner always
 * sees where they are (the first unfinished feature), what is done, and what is still locked. The
 * unlock rule is unchanged from the old track list: a lesson is unlocked when the previous lesson
 * in the track reached mastery 2 or above, and a lesson counts as proficient at mastery 2 or
 * above. Mastery itself still lives in the store under {@code mastery.LESSONID} (0-3).
 *
 * <p>No Android imports: the rule, the stop states and the progress counts are unit-testable
 * without a device. The drawing lives in {@link LearnJourneyView}; LearnHub owns the store reads
 * and turns each lesson into a {@link Stop} through {@link #stateOf(boolean, int, boolean, boolean)}.
 *
 * <p>Icon-first (owner, 3 Dec 2026, 17:57): a stop's state is an icon, not a word. The glyph for a
 * state lives here so the mapping is testable and shared: {@link #stateGlyph(StopState)}. The
 * words stay only in the content description (accessibility) — see LearnJourneyView. Headlines
 * and standfirsts are never iconified (owner clarification, 17:58): only the chrome around them
 * is. A stop that is today's session lesson carries {@link Stop#session} (set by LearnHub from
 * the session key) and is marked with a gold dot in the view.
 *
 * <p>Purple direction (T3, 4 Dec 2026): Learn is the FM training schedule — the eight tracks
 * as a data-dense table (track, lessons, progress as a thin gold bar, next lesson) and the
 * lessons as fixture rows. The table's maths lives here, pure and unit-tested
 * ({@link #summarise(int[])}): the view (LearnHub) draws it, this class counts it. The
 * chrome reads {@code TrequoTheme} tokens (dark purple surfaces, soft-gold accent); no colour
 * lives in this file. The journey strip keeps its honest contract: study/decision are shown,
 * not tappable — no lesson&rarr;match mapping exists in main.
 */
final class LearnJourneyModel {

    /** Where one lesson sits on the path. */
    enum StopState {
        /** Mastery 2 or above, no recall check due. */
        DONE,
        /** Mastery 2 or above, but the stored recall check has come due. Still proficient. */
        REVIEW_DUE,
        /** The first unfinished, unlocked lesson: the learner's next stop. */
        CURRENT,
        /** Unlocked and unfinished, but not the next stop. */
        OPEN,
        /** The previous lesson is not proficient yet. */
        LOCKED
    }

    /** One feature in a section's index. Plain data; the view decides how it looks. */
    static final class Stop {
        /** 1-based position on the path (the number the learner sees). */
        final int number;
        final String id;
        final String title;
        final StopState state;
        /** Stored quiz result as "right/total", or "" when there is none. */
        final String score;
        /** Why this stop cannot be opened yet (locked stops only), or "". */
        final String hint;
        final boolean reviewDue;
        /**
         * True when this lesson is today's session lesson (the session key from
         * {@code ImmersiveJourney.sessionLessonId}). Set by LearnHub after construction; the view
         * marks it with a gold dot. Default false.
         */
        boolean session;

        Stop(int number, String id, String title, StopState state, String score, String hint, boolean reviewDue) {
            this.number = number;
            this.id = id;
            this.title = title;
            this.state = state;
            this.score = score == null ? "" : score;
            this.hint = hint == null ? "" : hint;
            this.reviewDue = reviewDue;
        }
    }

    private LearnJourneyModel() {
    }

    /**
     * The state of one stop. The lock is decided first: a locked lesson shows as locked whatever
     * its mastery says. A proficient lesson shows as {@link StopState#REVIEW_DUE} only while its
     * recall check is due; it is still proficient (see {@link #isProficient(StopState)}).
     */
    static StopState stateOf(boolean unlocked, int mastery, boolean reviewDue, boolean isCurrent) {
        if (!unlocked) return StopState.LOCKED;
        if (mastery >= 2) return reviewDue ? StopState.REVIEW_DUE : StopState.DONE;
        return isCurrent ? StopState.CURRENT : StopState.OPEN;
    }

    /** Proficient means mastery 2 or above, whether or not a recall check is due. */
    static boolean isProficient(StopState state) {
        return state == StopState.DONE || state == StopState.REVIEW_DUE;
    }

    /** Index of the first lesson whose mastery is below 2 (the next stop), or -1 when all are done. */
    static int firstOpenIndex(int[] mastery) {
        if (mastery == null) return -1;
        for (int i = 0; i < mastery.length; i++) if (mastery[i] < 2) return i;
        return -1;
    }

    /** Lessons at mastery 2 or above. */
    static int proficientCount(int[] mastery) {
        if (mastery == null) return 0;
        int n = 0;
        for (int level : mastery) if (level >= 2) n++;
        return n;
    }

    /**
     * One track's row in the training-schedule table (T3, 4 Dec 2026): how many lessons it
     * holds, how many are proficient, and which lesson is next. Plain data; LearnHub draws the
     * row (thin gold progress bar, "proficient/total" numerals, next-lesson title) from this.
     */
    static final class TrackSummary {
        /** Lessons in the track. */
        final int total;
        /** Lessons at mastery 2 or above. */
        final int proficient;
        /** Index of the first lesson with mastery below 2, or -1 when the track is complete. */
        final int nextIndex;

        TrackSummary(int total, int proficient, int nextIndex) {
            this.total = total;
            this.proficient = proficient;
            this.nextIndex = nextIndex;
        }

        /** Progress as a 0..1 fraction; 0 when the track holds no lessons. */
        float progress() {
            return total <= 0 ? 0f : (float) proficient / total;
        }

        /** True when every lesson in the track is proficient (and the track is not empty). */
        boolean complete() {
            return total > 0 && nextIndex < 0;
        }
    }

    /** The table row for one track's mastery levels (0-3, in track order). Null counts as an empty track. */
    static TrackSummary summarise(int[] mastery) {
        if (mastery == null) return new TrackSummary(0, 0, -1);
        return new TrackSummary(mastery.length, proficientCount(mastery), firstOpenIndex(mastery));
    }

    /** The one word the learner sees for a stop's state. */
    static String stateWord(StopState state) {
        switch (state) {
            case DONE: return "Done";
            case REVIEW_DUE: return "Review due";
            case CURRENT: return "Next";
            case OPEN: return "Open";
            case LOCKED: return "Locked";
            default: return "";
        }
    }

    /**
     * The icon glyph for a stop's state (icon-first, owner 3 Dec 2026): done and review-due are
     * a check, the next stop is a play arrow, open and locked stops show their number instead —
     * a locked number reads muted with no chevron. The glyph is drawn on the stop's disc by
     * {@link LearnJourneyView}; the word stays only in the content description (see
     * {@link #stateWord(StopState)}). Returns "" when the disc shows the number.
     */
    static String stateGlyph(StopState state) {
        switch (state) {
            case DONE:
            case REVIEW_DUE: return "\u2713";
            case CURRENT: return "\u25B6";
            default: return "";
        }
    }

    /** True when the stop's disc shows its number (open and locked stops) rather than a glyph. */
    static boolean showsNumber(StopState state) {
        return state == StopState.OPEN || state == StopState.LOCKED;
    }
}
