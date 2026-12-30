package com.pitchcraft.coach;

/**
 * Guided interpretation for advanced models — no naked tools. Flow:
 * guided cue (<=6 words) -> owner commits a band call -> model reveals
 * with honesty badge -> feedback. Commit-before-reveal enforced in code;
 * scaffold fades FULL -> CUE_ONLY -> NONE on evidenced reads. Text
 * budget: headline + labels + numbers, enforced here. Pure Java.
 */
public final class GuidedModelRead {
    public enum Scaffold { FULL, CUE_ONLY, NONE }
    public enum Band { LOW, MID, HIGH }

    public static final int MAX_CUE_WORDS = 6;

    private final String cue;
    private final double modelValue;
    private final String badge;      // honesty label, mandatory
    private Band committed;
    private boolean revealed;

    public GuidedModelRead(String cue, double modelValue, String badge) {
        if (cue == null || cue.trim().isEmpty()
                || cue.trim().split("\\s+").length > MAX_CUE_WORDS)
            throw new IllegalArgumentException("cue <=6 words");
        if (badge == null || badge.trim().isEmpty())
            throw new IllegalArgumentException("honesty badge required");
        this.cue = cue.trim(); this.modelValue = modelValue;
        this.badge = badge.trim();
    }

    public static Scaffold scaffoldFor(int evidencedReads) {
        if (evidencedReads >= 8) return Scaffold.NONE;
        if (evidencedReads >= 3) return Scaffold.CUE_ONLY;
        return Scaffold.FULL;
    }

    public String cue(Scaffold s) {
        return s == Scaffold.NONE ? "" : cue;
    }

    public void commit(Band band) {
        if (band == null) throw new IllegalArgumentException("band");
        if (revealed) throw new IllegalStateException("already revealed");
        committed = band;
    }

    /** Band thresholds supplied by caller per model; reveal needs commit. */
    public Band reveal(double lowMax, double midMax) {
        if (committed == null)
            throw new IllegalStateException("commit before reveal");
        revealed = true;
        return modelValue <= lowMax ? Band.LOW
                : modelValue <= midMax ? Band.MID : Band.HIGH;
    }

    public boolean correct(double lowMax, double midMax) {
        if (!revealed) throw new IllegalStateException("not revealed");
        return committed == revealBand(lowMax, midMax);
    }

    private Band revealBand(double lowMax, double midMax) {
        return modelValue <= lowMax ? Band.LOW
                : modelValue <= midMax ? Band.MID : Band.HIGH;
    }

    /** One line: "+0.42 · n=87 · assumed grid" — number + badge only. */
    public String revealLine() {
        if (!revealed) throw new IllegalStateException("not revealed");
        return String.format(java.util.Locale.US, "%+.2f · %s",
                modelValue, badge);
    }
}
