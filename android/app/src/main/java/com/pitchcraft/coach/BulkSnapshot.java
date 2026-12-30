package com.pitchcraft.coach;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Snapshot labelling + per-match file rules for bulk imports (bulk-events lane, 5 Dec 2026;
 * RECORD §7: snapshots are labelled with their age, never presented as live).
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner.
 */
final class BulkSnapshot {

    /** A converted per-match file is never expected above this; larger is refused, not read. */
    static final long MAX_FILE_BYTES = 8L * 1024L * 1024L;
    /** A raw Wyscout per-match file is ~570 KB; the mirror file above this is refused. */
    static final long MAX_WYSCOUT_BYTES = 2L * 1024L * 1024L;

    private BulkSnapshot() {
    }

    /** File name for one converted per-match file, e.g. "openplay-956886.json". */
    static String fileName(String source, String matchId) {
        String s = source == null ? "" : source.trim();
        String id = matchId == null ? "" : matchId.trim();
        return s + "-" + id + ".json";
    }

    /**
     * The age label shown with an imported match, e.g.
     * "openplay data-v0.1.0 · fetched 2026-12-05". The release string is the source's own
     * snapshot identifier; the fetched date is the day the file was downloaded (UTC).
     * A fetchedAtMs of 0 renders as "fetched date unknown" — never as today.
     */
    static String ageLabel(String datasetRelease, long fetchedAtMs) {
        String release = datasetRelease == null || datasetRelease.trim().isEmpty()
                ? "snapshot" : datasetRelease.trim();
        if (fetchedAtMs <= 0) return release + " · fetched date unknown";
        return release + " · fetched " + isoDate(fetchedAtMs);
    }

    /** Epoch ms to an ISO local date (yyyy-MM-dd, UTC). */
    static String isoDate(long epochMs) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(epochMs));
    }

    /** Today as an ISO date (UTC), for converter/check tooling. */
    static String todayIso() {
        return isoDate(System.currentTimeMillis());
    }
}
