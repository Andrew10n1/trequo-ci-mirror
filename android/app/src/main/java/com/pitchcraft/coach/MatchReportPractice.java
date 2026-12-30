package com.pitchcraft.coach;

/**
 * Practice built from a data read, not more information about it. The match
 * data card used to end in questions — "what happened in that quiet spell?",
 * "are you logging both sides the same way?" — with nowhere to take them.
 * Every read now earns one thing the coach does, and the doing is what lands
 * in the portfolio, not the reading.
 *
 * <p>Pure logic over a {@link MatchDataReport.Read} — no Android imports, no
 * network, no footage. The mapping is deliberately small and honest:
 * <ul>
 *   <li>a swing in the bands is a logging drill: go and log the quiet spell;</li>
 *   <li>events with no minute are a logging drill: put minutes on the log;</li>
 *   <li>a thin log is a logging drill: keep logging until the picture steadies;</li>
 *   <li>an asymmetry in types, or a cluster in one third, is a decision to
 *       defend: is that the game, or the way you logged / watched it? The
 *       app does not answer that — the coach does, and the check is whether
 *       they can say so from the log;</li>
 *   <li>an empty log earns nothing: there is no read to act on, and the
 *       screen already points at logging the first event.</li>
 * </ul>
 * Recording is deliberately not done here: the screen writes a
 * {@link PracticalPortfolio.LabEntry} when the coach marks the task done, so
 * nothing is counted that the coach did not actually do.
 */
final class MatchReportPractice {

    /** One thing to do, with a check the coach can answer themselves. */
    static final class Task {
        final String title;
        /** Concrete instruction: what to do, where, and how much. */
        final String instruction;
        /** The checkable outcome: how the coach knows whether it worked. */
        final String check;
        /** The portfolio kind it records as (a {@link PracticalPortfolio.LabEntry} kind). */
        final String labKind;

        Task(String title, String instruction, String check, String labKind) {
            this.title = title == null ? "" : title;
            this.instruction = instruction == null ? "" : instruction;
            this.check = check == null ? "" : check;
            this.labKind = labKind == null ? "" : labKind;
        }
    }

    /** The task a read earns, or null when the read has nothing to do. */
    static Task taskFor(MatchDataReport.Read read) {
        return taskFor(read, false);
    }

    /**
     * German-flag form (27 Dec 2026): display copy resolves from
     * MatchLabDeskCopy; read keys and lab kinds stay canonical, and
     * the screen records the English task's title/check so stored
     * portfolio text is unchanged. CHECKED_PERSONAL_USE, du-form.
     */
    static Task taskFor(MatchDataReport.Read read, boolean german) {
        if (read == null) return null;
        switch (read.key) {
            case "band-swing": {
                String label = read.band >= 0 && read.band < MatchDataReport.BANDS
                        ? MatchDataReport.BAND_LABELS[0][read.band]
                        : MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_BAND_FALLBACK);
                return new Task(
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_BAND_TITLE),
                        MatchLabDeskCopy.fmt(german, read.count == 1
                                        ? MatchLabDeskCopy.C_TASK_BAND_INSTRUCTION_ONE
                                        : MatchLabDeskCopy.C_TASK_BAND_INSTRUCTION_MANY,
                                label, read.count),
                        MatchLabDeskCopy.fmt(german, MatchLabDeskCopy.C_TASK_BAND_CHECK, label),
                        PracticalPortfolio.LabEntry.KIND_DRILL);
            }
            case "no-minute":
                return new Task(
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_NO_MINUTE_TITLE),
                        MatchLabDeskCopy.fmt(german, read.count == 1
                                        ? MatchLabDeskCopy.C_TASK_NO_MINUTE_ONE
                                        : MatchLabDeskCopy.C_TASK_NO_MINUTE_MANY,
                                read.count),
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_NO_MINUTE_CHECK),
                        PracticalPortfolio.LabEntry.KIND_DRILL);
            case "type-asymmetry":
                return new Task(
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_ASYMMETRY_TITLE),
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_ASYMMETRY_INSTRUCTION),
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_ASYMMETRY_CHECK),
                        PracticalPortfolio.LabEntry.KIND_DECISION);
            case "zone-cluster":
                return new Task(
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_CLUSTER_TITLE),
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_CLUSTER_INSTRUCTION),
                        MatchLabDeskCopy.copy(german, MatchLabDeskCopy.C_TASK_CLUSTER_CHECK),
                        PracticalPortfolio.LabEntry.KIND_DECISION);
            case "thin-log":
                return new Task(
                        MatchLabDeskCopy.fmt(german, MatchDataReport.STEADY_LOG == 1
                                        ? MatchLabDeskCopy.C_TASK_THIN_TITLE_ONE
                                        : MatchLabDeskCopy.C_TASK_THIN_TITLE_MANY,
                                MatchDataReport.STEADY_LOG),
                        MatchLabDeskCopy.fmt(german, read.count == 1
                                        ? MatchLabDeskCopy.C_TASK_THIN_INSTRUCTION_ONE
                                        : MatchLabDeskCopy.C_TASK_THIN_INSTRUCTION_MANY,
                                read.count, MatchDataReport.STEADY_LOG),
                        MatchLabDeskCopy.fmt(german, MatchDataReport.STEADY_LOG == 1
                                        ? MatchLabDeskCopy.C_TASK_THIN_CHECK_ONE
                                        : MatchLabDeskCopy.C_TASK_THIN_CHECK_MANY,
                                MatchDataReport.STEADY_LOG),
                        PracticalPortfolio.LabEntry.KIND_DRILL);
            default:
                // "empty-log" and anything unknown: nothing to do.
                return null;
        }
    }
}
