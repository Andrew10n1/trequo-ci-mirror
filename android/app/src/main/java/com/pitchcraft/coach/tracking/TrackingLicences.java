package com.pitchcraft.coach.tracking;

/**
 * Licence + attribution strings for every tracking source.
 *
 * The app shows the attribution wherever imported tracking data appears,
 * and the snapshot label wherever the data is presented. These strings are
 * the single source of truth — the UI must not hard-code its own copies.
 *
 * Licence facts (verified live 5 Dec 2026; see the tracking lane NOTES.md):
 * - SkillCorner: MIT licence file in the repo; credit requested.
 * - Metrica: NO explicit data licence in the repo; README asks for
 *   acknowledgement of Metrica Sports. Anonymised teams/players.
 * - IDSSE: CC BY 4.0; credit the DFL and cite Bassek et al. (2025).
 * - StatsBomb (the app's event-data neighbour, not a tracking source):
 *   NO CC licence — it is the StatsBomb Public Data User Agreement
 *   (verified live from LICENSE.pdf 5 Dec 2026; GitHub reads
 *   NOASSERTION). Repo now github.com/hudl/open-data. Earlier Trequo
 *   docs said CC BY 4.0, then CC BY-NC-SA 4.0 — both wrong.
 */
public final class TrackingLicences {

    public static final class LicenceInfo {
        public final TrackingSource source;
        public final String licenceShort;
        /** Short attribution line for the viewer footer. */
        public final String attribution;
        /** Longer note for the data-source detail screen. */
        public final String usageNote;

        public LicenceInfo(TrackingSource source, String licenceShort,
                           String attribution, String usageNote) {
            this.source = source;
            this.licenceShort = licenceShort;
            this.attribution = attribution;
            this.usageNote = usageNote;
        }
    }

    public static final LicenceInfo SKILLCORNER = new LicenceInfo(
            TrackingSource.SKILLCORNER,
            "MIT",
            "Tracking data: SkillCorner Open Data (MIT licence)",
            "Broadcast tracking estimated by computer vision from "
                    + "broadcast video (~97% player-identity accuracy per SkillCorner). "
                    + "Credit SkillCorner in anything published from the data.");

    public static final LicenceInfo METRICA_CSV = new LicenceInfo(
            TrackingSource.METRICA_CSV,
            "No explicit licence — acknowledgement requested",
            "Sample data: Metrica Sports",
            "No explicit data licence in the repository; the README "
                    + "asks that anything public acknowledges Metrica Sports as the "
                    + "source. Teams and players are anonymised. Sample/research use only.");

    public static final LicenceInfo METRICA_EPTS = new LicenceInfo(
            TrackingSource.METRICA_EPTS,
            METRICA_CSV.licenceShort,
            METRICA_CSV.attribution,
            METRICA_CSV.usageNote);

    public static final LicenceInfo IDSSE = new LicenceInfo(
            TrackingSource.IDSSE,
            "CC BY 4.0",
            "Data: DFL (Deutsche Fußball Liga) — Bassek et al. (2025), "
                    + "Scientific Data 12:195 (CC BY 4.0)",
            "Synchronised TRACAB tracking + DFL event data, provided "
                    + "with DFL authorisation under CC BY 4.0. Give appropriate credit "
                    + "by naming the Deutsche Fußball Liga (DFL) and citing "
                    + "https://doi.org/10.1038/s41597-025-04505-y.");

    public static final LicenceInfo BROADCAST_CV = new LicenceInfo(
            TrackingSource.BROADCAST_CV,
            "Personal use; footage rights stay with the owner",
            "Broadcast CV estimate (Trequo pipeline) - not GPS or measured tracking",
            "Positions detected from broadcast video by computer vision "
                    + "with a hand-calibrated pitch homography. Single camera: "
                    + "identities can switch under occlusion and speed/distance "
                    + "are approximate. Personal use on footage the owner has "
                    + "rights to analyse; do not distribute derived tracking.");

    public static final LicenceInfo PITCH_REPLAY = new LicenceInfo(
            TrackingSource.PITCH_REPLAY,
            "MIT (converter); producer's data licence applies",
            "Tracking clip converted with pitch-replay (MIT); data credit belongs "
                    + "to the producer named in the clip source",
            "The converter is MIT licensed (github.com/Sujar-Henry/pitch-replay). "
                    + "The positions belong to whoever produced the clip — a CV pipeline, "
                    + "a synthetic generator or an open feed — so keep the clip's own source "
                    + "line visible and do not credit a feed the file does not name.");

    private TrackingLicences() {
    }

    public static final LicenceInfo DETECTED_FROM_VIDEO = new LicenceInfo(
            TrackingSource.DETECTED_FROM_VIDEO,
            "Estimated by CV; footage + model licence apply",
            "Positions detected from video by Trequo's offline pipeline "
                    + "(estimated, anonymous tracks, no player identities)",
            "Computer-vision estimate from footage the owner lawfully holds "
                    + "for personal, unpublished use. Accuracy is bounded by "
                    + "the detector and homography quality gates recorded in "
                    + "the clip provenance; it is not licensed tracking data. "
                    + "If the detector weights are Ultralytics YOLO they are "
                    + "AGPL-3.0: do not distribute the app or weights, or offer "
                    + "them as a network service, without open-sourcing under "
                    + "AGPL-3.0 or an Ultralytics Enterprise licence. RF-DETR "
                    + "Nano-Large and YOLOX weights are Apache-2.0.");

    public static LicenceInfo forSource(TrackingSource source) {
        switch (source) {
            case SKILLCORNER:
                return SKILLCORNER;
            case METRICA_CSV:
                return METRICA_CSV;
            case METRICA_EPTS:
                return METRICA_EPTS;
            case IDSSE:
                return IDSSE;
            case BROADCAST_CV:
                return BROADCAST_CV;
            case PITCH_REPLAY:
                return PITCH_REPLAY;
            case DETECTED_FROM_VIDEO:
                return DETECTED_FROM_VIDEO;
            default:
                throw new IllegalArgumentException("unknown tracking source: " + source);
        }
    }

    /**
     * Snapshot-age label for a cached match.
     *
     * Example: "Snapshot · A-League Men 2024/25 · cached 5 Dec 2026".
     * {@code fetchedDateIso} / {@code snapshotDateIso} are ISO dates (yyyy-MM-dd).
     * The "cached …" part is the honesty mechanism: these are snapshots,
     * never live feeds.
     */
    public static String snapshotLabel(TrackingSource source, String snapshotDescription,
                                       String snapshotDateIso, String fetchedDateIso) {
        LicenceInfo licence = forSource(source);
        return "Snapshot · " + snapshotDescription + " (" + snapshotDateIso + ") · "
                + "cached " + fetchedDateIso + " · " + licence.licenceShort;
    }
}
