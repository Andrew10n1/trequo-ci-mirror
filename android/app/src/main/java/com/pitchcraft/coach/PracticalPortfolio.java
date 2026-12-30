package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Practical portfolio: the qualifications a coach records for themselves, and the evidence the app
 * can actually count from what is already stored. Pure logic, no Android views and no storage.
 *
 * Deliberately not present here: any claim that a qualification is verified by Trequo, any
 * computed "CPD hours" total, and any pass/fail judgement of the coach. Trequo is professional
 * development, not a qualification, and the self-audit is labelled as the coach's own rating.
 * Scored feedback-loop exercises (FeedbackRubric) are kept alongside as evidence records: what
 * was scored, in which domain, and whether it met the rubric bar. They are counts of stored
 * work, never a mastery level and never a verified qualification.
 */
final class PracticalPortfolio {
    static final long DAY_MS = 24L * 60L * 60L * 1000L;
    /** A qualification whose expiry falls inside this window is surfaced as needing attention. */
    static final int EXPIRY_WARNING_DAYS = 60;

    static final class Qualification {
        String name = "";
        String awardingBody = "";
        String reference = "";
        /** Milliseconds; 0 when the coach did not record a date. */
        long earnedAt;
        /** Milliseconds; 0 when the qualification does not expire. */
        long expiresAt;
    }

    /** Counts of records that exist on this device. Nothing is estimated or extrapolated. */
    static final class Evidence {
        int assessedAttempts;
        int passedAttempts;
        int sessionPlans;
        int matchClips;
        int matchReviews;

        /** Judged evidence (scoring lane, #13): what the records show the coach can do.
         * Counts stay as a secondary activity line; these are the evidence. */
        int improvingDecisions;
        int strongFirstAttempts;
        int coveredScenarios;
        int exposedScenarios;
        int selfMarkedReviews;
        /** Committed reader teach-backs (deterministic rubric; not judged evidence). */
        int teachBacks;

        int total() {
            return assessedAttempts + sessionPlans + matchClips + matchReviews;
        }

        int judgedTotal() {
            return assessedAttempts + improvingDecisions + strongFirstAttempts
                    + coveredScenarios + selfMarkedReviews;
        }

        boolean isEmpty() {
            return total() == 0 && improvingDecisions == 0 && strongFirstAttempts == 0
                    && coveredScenarios == 0 && selfMarkedReviews == 0 && teachBacks == 0;
        }
    }

    /** The coach's own rating against the app's four practice-rubric areas, 0 when not rated. */
    static final class SelfAudit {        static final String[] AREAS = {"application", "specificity", "evidence", "reflection"};
        final int[] ratings = new int[AREAS.length];
        String note = "";

        int ratedCount() {
            int n = 0;
            for (int r : ratings) if (r > 0) n++;
            return n;
        }

        int average() {
            int sum = 0, n = 0;
            for (int r : ratings) {
                if (r > 0) {
                    sum += r;
                    n++;
                }
            }
            return n == 0 ? 0 : Math.round(sum / (float) n);
        }
    }

    /**
     * One piece of lab work recorded as portfolio evidence: a drill run from a clip, a quiz
     * answered, a decision defended, or an assessed Game Model run. "passed" means the work met
     * its own bar at the time (drill completed, quiz predicted right, decision recorded against
     * the model, assessed run covered with no blocking issue) — never a mastery level and never
     * a verified qualification. An entry is only written when the coach actually did the work.
     */
    static final class LabEntry {
        static final String KIND_DRILL = "drill";
        static final String KIND_QUIZ = "quiz";
        static final String KIND_DECISION = "decision";
        static final String KIND_ASSESSED = "assessed";
        /** A self-mark against the expert guides: the coach counted what they saw. */
        static final String KIND_SELF_MARK = "self-mark";

        String kind = "";
        String title = "";
        String detail = "";
        /** Milliseconds; 0 when the record has no time. */
        long at;
        boolean passed;
        /** What it came from: a clip id, a scenario id, or "all" for a full assessed run. */
        String sourceId = "";
    }
    /** One scored feedback-loop exercise, kept as an evidence record. Scores are 0-10 per loop
     * axis (observation, interpretation, falsification, principle); "passed" means the written
     * answer met the rubric bar (AI estimate), never a mastery level or a qualification. */
    static final class RubricExercise {
        String exerciseId = "";
        String domain = "";
        /** Milliseconds; 0 when the record has no time. */
        long at;
        int observation;
        int interpretation;
        int falsification;
        int principle;
        boolean passed;
        /** Data verdict for this exercise, normalised ("confirmed" / "challenged" /
         * "unavailable"); "" when the record was written before verdict storage, which reads
         * back as unavailable — never invented. Written at stage 1, when the data check runs. */
        String dataVerdict = "";
        /** Key data lines behind the verdict (the check's summary lines with the numbers);
         * empty when none were stored. Capped at write time by the store. */
        final List<String> verdictLines = new ArrayList<>();
        /** Coach K challenge text issued for this exercise; "" when none was issued. Written
         * at stage 2, when Coach K responds. */
        String challengeText = "";
        /** Anchor the challenge disputes; "" when undocked or none. */
        String challengeAnchor = "";
        /** Plain reason Coach K was unavailable; "" when not applicable. */
        String challengeUnavailable = "";
    }

    String title = "";
    final List<Qualification> qualifications = new ArrayList<>();
    final SelfAudit selfAudit = new SelfAudit();
    final List<LabEntry> labEntries = new ArrayList<>();

    /** One lab entry, stamped now. Blank kind or title is refused (null, not an entry). */
    static LabEntry lab(String kind, String title, String detail, boolean passed, String sourceId) {
        if (kind == null || kind.trim().isEmpty() || title == null || title.trim().isEmpty()) return null;
        LabEntry e = new LabEntry();
        e.kind = kind.trim();
        e.title = title.trim();
        e.detail = detail == null ? "" : detail.trim();
        e.at = System.currentTimeMillis();
        e.passed = passed;
        e.sourceId = sourceId == null ? "" : sourceId.trim();
        return e;
    }

    int labCount(String kind) {
        int n = 0;
        for (LabEntry e : labEntries) if (kind.equals(e.kind)) n++;
        return n;
    }

    int labPassed(String kind) {
        int n = 0;
        for (LabEntry e : labEntries) if (kind.equals(e.kind) && e.passed) n++;
        return n;
    }

    /**
     * Progression over time (4 Dec 2026): lab evidence that shows a trend, not just a list.
     * Entries are in the order they were recorded, oldest first, so a streak is counted from the
     * newest entry backwards. Only assessed Game Model runs count — a drill or a quiz is practice,
     * not an assessment. "Passed" keeps its existing meaning: the run met its own bar at the time.
     */

    /** Assessed passes in a row, counting back from the newest assessed entry. 0 when the newest assessed run did not pass, or there is none. */
    static int assessedStreak(List<LabEntry> entries) {
        if (entries == null) return 0;
        int streak = 0;
        for (int i = entries.size() - 1; i >= 0; i--) {
            LabEntry e = entries.get(i);
            if (!LabEntry.KIND_ASSESSED.equals(e.kind)) continue;
            if (!e.passed) break;
            streak++;
        }
        return streak;
    }

    /** The longest run of consecutive assessed passes anywhere in the record. 0 when none passed. */
    static int bestAssessedStreak(List<LabEntry> entries) {
        if (entries == null) return 0;
        int best = 0, run = 0;
        for (LabEntry e : entries) {
            if (!LabEntry.KIND_ASSESSED.equals(e.kind)) continue;
            if (e.passed) {
                run++;
                if (run > best) best = run;
            } else {
                run = 0;
            }
        }
        return best;
    }

    /**
     * Assessed runs per phase, as phase id to {passed, total}. A full assessed run (source "all")
     * and entries whose scenario is unknown are left out — they test every phase at once, or none
     * the app can name, so counting them against one phase would be invented. Phases with no
     * assessed entries are absent, not zero.
     */
    static Map<String, int[]> assessedByPhase(List<LabEntry> entries) {
        Map<String, int[]> out = new LinkedHashMap<>();
        if (entries == null) return out;
        for (LabEntry e : entries) {
            if (!LabEntry.KIND_ASSESSED.equals(e.kind)) continue;
            GameLabEngine.Scenario sc = GameLabEngine.scenarioById(e.sourceId);
            if (sc == null || sc.focus == null) continue;
            int[] counts = out.get(sc.focus);
            if (counts == null) { counts = new int[]{0, 0}; out.put(sc.focus, counts); }
            counts[1]++;
            if (e.passed) counts[0]++;
        }
        return out;
    }

    /** The phase with the lowest assessed pass rate, among phases with at least one assessed run. Ties go to the phase with the most runs, then to phase order. Null when nothing is assessed yet. */
    static String weakestAssessedPhase(List<LabEntry> entries) {
        Map<String, int[]> byPhase = assessedByPhase(entries);
        String weakest = null;
        double worstRate = Double.MAX_VALUE;
        int mostRuns = -1;
        for (String ph : GameLabEngine.PHASES) {
            int[] counts = byPhase.get(ph);
            if (counts == null || counts[1] == 0) continue;
            double rate = counts[0] / (double) counts[1];
            if (rate < worstRate || (rate == worstRate && counts[1] > mostRuns)) {
                worstRate = rate;
                mostRuns = counts[1];
                weakest = ph;
            }
        }
        return weakest;
    }

    /**
     * One honest progression line for the portfolio and the Simulate tab, e.g. "Assessed streak:
     * 2 in a row (best 3) · Weakest assessed phase: Defend — 1 of 4 passed". Empty when no
     * assessed run is recorded. The weakest phase is named only when some phase has at least two
     * assessed runs — one run is not a trend.
     */
    static String progressionLine(List<LabEntry> entries) {
        return progressionLine(entries, AnalysisConfidence.german());
    }

    /** German-flag progression line; stored phase ids and counts are unchanged. */
    static String progressionLine(List<LabEntry> entries, boolean german) {
        if (entries == null) return "";
        int assessed = 0;
        for (LabEntry e : entries) if (LabEntry.KIND_ASSESSED.equals(e.kind)) assessed++;
        if (assessed == 0) return "";
        int current = assessedStreak(entries);
        int best = bestAssessedStreak(entries);
        StringBuilder sb = new StringBuilder(
                PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_PROG_STREAK));
        if (current == 0) {
            sb.append(PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_PROG_NO_PASS));
        } else {
            sb.append(PracticalPortfolioCopy.fmt(german,
                    current == 1 ? PracticalPortfolioCopy.C_PROG_PASS_ONE
                            : PracticalPortfolioCopy.C_PROG_PASS_MANY, current));
        }
        sb.append(PracticalPortfolioCopy.fmt(german, PracticalPortfolioCopy.C_PROG_BEST, best));
        Map<String, int[]> byPhase = assessedByPhase(entries);
        int mostRuns = 0;
        for (int[] counts : byPhase.values()) if (counts[1] > mostRuns) mostRuns = counts[1];
        String weakest = weakestAssessedPhase(entries);
        if (weakest != null && mostRuns >= 2) {
            int[] counts = byPhase.get(weakest);
            sb.append(PracticalPortfolioCopy.fmt(german, PracticalPortfolioCopy.C_PROG_WEAKEST,
                    PracticalPortfolioCopy.phaseName(weakest, german), counts[0], counts[1]));
        }
        return sb.toString();
    }

    /** "3 Dec 2026 · Assessed: Goal kick against a high press — Passed: the model answers …" */
    static String labLine(LabEntry e) {
        return labLine(e, AnalysisConfidence.german());
    }

    /** German-flag lab line; stored kind, title and detail are unchanged. */
    static String labLine(LabEntry e, boolean german) {
        StringBuilder out = new StringBuilder();
        out.append(dateText(e.at, german));
        out.append(" · ");
        if (LabEntry.KIND_DRILL.equals(e.kind)) out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_KIND_DRILL));
        else if (LabEntry.KIND_QUIZ.equals(e.kind)) out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_KIND_QUIZ));
        else if (LabEntry.KIND_DECISION.equals(e.kind)) out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_KIND_DECISION));
        else if (LabEntry.KIND_ASSESSED.equals(e.kind)) out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_KIND_ASSESSED));
        else if (LabEntry.KIND_SELF_MARK.equals(e.kind)) out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_KIND_SELF_MARK));
        out.append(e.title);
        if (!e.detail.isEmpty()) out.append(" — ").append(e.detail);
        return out.toString();
    }
    final List<RubricExercise> rubricExercises = new ArrayList<>();

    /** How many scored feedback-loop exercises are stored. */
    int scoredExerciseCount() {
        return rubricExercises.size();
    }

    /**
     * Session debriefs, newest last (feedback loop, Lane E, 3 Dec 2026). Stored additively
     * under the same {@code portfolio.v1} key; a portfolio written before debriefs existed
     * simply has an empty list. Debriefs are a separate record from the self-audit above:
     * debrief means come from recorded rubric scores (0-10, observation / interpretation /
     * falsification / principle), never from the coach's own 0-5 audit ratings.
     */
    final List<SessionDebrief> debriefs = new ArrayList<>();
    /** The focus the last scored session produced for the next session; null when none yet. */
    SessionDebrief.NextSessionFocus nextFocus;

    /** The most recent session debrief, or null when no session has been debriefed yet. */
    SessionDebrief latestDebrief() {
        return debriefs.isEmpty() ? null : debriefs.get(debriefs.size() - 1);
    }

    boolean hasDebriefs() {
        return !debriefs.isEmpty();
    }

    boolean isEmpty() {
        return qualifications.isEmpty() && selfAudit.ratedCount() == 0;
    }

    /** Whole days from now until expiry; negative once expired; Integer.MAX_VALUE when it never expires.
     * L4 (K3 class): the day difference is clamped, never cast blindly — a far-future expiry
     * (Long.MAX_VALUE is ~1e11 days out) wrapped negative through the (int) cast
     * and misread a valid qualification as expired. Same clamp as feedback-loop. */
    static int daysUntilExpiry(long expiresAt, long now) {
        if (expiresAt <= 0) return Integer.MAX_VALUE;
        long diff = expiresAt - now;
        long days;
        if (diff >= 0) days = diff / DAY_MS;
        else if (diff == Long.MIN_VALUE) days = Long.MIN_VALUE / DAY_MS;
        else days = -((-diff + DAY_MS - 1) / DAY_MS);
        if (days > Integer.MAX_VALUE) return Integer.MAX_VALUE;
        if (days < Integer.MIN_VALUE) return Integer.MIN_VALUE;
        return (int) days;
    }

    /** "No expiry recorded", "Expired", "Expires in 12 days" or "Expires today". */
    static String expiryText(long expiresAt, long now) {
        return expiryText(expiresAt, now, AnalysisConfidence.german());
    }

    /** German-flag expiry wording; the stored expiry timestamp is unchanged. */
    static String expiryText(long expiresAt, long now, boolean german) {
        if (expiresAt <= 0) {
            return PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_EXPIRY_NONE);
        }
        int days = daysUntilExpiry(expiresAt, now);
        if (days < 0) {
            return PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_EXPIRY_EXPIRED);
        }
        if (days == 0) {
            return PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_EXPIRY_TODAY);
        }
        if (days == 1) {
            return PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_EXPIRY_TOMORROW);
        }
        return PracticalPortfolioCopy.fmt(german, PracticalPortfolioCopy.C_EXPIRY_IN_DAYS, days);
    }

    static boolean needsAttention(long expiresAt, long now) {
        if (expiresAt <= 0) return false;
        return daysUntilExpiry(expiresAt, now) <= EXPIRY_WARNING_DAYS;
    }

    /** How many recorded qualifications are expired or inside the warning window. */
    int needingAttention(long now) {
        int n = 0;
        for (Qualification q : qualifications) if (needsAttention(q.expiresAt, now)) n++;
        return n;
    }

    /**
     * One quiet line for the Profile admin drawer badge: "" when nothing needs attention,
     * otherwise "1 qualification needs attention" / "N qualifications need attention".
     * Renewal stays the coach's call, never the app's.
     */
    String attentionLine(long now) {
        return attentionLine(now, AnalysisConfidence.german());
    }

    /** German-flag attention line; stored qualifications are unchanged. */
    String attentionLine(long now, boolean german) {
        int n = needingAttention(now);
        if (n == 0) return "";
        return n == 1
                ? PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_ATTENTION_ONE)
                : PracticalPortfolioCopy.fmt(german, PracticalPortfolioCopy.C_ATTENTION_MANY, n);
    }

    /**
     * Qualifications ordered for display: expired first, then soonest expiry, then no expiry
     * recorded last. Ordering only — nothing is hidden, removed or re-judged.
     */
    List<Qualification> sortedByExpiry(long now) {
        List<Qualification> out = new ArrayList<>(qualifications);
        out.sort((x, y) -> Integer.compare(daysUntilExpiry(x.expiresAt, now), daysUntilExpiry(y.expiresAt, now)));
        return out;
    }

    /** J14: an out-of-range stored date converts to "date not recorded" instead of
     * rendering a nonsense year — Instant.ofEpochMilli does NOT throw for
     * Long.MAX_VALUE, it formats as "17 Aug +292278994" (same finding as the
     * match-game-lab dateText fix, 4 Dec 2026). A year past 2100 is corrupt
     * stored data, not a date. */
    static String dateText(long at) {
        return dateText(at, AnalysisConfidence.german());
    }

    /** German-flag date text; the stored timestamp is unchanged. */
    static String dateText(long at, boolean german) {
        String missing = MatchLabReportCopy.copy(german, MatchLabReportCopy.C_DATE_NOT_RECORDED);
        if (at <= 0) return missing;
        try {
            java.time.LocalDate d = java.time.Instant.ofEpochMilli(at)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            // J14: Long.MAX_VALUE milliseconds is INSIDE Instant's range (it formats as
            // "17 Aug +292278994"), so the try/catch above cannot catch it — a year no coach
            // could have recorded is corrupt stored data, not a date.
            if (d.getYear() > 2100) return missing;
            return d.format(java.time.format.DateTimeFormatter.ofPattern(
                    german ? "d. MMM yyyy" : "d MMM yyyy", german ? Locale.GERMAN : Locale.UK));
        } catch (RuntimeException e) {
            // J14: a stored timestamp outside Instant's supported range throws
            // DateTimeException; the date is unreadable, not a reason to crash the render.
            return missing;
        }
    }

    /** One line per qualification: what it is, who awarded it, when, and what happens at expiry. */
    static String line(Qualification q, long now) {
        return line(q, now, AnalysisConfidence.german());
    }

    /** German-flag qualification line; stored name, body and timestamps are unchanged. */
    static String line(Qualification q, long now, boolean german) {
        StringBuilder out = new StringBuilder();
        out.append(q.name.isEmpty()
                ? PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_QUAL_UNTITLED)
                : q.name);
        if (!q.awardingBody.isEmpty()) out.append(" \u00b7 ").append(q.awardingBody);
        out.append(PracticalPortfolioCopy.fmt(german, PracticalPortfolioCopy.C_QUAL_EARNED,
                dateText(q.earnedAt, german)));
        out.append(" \u00b7 ").append(expiryText(q.expiresAt, now, german));
        return out.toString();
    }

    /** The honest caption shown wherever the portfolio is summarised. */
    static String disclaimer() {
        return disclaimer(AnalysisConfidence.german());
    }

    /** German-flag disclaimer; the no-verification meaning is unchanged. */
    static String disclaimer(boolean german) {
        return PracticalPortfolioCopy.copy(german, PracticalPortfolioCopy.C_DISCLAIMER);
    }
}
