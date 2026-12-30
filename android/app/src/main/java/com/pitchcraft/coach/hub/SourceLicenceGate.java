package com.pitchcraft.coach.hub;

import java.util.List;
import java.util.Objects;

/**
 * R2/R20 licence gate: no source or candidate tool is used before its licence
 * is recorded, and model weights / footage rights are separate gates from code.
 * Register entries below transcribe docs/match-analysis-requirements.md R20 and
 * docs/data-sources-register.md (checked 16 Dec 2026); they grant nothing new.
 */
public final class SourceLicenceGate {

    public enum Status { CONFIRMED, UNCONFIRMED, LINK_ONLY }

    public record Entry(String id, String name, String licence, String attribution,
                        Status status, boolean weightsOrFootageTermsOpen) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            licence = licence == null ? "" : licence.trim();
            attribution = attribution == null ? "" : attribution.trim();
            Objects.requireNonNull(status, "status");
        }
    }

    public record Decision(boolean allowed, String reason) {}

    private SourceLicenceGate() {}

    /** R20 candidates exactly as recorded; socceraction and weights stay blocked. */
    public static final List<Entry> CANDIDATES_R20 = List.of(
            new Entry("trac", "Trac", "MIT", "Trac (MIT)", Status.CONFIRMED, false),
            new Entry("soccerviewer", "soccerviewer", "MIT", "soccerviewer (MIT)", Status.CONFIRMED, false),
            new Entry("laurie-on-tracking", "LaurieOnTracking", "MIT", "LaurieOnTracking (MIT)", Status.CONFIRMED, false),
            new Entry("socceraction", "socceraction", "", "", Status.UNCONFIRMED, false),
            new Entry("mplsoccer", "mplsoccer", "MIT", "mplsoccer (MIT)", Status.CONFIRMED, false),
            new Entry("kloppy", "kloppy", "BSD-3-Clause", "kloppy (BSD-3-Clause)", Status.CONFIRMED, false),
            new Entry("rf-detr", "RF-DETR", "Apache-2.0 (code)", "RF-DETR (Apache-2.0)", Status.CONFIRMED, true),
            new Entry("bytetrack", "ByteTrack", "MIT (code)", "ByteTrack (MIT)", Status.CONFIRMED, true),
            new Entry("pitch-replay", "pitch-replay", "MIT (at recorded SHA)", "pitch-replay (MIT)", Status.CONFIRMED, true));

    /** May code/data from this entry be integrated or ingested at all? */
    public static Decision mayUse(Entry entry) {
        if (entry == null) return new Decision(false, "No source entry recorded");
        if (entry.status() == Status.LINK_ONLY) {
            return new Decision(false, entry.name() + " is link-only until its terms are checked and recorded");
        }
        if (entry.status() != Status.CONFIRMED || entry.licence().isEmpty()) {
            return new Decision(false, "Licence not confirmed for " + entry.name() + " — check it before any use");
        }
        if (entry.attribution().isEmpty()) {
            return new Decision(false, "Attribution not recorded for " + entry.name());
        }
        return new Decision(true, entry.licence() + " — show attribution: " + entry.attribution());
    }

    /**
     * May pretrained weights or footage be used? Separate from code licence:
     * open weights/footage terms block this even when {@link #mayUse} allows code.
     * {@code footageRightsAttested} must come from the owner for the exact footage.
     */
    public static Decision mayUseWeightsOrFootage(Entry entry, boolean footageRightsAttested) {
        Decision base = mayUse(entry);
        if (!base.allowed()) return base;
        if (entry.weightsOrFootageTermsOpen()) {
            return new Decision(false, "Weights/footage terms for " + entry.name()
                    + " are an open item — code licence does not cover them");
        }
        if (!footageRightsAttested) {
            return new Decision(false, "No attested right to analyse this footage");
        }
        return new Decision(true, "Weights/footage terms recorded and footage rights attested");
    }

    /** Attribution line every surface showing this source's data must carry (R2). */
    public static String attributionLine(Entry entry) {
        Decision d = mayUse(entry);
        return d.allowed() ? entry.attribution() + " · " + entry.licence()
                : "Source not cleared: " + d.reason();
    }
}
