package com.pitchcraft.coach;

import java.util.List;

/**
 * The lab report (audit fix #26): the same sections the web lab's report mode compiles
 * ({@code js/lab.js} — live data, clips, guided answers, recorded practice), as plain text
 * the coach can share. The web lab exports a PDF; on Android this shares the same compiled
 * text, and the share sheet says so — the app never claims a PDF it does not build.
 *
 * Pure logic: everything in is already on the device, everything out is a string. Nothing
 * here grades, finds causes or prescribes — a clip's self-mark is the coach's own count,
 * and a lab entry is work the coach recorded doing.
 */
final class MatchLabReport {

    private MatchLabReport() {
    }

    /**
     * The full report text. Null inputs read as empty — a report over nothing is still a
     * report, it just says what is missing.
     */
    static String build(MatchDataReport report, List<MatchClipStore.Clip> clips,
                        List<PracticalPortfolio.LabEntry> labEntries) {
        return build(report, clips, labEntries, AnalysisConfidence.german());
    }

    /** German-flag form; stored phase/event ids, routine values, labels and answers stay raw. */
    static String build(MatchDataReport report, List<MatchClipStore.Clip> clips,
                        List<PracticalPortfolio.LabEntry> labEntries, boolean german) {
        StringBuilder out = new StringBuilder();
        out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_TITLE)).append("\n");
        out.append("================\n\n");

        out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_LIVE_DATA)).append("\n");
        out.append("---------\n");
        if (report == null || report.n == 0) {
            out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_LIVE_EMPTY)).append("\n");
        } else {
            out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_LIVE_COUNTS,
                    report.n, report.usTotal, report.themTotal)).append("\n");
            for (int band = 0; band < MatchDataReport.BANDS; band++) {
                String line = report.bandLine(band, german);
                if (line != null) out.append(line).append("\n");
            }
            if (!report.caution(german).isEmpty()) out.append(report.caution(german)).append("\n");
            for (String read : report.reads(german)) out.append(read).append("\n");
        }
        out.append("\n");

        out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_CLIPS)).append("\n");
        out.append("-----\n");
        if (clips == null || clips.isEmpty()) {
            out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_CLIPS_EMPTY)).append("\n");
        } else {
            for (MatchClipStore.Clip c : clips) {
                out.append("\u00b7 ").append(MatchClipStore.line(c, german));
                String phase = MatchClipStore.validPhase(c.phase);
                if (!phase.isEmpty()) out.append(" \u00b7 ").append(phase);
                if (!c.eventId.isEmpty()) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_CLIP_EVENT, c.eventId));
                if (c.startMs > 0) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_CLIP_IN, c.startMs / 1000));
                if (c.endMs > c.startMs) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_CLIP_OUT, c.endMs / 1000));
                out.append("\n");
                if (!c.guidedAnswer.isEmpty()) {
                    out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_GUIDED, ClipGuided.guidedQuestion(c.phase, german))).append("\n");
                    out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ANSWER, c.guidedAnswer)).append("\n");
                }
                if (c.selfMark >= 0) {
                    out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_SELF_MARK, c.selfMark)).append("\n");
                }
                if (!c.routineDelivery.isEmpty()) {
                    out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ROUTINE, c.routineDelivery));
                    if (!c.routineTarget.isEmpty()) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ROUTINE_TARGET, c.routineTarget));
                    if (!c.routineLogic.isEmpty()) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ROUTINE_LOGIC, c.routineLogic));
                    out.append("\n");
                }
                if (!c.routineVerdict.isEmpty()) {
                    out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ROUTINE_VERDICT, c.routineVerdict));
                    if (!c.routineReason.isEmpty()) out.append(MatchLabReportCopy.fmt(german, MatchLabReportCopy.C_ROUTINE_REASON, c.routineReason));
                    out.append("\n");
                }
            }
        }
        out.append("\n");

        out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_PRACTICE)).append("\n");
        out.append("-----------------\n");
        if (labEntries == null || labEntries.isEmpty()) {
            out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_PRACTICE_EMPTY)).append("\n");
        } else {
            for (PracticalPortfolio.LabEntry e : labEntries) {
                out.append("\u00b7 ").append(PracticalPortfolio.labLine(e, german)).append("\n");
            }
        }
        out.append("\n");
        out.append(MatchLabReportCopy.copy(german, MatchLabReportCopy.C_CLOSING)).append("\n");
        return out.toString();
    }
}
