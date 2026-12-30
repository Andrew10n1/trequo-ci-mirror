package com.pitchcraft.coach.hub;

/**
 * How much a statement in the analysis hub may be trusted, shown on every finding.
 * MEASURED: from a licensed or open event/tracking source for that exact match.
 * THIN: measured, but the sample is too small to lean on.
 * YOUR_TAGS: from the user's own tags. Never presented as measured data.
 * ASSUMED: from the written model alone, with no match evidence.
 */
public enum EvidenceLabel {
    MEASURED("measured"),
    THIN("thin"),
    YOUR_TAGS("your tags"),
    ASSUMED("assumed");

    private final String display;

    EvidenceLabel(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
