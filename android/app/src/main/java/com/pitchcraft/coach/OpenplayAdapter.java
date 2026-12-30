package com.pitchcraft.coach;

import java.util.Locale;

/**
 * openplay adapter (bulk-events lane, 5 Dec 2026; RECORD §3.5).
 *
 * <p>Source: openplay, 26,536 matches, 41.6M events, 2014/15–2025/26, xG on every shot from
 * the maintainer's own model ({@code openplay_xg_v1}). Parquet per competition-season
 * (~941 MB total, release {@code data-v0.1.0}, 3 Nov 2026) with SHA-256 checksums. The app
 * cannot read Parquet, so a build-step converter ({@code tools/openplay-import.py}, Python
 * + DuckDB/pyarrow) resolves a fixture to its openplay match id, extracts that match's
 * events, and writes one normalized file ("bulk-normalized.v1") per match. This adapter
 * parses that file — it never reads Parquet and never downloads 941 MB.
 *
 * <p>LIVE STATUS — RE-CHECKED by the integration lane 5 Dec 2026 ~11:50 CET: the
 * openplay repo ({@code github.com/nlbair/openplay}) STILL returns HTTP 404, and the
 * release {@code data-v0.1.0} STILL returns 404 via the GitHub API; the maintainer's
 * own Python reader ({@code nlbair/openplay-py}) is still reachable (HTTP 200) and
 * still links the dead repo. The source is therefore UNREACHABLE, not just unverified:
 * no converted file can be produced from it today, so this adapter is wired with a
 * clean refusal — {@link #importMatch} refuses without a configured converted-file
 * base URL, and the registry lists openplay as NOT_IMPLEMENTED until the repo/release
 * comes back. The schema in this adapter is verified against the reader and its real
 * sample Parquet fixtures, NOT against the release itself. See
 * docs/match-search/bulk-events-format.md §1 + the RECORD.</p>
 *
 * <p>Re-check before shipping: if the repo/release returns, a converted-file base URL
 * can be configured and this adapter imports; nothing in the adapter needs changing.
 *
 * <p>Licence: CC BY 4.0 per the README — WITH a provenance caveat: the events come from
 * WhoScored match pages (the {@code url} column points at whoscored.com) and WhoScored's
 * own data rights are not addressed in the repo. Personal-use study with attribution
 * ("openplay (Noah Bair)") is low-risk; do not build a commercial product on it without
 * checking. The caveat is recorded in {@link #licenceNote()} and in every converted file.
 *
 * <p>Coordinates (verified, docs/bulk-events-format.md §3): 0–100 both axes, every team
 * attacks toward x=100; y=0 is the attacker's RIGHT touchline, so the mapping flips y:
 * {@code x120 = x * 1.2}, {@code y120 = (100 - y) * 0.8}. The flip is proven by the
 * full-back test (Sevilla–Barcelona 2015: LB y ~86–88, RB y ~12–18; canonical LB is LOW y).
 */
final class OpenplayAdapter implements MatchDataSources.EventDataSource {

    static final String SOURCE_ID = "openplay";
    static final String DATASET_RELEASE =
            "openplay data-v0.1.0 (2014/15–2025/26; 2026/27 not included)";
    static final String LICENCE_NOTE =
            "openplay — CC BY 4.0, credit 'openplay (Noah Bair)'. Provenance caveat: events "
            + "are derived from WhoScored match pages; WhoScored's own data rights are not "
            + "addressed in the repo. Personal-use study only; do not build a commercial "
            + "product on it without checking.";
    /** Release files live under the (currently 404) repo; the reader documents this pattern. */
    static final String RELEASE_BASE = "https://github.com/nlbair/openplay/releases/download/data-v0.1.0";

    /** Competition codes verified against the maintainer's own reader/tests (5 Dec 2026).
     * Codes for the other covered competitions (Serie A, Bundesliga, Ligue 1, Europa League,
     * World Cup, Euro, Copa America, AFCON) are NOT in this map: they live in the release's
     * competitions.parquet, which was unreachable on 5 Dec 2026 — add them only from that
     * table, never by guessing. */
    static final String[][] COMP_CODES = {
            {"Premier League", "eng"},
            {"La Liga", "esp"},
            {"Champions League", "ucl"},
            {"UEFA Nations League A", "nla"},
            {"UEFA Super Cup", "usc"},
    };

    private final String convertedBaseUrl;
    private String lastReason = "";

    OpenplayAdapter() {
        this("");
    }

    /**
     * @param convertedBaseUrl base URL under which the converter's per-match files are
     *        served, e.g. "https://example.invalid/openplay". "" means unconfigured:
     *        {@link #importMatch} then refuses (parsing still works).
     */
    OpenplayAdapter(String convertedBaseUrl) {
        this.convertedBaseUrl = convertedBaseUrl == null ? "" : convertedBaseUrl.trim();
    }

    @Override
    public String sourceId() {
        return SOURCE_ID;
    }

    @Override
    public String displayName() {
        return "openplay";
    }

    @Override
    public String licenceNote() {
        return LICENCE_NOTE;
    }

    @Override
    public String attribution() {
        return "Event data: openplay (Noah Bair) — free open data, CC BY 4.0. "
                + "Events derived from WhoScored match pages; see licence note.";
    }

    @Override
    public MatchDataSources.Coverage coverage() {
        return new MatchDataSources.Coverage(
                true, true, true, true, true,
                "Passes, shots and xG for 2014/15–2025/26. Snapshot, not live: "
                + "2026/27 is not included.");
    }

    @Override
    public String datasetRelease() {
        return DATASET_RELEASE;
    }

    @Override
    public String lastReason() {
        return lastReason;
    }

    /**
     * The openplay competition code for a competition name ("Premier League" -> "eng").
     * Only the codes verified against the maintainer's reader are mapped; anything else
     * returns null (never guessed).
     */
    static String compCode(String competitionName) {
        if (competitionName == null) return null;
        String needle = competitionName.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return null;
        for (String[] row : COMP_CODES) {
            if (needle.contains(row[0].toLowerCase(Locale.ROOT))) return row[1];
        }
        return null;
    }

    /** File name of the converter's fixtures index for one competition-season. */
    static String indexFileName(String comp, String season) {
        return "openplay-index-" + comp + "-" + season + ".json";
    }

    /** URL of one converted per-match file, or "" when no base URL is configured. */
    String normalizedUrlFor(String matchId) {
        if (convertedBaseUrl.isEmpty() || matchId == null || matchId.trim().isEmpty()) return "";
        String base = convertedBaseUrl.endsWith("/")
                ? convertedBaseUrl.substring(0, convertedBaseUrl.length() - 1) : convertedBaseUrl;
        return base + "/" + BulkSnapshot.fileName(SOURCE_ID, matchId.trim());
    }

    /** Parses one converted openplay file ("bulk-normalized.v1", source "openplay"). */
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
     * Imports one fixture. The fixture must already carry the openplay match id
     * ({@code source == "openplay"} — i.e. it came from the openplay fixtures index, see
     * {@link BulkFixtureIndex}); an API-Football/fixture id does NOT match an openplay
     * match id and is refused with a reason instead of guessed. The converted per-match
     * file is fetched from the configured base URL; without one the import refuses.
     */
    @Override
    public StatsBombStore.Match importMatch(FixtureSearch.Fixture fixture,
                                            StatsBombRefresh.Fetcher fetcher) throws Exception {
        MatchDataSources.requireFixture(fixture, fetcher);
        lastReason = "";
        if (!SOURCE_ID.equals(fixture.source)) {
            lastReason = "Fixture is from '" + fixture.source + "', not openplay: resolve it "
                    + "in the openplay fixtures index first (API-Football ids do not match "
                    + "openplay match ids).";
            return null;
        }
        String matchId = fixture.sourceFixtureId == null ? "" : fixture.sourceFixtureId.trim();
        if (matchId.isEmpty()) {
            lastReason = "Fixture has no openplay match id.";
            return null;
        }
        String url = normalizedUrlFor(matchId);
        if (url.isEmpty()) {
            lastReason = "No converted-file base URL configured for openplay.";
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
        StatsBombStore.Match m = parseNormalized(body);
        if (m == null) {
            lastReason = "Converted file did not parse: " + url;
            return null;
        }
        return m;
    }
}
