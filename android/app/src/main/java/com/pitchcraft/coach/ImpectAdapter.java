package com.pitchcraft.coach;

/**
 * IMPECT Open Data adapter (bulk-events lane, 5 Dec 2026; RECORD §3.7).
 *
 * <p>Source: IMPECT Open Data, full Bundesliga 2023/24 (all 306 matches) as JSON: event
 * data + event KPIs (including IMPECT packing — bypassed opponents, kpiId 0) + player
 * KPIs + line-ups. Loadable with kloppy >= 3.18.0. One match's events are 5–6 MB — fetch
 * once and keep. A Node converter ({@code tools/impect-import.js}, no dependencies) joins
 * the events + event KPIs + line-ups + matches + players + squads files for one match and
 * writes one normalized file ("bulk-normalized.v1") per match. This adapter parses that
 * file — it never reads the raw 5–6 MB event file in the app.
 *
 * <p>Licence: NON-COMMERCIAL analytical/research use only. NO redistribution, NO
 * alteration. Credit IMPECT with their logo. German law governs. The full terms are in
 * the repo's {@code LICENSE.pdf} — read it before shipping; the summary here comes from
 * the repo README and the resources report (5 Dec 2026). Personal-use study only; if
 * Trequo is ever published commercially, this source MUST be replaced (RECORD §3.7).
 *
 * <p>Coordinates (verified, docs/bulk-events-format.md §3): the raw events carry
 * {@code start}/{@code end} in metres from the centre spot (105x68 pitch, x in
 * [-52.5, 52.5], y in [-34, 34]) plus {@code adjCoordinates} — the same point in the
 * per-team ATTACKING frame (kloppy reads adjCoordinates for start/end). The mapping flips
 * y: {@code x120 = (adjX + 52.5) * 120/105}, {@code y120 = (34 - adjY) * 80/68}. Proven
 * by the full-back test (Werder–Bayern 2023: LB Davies adj y +24.2, RB Mazraoui -23.5;
 * canonical LB is LOW y). The converter writes adjCoordinates into the normalized file.
 *
 * <p>What the converter owns (the Java side only parses the normalized file): GOAL
 * actionType events are dropped (they are duplicate markers ~1.2s after the SHOT, with
 * null start); the score is derived by counting GOAL actionType events per squad and
 * flagged {@code score_derived_from_events: true} (the matches file carries no score);
 * xG comes from KPI 82 (SHOT_XG, one row per SHOT); packing from KPI 0
 * (BYPASSED_OPPONENTS, fractional); expected threat from the event's {@code pxT.team}.
 * See docs/bulk-events-format.md §3 for the full type/outcome mapping table.
 */
final class ImpectAdapter implements MatchDataSources.EventDataSource {

    static final String SOURCE_ID = "impect";
    static final String LICENCE_NOTE =
            "IMPECT Open Data — non-commercial analytical/research use only. No "
            + "redistribution, no alteration. Credit IMPECT with their logo. German law "
            + "governs. Read LICENSE.pdf in the ImpectAPI/open-data repo before shipping. "
            + "Personal-use study only; replace this source if the app is ever published "
            + "commercially.";
    static final String REPO_BASE = "https://github.com/ImpectAPI/open-data";

    /** The iteration this adapter was built against: Bundesliga 2023/24 (5 Dec 2026). */
    private final int iteration;
    private final String convertedBaseUrl;
    private String lastReason = "";

    ImpectAdapter() {
        this(743, "");
    }

    /**
     * @param iteration the IMPECT iteration to import (743 = Bundesliga 2023/24).
     * @param convertedBaseUrl base URL under which the converter's per-match files are
     *        served, e.g. "https://example.invalid/impect". "" means unconfigured:
     *        {@link #importMatch} then refuses (parsing still works).
     */
    ImpectAdapter(int iteration, String convertedBaseUrl) {
        this.iteration = iteration;
        this.convertedBaseUrl = convertedBaseUrl == null ? "" : convertedBaseUrl.trim();
    }

    @Override
    public String sourceId() {
        return SOURCE_ID;
    }

    @Override
    public String displayName() {
        return "IMPECT Open Data";
    }

    @Override
    public String licenceNote() {
        return LICENCE_NOTE;
    }

    @Override
    public String attribution() {
        return "Event data: IMPECT Open Data — non-commercial use only. "
                + "Credit IMPECT (impect.com).";
    }

    @Override
    public MatchDataSources.Coverage coverage() {
        return new MatchDataSources.Coverage(
                true, true, true, true, true,
                "Passes, shots and xG (IMPECT model) plus packing (bypassed opponents) and "
                + "expected threat (pxT) per event. Bundesliga 2023/24, iteration " + iteration
                + ". Snapshot, not live.");
    }

    @Override
    public String datasetRelease() {
        return "IMPECT Open Data iteration " + iteration + " (Bundesliga 2023/24)";
    }

    @Override
    public String lastReason() {
        return lastReason;
    }

    /** File name of the converter's fixtures index for one iteration. */
    static String indexFileName(int iteration) {
        return "impect-index-" + iteration + ".json";
    }

    /** URL of one converted per-match file, or "" when no base URL is configured. */
    String normalizedUrlFor(String matchId) {
        if (convertedBaseUrl.isEmpty() || matchId == null || matchId.trim().isEmpty()) return "";
        String base = convertedBaseUrl.endsWith("/")
                ? convertedBaseUrl.substring(0, convertedBaseUrl.length() - 1) : convertedBaseUrl;
        return base + "/" + BulkSnapshot.fileName(SOURCE_ID, matchId.trim());
    }

    /** Parses one converted IMPECT file ("bulk-normalized.v1", source "impect"). */
    static StatsBombStore.Match parseNormalized(String normalizedJson) {
        if (normalizedJson == null || normalizedJson.trim().isEmpty()) return null;
        try {
            org.json.JSONObject root = new org.json.JSONObject(normalizedJson);
            if (!BulkMatchParser.FORMAT.equals(root.optString("format", ""))) return null;
            if (!SOURCE_ID.equals(root.optString("source", ""))) return null;
            return BulkMatchParser.parseNormalizedObject(root);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Parses one converted IMPECT file with its per-event values: packing (KPI 0) and
     * expected threat (pxT.team). Null when the file does not parse.
     */
    static BulkEventSources.DetailedImport parseDetailed(String normalizedJson) {
        if (normalizedJson == null || normalizedJson.trim().isEmpty()) return null;
        try {
            org.json.JSONObject root = new org.json.JSONObject(normalizedJson);
            if (!BulkMatchParser.FORMAT.equals(root.optString("format", ""))) return null;
            if (!SOURCE_ID.equals(root.optString("source", ""))) return null;
            StatsBombStore.Match m = BulkMatchParser.parseNormalizedObject(root);
            if (m == null) return null;
            BulkEventSources.DetailedImport d = new BulkEventSources.DetailedImport();
            d.match = m;
            d.packing.addAll(BulkMatchParser.packingOf(root));
            d.xtByEventId.putAll(BulkMatchParser.xtOf(root));
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Imports one fixture. The fixture must already carry the IMPECT match id
     * ({@code source == "impect"} — i.e. it came from the IMPECT fixtures index); an
     * API-Football/fixture id does NOT match an IMPECT match id and is refused with a
     * reason instead of guessed. The converted per-match file is fetched from the
     * configured base URL; without one the import refuses.
     */
    @Override
    public StatsBombStore.Match importMatch(FixtureSearch.Fixture fixture,
                                            StatsBombRefresh.Fetcher fetcher) throws Exception {
        BulkEventSources.DetailedImport d = importDetailed(fixture, fetcher);
        return d == null ? null : d.match;
    }

    /** Same as {@link #importMatch} but also returns packing and pxT per event. */
    BulkEventSources.DetailedImport importDetailed(FixtureSearch.Fixture fixture,
                                                   StatsBombRefresh.Fetcher fetcher)
            throws Exception {
        MatchDataSources.requireFixture(fixture, fetcher);
        lastReason = "";
        if (!SOURCE_ID.equals(fixture.source)) {
            lastReason = "Fixture is from '" + fixture.source + "', not impect: resolve it "
                    + "in the IMPECT fixtures index first (API-Football ids do not match "
                    + "IMPECT match ids).";
            return null;
        }
        String matchId = fixture.sourceFixtureId == null ? "" : fixture.sourceFixtureId.trim();
        if (matchId.isEmpty()) {
            lastReason = "Fixture has no IMPECT match id.";
            return null;
        }
        String url = normalizedUrlFor(matchId);
        if (url.isEmpty()) {
            lastReason = "No converted-file base URL configured for impect.";
            return null;
        }
        String body;
        try {
            body = fetcher.fetch(url);
        } catch (Exception e) {
            lastReason = "Fetch failed: " + url;
            return null;
        }
        if (body == null || body.trim().isEmpty()) {
            lastReason = "Empty response: " + url;
            return null;
        }
        if (body.length() > BulkSnapshot.MAX_FILE_BYTES) {
            lastReason = "Converted file too large: " + url;
            return null;
        }
        BulkEventSources.DetailedImport d = parseDetailed(body);
        if (d == null) {
            lastReason = "Converted file did not parse: " + url;
            return null;
        }
        return d;
    }
}
