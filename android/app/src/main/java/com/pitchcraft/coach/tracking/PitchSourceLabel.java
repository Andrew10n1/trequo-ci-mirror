package com.pitchcraft.coach.tracking;

/**
 * R17/R18: one pitch view, two honestly labelled sources. Measured tracking
 * (Path A) and detected tracking from footage the owner has rights to analyse
 * (Path B) feed the same screen, but detected output is never shown without
 * its confidence and a rights attestation, and never relabelled as measured.
 */
public final class PitchSourceLabel {

    /**
     * Lane C: DEMO / IMPORTED_TRACKING / UNKNOWN_CLIP exist so a clip
     * is never labelled MEASURED_TRACKING by default. MEASURED is
     * reserved for named stadium/sample tracking feeds (IDSSE/TRACAB,
     * Metrica sample); SkillCorner-style broadcast CV estimation and
     * user files are IMPORTED_TRACKING (provenance as stated, not
     * verified measured); synthetic clips are DEMO.
     */
    public enum Source {
        MEASURED_TRACKING, DETECTED, EVENT_DATA, YOUR_TAGS,
        DEMO, IMPORTED_TRACKING, UNKNOWN_CLIP,
        DEMO_SYNTHETIC, IMPORTED_UNKNOWN
    }

    /**
     * Classify a clip's free-text producer source. Order matters:
     * synthetic/demo and detected claims win over feed names, and an
     * unrecognised source is UNKNOWN_CLIP, never measured.
     */
    public static Source classifyClipSource(String sourceText) {
        if (sourceText == null || sourceText.isBlank()) {
            return Source.UNKNOWN_CLIP;
        }
        String lower = sourceText.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("synthetic") || lower.contains("demo")) {
            return Source.DEMO;
        }
        if (lower.contains("detected") || lower.contains("detection")) {
            return Source.DETECTED;
        }
        if (lower.contains("user-imported")
                || lower.contains("imported tracking")
                || lower.contains("skillcorner")
                || lower.contains("skill corner")) {
            return Source.IMPORTED_TRACKING;
        }
        if (lower.contains("idsse") || lower.contains("tracab")
                || lower.contains("dfl") || lower.contains("metrica")) {
            return Source.MEASURED_TRACKING;
        }
        return Source.UNKNOWN_CLIP;
    }

    /** {@code confidence} 0..1 for DETECTED, ignored otherwise; NaN means unknown. */
    public record Feed(Source source, String sourceName, double confidence,
                       boolean footageRightsAttested, String attribution) {}

    public record Decision(boolean showable, String label, String reason) {}

    /** Provenance kind -> source label (moved from TrackingClipScreen,
     *  which crossed the god-file ceiling when narrative beats landed). */
    public static Source sourceFor(TrackingProvenance.Kind kind) {
        switch (kind) {
            case MEASURED_FEED:
                return Source.MEASURED_TRACKING;
            case DETECTED_FROM_VIDEO:
                return Source.DETECTED;
            case DEMO_SYNTHETIC:
                return Source.DEMO_SYNTHETIC;
            case IMPORTED_UNKNOWN:
            default:
                return Source.IMPORTED_UNKNOWN;
        }
    }

    private PitchSourceLabel() {}

    public static Decision decide(Feed feed) {
        if (feed == null || feed.source() == null) {
            return new Decision(false, "No pitch data", "No source recorded");
        }
        String name = feed.sourceName() == null || feed.sourceName().isBlank()
                ? "unnamed source" : feed.sourceName().trim();
        boolean attributionMissing = feed.attribution() == null || feed.attribution().isBlank();
        switch (feed.source()) {
            case MEASURED_TRACKING, EVENT_DATA -> {
                if (attributionMissing) {
                    return new Decision(false, "Not shown",
                            "Licence attribution missing for " + name);
                }
                String kind = feed.source() == Source.MEASURED_TRACKING ? "Measured tracking" : "Event data";
                return new Decision(true, kind + " · " + name + " · " + feed.attribution().trim(), "");
            }
            case DETECTED -> {
                if (!feed.footageRightsAttested()) {
                    return new Decision(false, "Not shown",
                            "Detection only runs on footage the owner has rights to analyse");
                }
                if (!Double.isFinite(feed.confidence())
                        || feed.confidence() < 0.0 || feed.confidence() > 1.0) {
                    return new Decision(false, "Not shown",
                            "Detected tracking must carry a confidence between 0 and 1");
                }
                int pct = (int) Math.round(feed.confidence() * 100.0);
                return new Decision(true,
                        "Detected (not measured) · " + name + " · confidence " + pct + "%", "");
            }
            case DEMO -> {
                return new Decision(true,
                        "Demo tracking (synthetic, not a real match) · "
                                + name, "");
            }
            case IMPORTED_TRACKING -> {
                String suffix = attributionMissing ? ""
                        : " · " + feed.attribution().trim();
                return new Decision(true,
                        "Imported tracking (provenance as stated in "
                                + "file, not verified measured) · " + name
                                + suffix, "");
            }
            case UNKNOWN_CLIP -> {
                return new Decision(true,
                        "Tracking clip (source not verified as "
                                + "measured) · " + name, "");
            }
            case DEMO_SYNTHETIC -> {
                return new Decision(true,
                        "Demo data (synthetic, not a real match) · " + name, "");
            }
            case IMPORTED_UNKNOWN -> {
                return new Decision(true,
                        "Imported file (producer unknown) · " + name, "");
            }
            case YOUR_TAGS -> {
                return new Decision(true, "Your tags · " + name, "");
            }
        }
        return new Decision(false, "Not shown", "Unknown source");
    }
}
