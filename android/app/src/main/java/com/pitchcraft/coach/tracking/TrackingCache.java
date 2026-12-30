package com.pitchcraft.coach.tracking;

/**
 * One-cached-match policy + fetch planning for tracking data.
 *
 * The rule (from the task + RESOURCES-2026-12-05.md): tracking files are
 * huge (SkillCorner ~90 MB/match, IDSSE positions ~400 MB/match), so the
 * app keeps ONE cached match at a time and NEVER re-fetches blindly.
 * A new import evicts the previous cache. Windowed fetches (HTTP Range)
 * pull only the frames the viewer needs.
 *
 * This module is pure policy + URL building. It does no I/O: the app
 * supplies storage and HTTP; the integration lane wires those in.
 * That keeps the policy unit-testable under plain JUnit.
 */
public final class TrackingCache {

    /** One cached tracking match. */
    public static final class CachedMatch {
        public final TrackingSource source;
        public final String matchId;
        public final String label;
        /** Epoch millis when the device cached it. */
        public final long cachedAtEpochMs;
        /** Approximate bytes on disk (0 when unknown). */
        public final long bytesApprox;
        public final SnapshotInfo snapshot;

        public CachedMatch(TrackingSource source, String matchId, String label,
                           long cachedAtEpochMs, long bytesApprox, SnapshotInfo snapshot) {
            this.source = source;
            this.matchId = matchId;
            this.label = label;
            this.cachedAtEpochMs = cachedAtEpochMs;
            this.bytesApprox = bytesApprox;
            this.snapshot = snapshot;
        }

        /** Human label shown in the viewer, e.g. "Melbourne V FC vs Auckland FC". */
        public String displayLabel() {
            return label;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CachedMatch)) return false;
            CachedMatch other = (CachedMatch) o;
            return source == other.source
                    && matchId.equals(other.matchId)
                    && label.equals(other.label)
                    && cachedAtEpochMs == other.cachedAtEpochMs
                    && bytesApprox == other.bytesApprox;
        }

        @Override
        public int hashCode() {
            int result = source.hashCode();
            result = 31 * result + matchId.hashCode();
            result = 31 * result + label.hashCode();
            result = 31 * result + Long.hashCode(cachedAtEpochMs);
            result = 31 * result + Long.hashCode(bytesApprox);
            return result;
        }
    }

    /** The cache holds at most one match. Importing a second evicts the first. */
    public static final int MAX_CACHED_MATCHES = 1;

    /**
     * Staleness: a cached snapshot older than this should be re-verified
     * against the source before the app presents it as current. The data
     * itself does not change (it is a snapshot of a finished match), so
     * "stale" here means "re-check that the source still hosts this file
     * and the licence note is still accurate" — not "re-download".
     */
    public static final long REVERIFY_AFTER_DAYS = 30L;

    private TrackingCache() {
    }

    public static boolean needsReverify(CachedMatch cached, long nowEpochMs) {
        long ageMs = nowEpochMs - cached.cachedAtEpochMs;
        if (ageMs < 0) return false;
        return ageMs > REVERIFY_AFTER_DAYS * 24L * 60L * 60L * 1000L;
    }

    /** Age of a cached snapshot in whole days (0 = cached today). */
    public static long ageDays(CachedMatch cached, long nowEpochMs) {
        long ageMs = nowEpochMs - cached.cachedAtEpochMs;
        if (ageMs <= 0) return 0;
        return ageMs / (24L * 60L * 60L * 1000L);
    }

    /**
     * Import decision: importing the incoming match when {@code current} is
     * cached evicts {@code current} (same match re-imported is a no-op
     * refresh of the manifest).
     */
    public abstract static class ImportDecision {
        /** Nothing cached — import freely. */
        public static final class ImportFresh extends ImportDecision {
        }

        /** Same match already cached — keep it, only refresh the manifest. */
        public static final class AlreadyCached extends ImportDecision {
        }

        /** A different match is cached — it is evicted first. */
        public static final class EvictAndImport extends ImportDecision {
            public final CachedMatch evicted;

            public EvictAndImport(CachedMatch evicted) {
                this.evicted = evicted;
            }
        }

        public static final ImportDecision IMPORT_FRESH = new ImportFresh();
        public static final ImportDecision ALREADY_CACHED = new AlreadyCached();
    }

    public static ImportDecision decideImport(CachedMatch current, TrackingSource incomingSource,
                                              String incomingMatchId) {
        if (current == null) return ImportDecision.IMPORT_FRESH;
        if (current.source == incomingSource && current.matchId.equals(incomingMatchId)) {
            return ImportDecision.ALREADY_CACHED;
        }
        return new ImportDecision.EvictAndImport(current);
    }

    // ------------------------------------------------------- fetch planning --

    /**
     * A windowed fetch plan for a SkillCorner tracking file: fetch the file
     * in {@code chunkBytes} HTTP Range requests and parse complete lines as they
     * arrive ({@link SkillCornerParser#parseTrackingChunk} handles partial lines).
     * The byte offsets of individual frames are NOT known in advance
     * (JSONL lines vary in length), so the fetch is sequential from the
     * start of the file and stops once the wanted frame range is covered —
     * it never downloads the whole ~90 MB for a short window.
     */
    public static final class WindowedFetchPlan {
        public final String url;
        public final long chunkBytes;
        public final long fromFrame;
        public final long toFrame;

        public WindowedFetchPlan(String url, long chunkBytes, long fromFrame, long toFrame) {
            this.url = url;
            this.chunkBytes = chunkBytes;
            this.fromFrame = fromFrame;
            this.toFrame = toFrame;
        }
    }

    public static WindowedFetchPlan skillCornerTrackingPlan(String matchId, long fromFrame,
                                                            long toFrame) {
        return skillCornerTrackingPlan(matchId, fromFrame, toFrame, 256L * 1024L);
    }

    public static WindowedFetchPlan skillCornerTrackingPlan(String matchId, long fromFrame,
                                                            long toFrame, long chunkBytes) {
        return new WindowedFetchPlan(
                // Git LFS objects are served from media.githubusercontent.com, not
                // raw.githubusercontent.com (which returns the 133-byte pointer).
                "https://media.githubusercontent.com/media/SkillCorner/opendata/master/"
                        + "data/matches/" + matchId + "/" + matchId + "_tracking_extrapolated.jsonl",
                chunkBytes, fromFrame, toFrame);
    }

    public static String skillCornerMatchJsonUrl(String matchId) {
        return "https://raw.githubusercontent.com/SkillCorner/opendata/master/"
                + "data/matches/" + matchId + "/" + matchId + "_match.json";
    }

    public static String skillCornerDynamicEventsUrl(String matchId) {
        return "https://raw.githubusercontent.com/SkillCorner/opendata/master/"
                + "data/matches/" + matchId + "/" + matchId + "_dynamic_events.csv";
    }

    public static String skillCornerPhasesUrl(String matchId) {
        return "https://raw.githubusercontent.com/SkillCorner/opendata/master/"
                + "data/matches/" + matchId + "/" + matchId + "_phases_of_play.csv";
    }

    public static String metricaTrackingCsvUrl(int game, TeamSide team) {
        String teamName = team == TeamSide.HOME ? "Home_Team" : "Away_Team";
        return "https://raw.githubusercontent.com/metrica-sports/sample-data/master/"
                + "data/Sample_Game_" + game + "/Sample_Game_" + game
                + "_RawTrackingData_" + teamName + ".csv";
    }

    public static String metricaEventsCsvUrl(int game) {
        return "https://raw.githubusercontent.com/metrica-sports/sample-data/master/"
                + "data/Sample_Game_" + game + "/Sample_Game_" + game + "_RawEventsData.csv";
    }

    public static String idsseFileUrl(String matchId, String kind) {
        // kind: "matchinformation" | "events_raw" | "positions_raw_observed"
        TrackingSources.CatalogMatch catalog = TrackingSources.IDSSE_MATCHES.get(matchId);
        String competition = catalog != null && catalog.competition != null
                ? catalog.competition : "DFL-COM-000002";
        String prefix;
        switch (kind) {
            case "matchinformation":
                prefix = "DFL_02_01_matchinformation";
                break;
            case "events_raw":
                prefix = "DFL_03_02_events_raw";
                break;
            case "positions_raw_observed":
                prefix = "DFL_04_03_positions_raw_observed";
                break;
            default:
                throw new IllegalArgumentException("Unknown IDSSE file kind: " + kind);
        }
        return "https://huggingface.co/datasets/pysport/idsse-data/resolve/main/"
                + prefix + "_" + competition + "_DFL-MAT-" + matchId + ".xml";
    }
}
