package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * R12/R15 acceptance gate: every intelligent finding names its inputs, rule or
 * model ID, evidence label and sample size, and carries no win probability.
 * Wraps the existing {@link Finding}; a measured finding on a thin sample is
 * relabelled THIN rather than presented as solid, and assumed findings may
 * not borrow a match count they do not have.
 */
public final class AnalysisFindingGate {

    /** {@code inputs} e.g. "your tags", "StatsBomb events", "IDSSE tracking", "written model". */
    public record Envelope(Finding finding, String inputs, int sampleSize) {}

    public record Verdict(boolean showable, EvidenceLabel labelToShow, List<String> problems,
                          String caption) {}

    private AnalysisFindingGate() {}

    public static Verdict check(Envelope e) {
        List<String> problems = new ArrayList<>();
        if (e == null || e.finding() == null) {
            return new Verdict(false, EvidenceLabel.ASSUMED,
                    List.of("No finding"), "Nothing to show");
        }
        Finding f = e.finding();
        if (f.ruleId().isBlank()) problems.add("Missing rule/model ID");
        if (e.inputs() == null || e.inputs().isBlank()) problems.add("Inputs not named");
        if (e.sampleSize() < 0) problems.add("Sample size is negative");
        if (f.count() > e.sampleSize() && f.label() != EvidenceLabel.ASSUMED) {
            problems.add("Count exceeds sample size");
        }
        if (f.label() == EvidenceLabel.ASSUMED && (f.count() > 0 || e.sampleSize() > 0)) {
            problems.add("Assumed finding must not claim match counts");
        }
        if ((f.label() == EvidenceLabel.MEASURED || f.label() == EvidenceLabel.THIN)
                && e.sampleSize() == 0) {
            problems.add("Measured finding with no sample");
        }

        EvidenceLabel shown = f.label();
        if (shown == EvidenceLabel.MEASURED && f.count() < Finding.THIN_BELOW_COUNT) {
            shown = EvidenceLabel.THIN;
        }
        String caption = f.ruleId() + " · " + f.count() + " of " + e.sampleSize()
                + " · " + shown.display() + " · inputs: "
                + (e.inputs() == null ? "not named" : e.inputs());
        return new Verdict(problems.isEmpty(), shown, List.copyOf(problems), caption);
    }
}
