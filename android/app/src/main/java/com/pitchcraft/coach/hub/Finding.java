package com.pitchcraft.coach.hub;

import java.util.List;
import java.util.Objects;

/**
 * One thing a detector noticed, with the rule that noticed it and the evidence label it carries.
 * A finding counts occurrences. It does not predict results and does not judge the model.
 */
public record Finding(String ruleId, String title, String detail, int count, List<Double> seconds,
                      EvidenceLabel label) {

    /** Fewer occurrences than this is "thin": too few to lean on. */
    public static final int THIN_BELOW_COUNT = 5;

    /** Sample-size label: "thin" under 5 occurrences, otherwise "enough". Derived from count, so it cannot drift. */
    public enum SampleSize {
        THIN("thin"),
        ENOUGH("enough");

        private final String display;

        SampleSize(String display) {
            this.display = display;
        }

        public String display() {
            return display;
        }
    }

    public SampleSize sampleSize() {
        return count < THIN_BELOW_COUNT ? SampleSize.THIN : SampleSize.ENOUGH;
    }

    public Finding {
        Objects.requireNonNull(ruleId, "ruleId");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(seconds, "seconds");
        Objects.requireNonNull(label, "label");
        if (count < 0) {
            throw new IllegalArgumentException("count must be zero or more");
        }
        seconds = List.copyOf(seconds);
    }
}
