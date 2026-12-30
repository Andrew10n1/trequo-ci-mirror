package com.pitchcraft.coach.tracking;

/**
 * Provenance + freshness labelling for imported tracking data.
 *
 * These sources are SNAPSHOTS, not live feeds. The app must never present
 * them as live: the label below is shown wherever the data appears.
 */
public final class SnapshotInfo {
    public final TrackingSource source;
    /** What the snapshot is, e.g. "A-League Men 2024/25". */
    public final String snapshotDescription;
    /** Date the source data was published / the season it covers. */
    public final String snapshotDateIso;
    /** Date this device fetched/cached the data (ISO-8601). */
    public final String fetchedDateIso;
    /** Licence short name, e.g. "MIT", "CC BY 4.0". */
    public final String licence;
    /** Full attribution line shown in the app. */
    public final String attribution;
    /** Where the file came from (repo / mirror URL). */
    public final String sourceUrl;

    public SnapshotInfo(TrackingSource source, String snapshotDescription, String snapshotDateIso,
                        String fetchedDateIso, String licence, String attribution, String sourceUrl) {
        this.source = source;
        this.snapshotDescription = snapshotDescription;
        this.snapshotDateIso = snapshotDateIso;
        this.fetchedDateIso = fetchedDateIso;
        this.licence = licence;
        this.attribution = attribution;
        this.sourceUrl = sourceUrl;
    }

    /** Human label, e.g. "Snapshot: A-League Men 2024/25 · cached 5 Dec 2026". */
    public String label() {
        return "Snapshot: " + snapshotDescription + " · cached " + fetchedDateIso;
    }
}
