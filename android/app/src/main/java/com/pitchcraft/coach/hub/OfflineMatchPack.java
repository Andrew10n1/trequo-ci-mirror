package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * R9: once downloaded, a match works offline — judged from a manifest of what
 * is actually stored locally, not from what was requested. An official embed
 * or external link is never offline content, so video is reported separately
 * and never makes a pack "complete" on its own.
 */
public final class OfflineMatchPack {

    public enum Part { EVENTS, TRACKING, NOTES_AND_TAGS, SOURCE_ATTRIBUTION }

    /** Byte sizes of locally stored parts; 0 or negative means absent. */
    public record Manifest(String matchId, long eventsBytes, long trackingBytes,
                           long notesAndTagsBytes, boolean attributionStored,
                           boolean officialVideoLinkOnly) {}

    public record Readiness(boolean worksOffline, List<Part> present, List<Part> missing,
                            String message) {}

    private OfflineMatchPack() {}

    public static Readiness check(Manifest m) {
        if (m == null || m.matchId() == null || m.matchId().isBlank()) {
            return new Readiness(false, List.of(), List.of(Part.values()),
                    "No downloaded match pack recorded");
        }
        List<Part> present = new ArrayList<>();
        List<Part> missing = new ArrayList<>();
        add(present, missing, Part.EVENTS, m.eventsBytes() > 0);
        add(present, missing, Part.TRACKING, m.trackingBytes() > 0);
        add(present, missing, Part.NOTES_AND_TAGS, m.notesAndTagsBytes() > 0);
        add(present, missing, Part.SOURCE_ATTRIBUTION, m.attributionStored());

        boolean hasPlayableData = present.contains(Part.EVENTS) || present.contains(Part.TRACKING)
                || present.contains(Part.NOTES_AND_TAGS);
        // Attribution must travel with downloaded data (R2), so data without it is not ready to show.
        boolean works = hasPlayableData && present.contains(Part.SOURCE_ATTRIBUTION);
        String message;
        if (works) {
            message = "Downloaded — pitch tools and notes work offline"
                    + (m.officialVideoLinkOnly() ? "; official video still needs a connection" : "");
        } else if (!hasPlayableData) {
            message = "Nothing downloaded for this match yet"
                    + (m.officialVideoLinkOnly() ? " — only an official video link, which needs a connection" : "");
        } else {
            message = "Downloaded data is missing its source attribution — do not show it until restored";
        }
        return new Readiness(works, List.copyOf(present), List.copyOf(missing), message);
    }

    private static void add(List<Part> present, List<Part> missing, Part part, boolean ok) {
        (ok ? present : missing).add(part);
    }
}
