package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * The adapter interface for every event-data source (match search-and-import, 5 Dec 2026;
 * the contract in RECORD-2026-12-05.md §5, and docs/match-search/search-design-2026-12-05.md).
 *
 * <p>One interface, one pitch model, honest coverage. Every adapter:
 * <ul>
 *   <li>normalises coordinates to the 120 x 80 pitch ON IMPORT via {@link PitchNormalizer};</li>
 *   <li>declares exactly what its data can and cannot feed (see {@link Coverage}) — the
 *       picker and the analysis screens read this, so a source is never presented as
 *       covering something it does not;</li>
 *   <li>labels its snapshot age (bulk datasets are snapshots, not live) and its licence.</li>
 * </ul>
 *
 * <p>Core sources in this pass: {@link #STATS_BOMB} and {@link #ELEVEN_FOOTY}. The
 * integration lane (5 Dec 2026) wired in the adapter lanes' sources: Wyscout and
 * IMPECT are {@link SourceStatus#AVAILABLE}; openplay stays
 * {@link SourceStatus#NOT_IMPLEMENTED} because its repo + release return 404
 * (re-checked 5 Dec 2026 ~11:50 CET) — the adapter parses converted files only and
 * refuses without a configured base URL. SkillCorner, Metrica and IDSSE (tracking —
 * see {@link TrackingData} and {@link TrackingViewer}) are AVAILABLE: the lane's
 * Kotlin modules were ported to Java in {@code com.pitchcraft.coach.tracking} and
 * the hook is implemented by {@code TrackingViewer.Hook}. socceraction/kloppy VAEP/xT
 * (see {@link EventValue}) is AVAILABLE too: the computed values ship as assets
 * and {@code ActionValues} implements {@link EventValueProvider}.
 * KickoffAPI is EXCLUDED (RECORD §8) and is not in the registry at all.
 *
 * <p>Re-update onto main, 6 Dec 2026: main's feedback loop added a package-private
 * {@code MatchDataSource} interface (the counts a feedback check reads). Java cannot hold two
 * types of that name in one package, so this container — which owns no counts and only nests
 * the source contract, {@link Coverage}, {@link SourceInfo} and the tracking/value hooks — is
 * {@code MatchDataSources}. Main's interface is untouched.
 */
public final class MatchDataSources {

    /**
     * What a source supplies — the UI renders this honestly per imported match
     * (RECORD §2.1 / §5). Integration, 5 Dec 2026: this is the RECORD shape. The core
     * lane's first version of this class used different field names
     * (shots/passNetwork/pressing/timeline); the bulk-events lane defined the RECORD
     * shape in BulkEventSources.Coverage. There is ONE Coverage now — this one — and
     * BulkEventSources.Coverage is deleted, not duplicated. The {@code note} is the
     * one plain sentence the picker shows on every imported match.
     */
    static final class Coverage {
        /** Passes with start and end positions (the pass network). */
        boolean hasPassPositions;
        /** Shots with a provider xG value. */
        boolean hasShotXg;
        /** Shots with positions (the shot map). */
        boolean hasShotPositions;
        /** Pressing triggers / defensive actions with positions. */
        boolean hasPressingSignals;
        /** Line-ups available for the match. */
        boolean hasLineups;
        /** One plain sentence, e.g. "Shots, goals and cards only — no passes." */
        String note = "";

        Coverage() {
        }

        Coverage(boolean passes, boolean xg, boolean shotPos, boolean pressing,
                 boolean lineups, String note) {
            this.hasPassPositions = passes;
            this.hasShotXg = xg;
            this.hasShotPositions = shotPos;
            this.hasPressingSignals = pressing;
            this.hasLineups = lineups;
            this.note = note == null ? "" : note;
        }

        static Coverage statsBomb() {
            return new Coverage(true, true, true, true, true, "");
        }

        static Coverage elevenFooty() {
            return new Coverage(false, true, true, false, true,
                    "Shots, goals and cards only — no passes, so no pass network "
                    + "and no pressing triggers.");
        }

        /** Short plain-words line for the picker, e.g. "shots + xG + pass network". */
        String summary() {
            List<String> parts = new ArrayList<>();
            if (hasShotXg) parts.add("shots + xG");
            else if (hasShotPositions) parts.add("shots (no xG)");
            if (hasPassPositions) parts.add("pass network");
            if (hasPressingSignals) parts.add("pressing");
            if (hasLineups) parts.add("line-ups");
            if (parts.isEmpty()) return "no event data";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(i == parts.size() - 1 ? " + " : ", ");
                sb.append(parts.get(i));
            }
            return sb.toString();
        }

        /** What this source does NOT cover, in plain words — shown next to the summary. */
        String missing() {
            List<String> parts = new ArrayList<>();
            if (!hasPassPositions) parts.add("no pass network");
            if (!hasPressingSignals) parts.add("no pressing triggers");
            if (!hasShotPositions) parts.add("no shots");
            if (!hasShotXg && hasShotPositions) parts.add("no xG");
            if (!hasLineups) parts.add("no line-ups");
            if (parts.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(parts.get(i));
            }
            return sb.toString();
        }
    }

    enum SourceStatus { AVAILABLE, NOT_IMPLEMENTED, EXCLUDED }

    /** One row of the registry: what the picker can offer, and what it must say about it. */
    static final class SourceInfo {
        String id = "";
        String name = "";
        String licence = "";
        String snapshotLabel = "";
        Coverage coverage = new Coverage();
        SourceStatus status = SourceStatus.NOT_IMPLEMENTED;
        /** Where the data comes from (shown on the source's detail line). */
        String origin = "";
    }

    /**
     * A bulk-event adapter (RECORD §2.1). Integration, 5 Dec 2026: this is the RECORD
     * shape. The core lane's first version took a bare match key
     * ({@code importMatch(String)}); the bulk-events lane defined the fixture+fetcher
     * shape in BulkEventSources.EventDataSource. There is ONE EventDataSource now —
     * this one — and BulkEventSources.EventDataSource is deleted, not duplicated.
     * The import returns a {@link StatsBombStore.Match} in the 120 x 80 attacking
     * frame (the app's storage convention — the away-team flip happens at draw time
     * in {@code StudyPitchView}), or null with {@code lastReason()} set — never an
     * empty or invented match.
     */
    interface EventDataSource {
        /** "statsbomb" | "11footy" | "openplay" | "wyscout" | "impect". */
        String sourceId();

        String displayName();

        /** Shown where the search lives. */
        String licenceNote();

        /** Credit line stored with the imported match. */
        String attribution();

        /** What this source can and cannot supply (RECORD §5). */
        Coverage coverage();

        /**
         * The snapshot this import came from, or "" for a live fetch. Format: release
         * tag or build instant, e.g. "11footy-2026-11-10 (built 2026-11-10T22:08:24Z)".
         */
        String datasetRelease();

        /**
         * Import one fixture's events. Returns null when the source has no data for it;
         * the reason is available from {@link #lastReason()}. Never throws for a
         * missing match: only a programming error (null fixture/fetcher) throws.
         */
        StatsBombStore.Match importMatch(FixtureSearch.Fixture fixture,
                                         StatsBombRefresh.Fetcher fetcher) throws Exception;

        /** Why the last {@link #importMatch} call returned null; "" when it did not. */
        String lastReason();
    }

    /** Shared null-guard for adapter entry points: a null fixture or fetcher is a caller bug. */
    static void requireFixture(FixtureSearch.Fixture fixture, StatsBombRefresh.Fetcher fetcher) {
        if (fixture == null) throw new IllegalArgumentException("fixture must not be null");
        if (fetcher == null) throw new IllegalArgumentException("fetcher must not be null");
    }

    /**
     * Tracking data (SkillCorner, Metrica, IDSSE). Absolute coordinates — both teams in one
     * frame, NO flip (RECORD §4). The viewer hook: the tracking lane builds a viewer that
     * takes these frames and draws them; the framework only defines the shape. One cached
     * match at a time (SkillCorner is ~90 MB per match).
     *
     * Public so the tracking package ({@code com.pitchcraft.coach.tracking}) can implement
     * the hook: {@code TrackingViewer.Hook} answers {@link TrackingViewer#supports} for
     * these sources, and {@code TrackedMatch} is the parsed data behind this summary.
     */
    public static final class TrackingData {
        public String sourceId = "";
        public String matchKey = "";
        /** Frames per second of the tracking feed (SkillCorner: 10). */
        public int fps;
        /** Pitch length the source's coordinates are measured in (metres). */
        public double pitchLength;
        public double pitchWidth;
        /** Snapshot / release label, "" when not applicable. */
        public String snapshotLabel = "";
        public String licence = "";
    }

    /** Hook the tracking lane implements; the framework never calls it yet. */
    public interface TrackingViewer {
        /** True when this viewer can draw the given tracking data. */
        boolean supports(TrackingData data);
    }

    /** Per-event VAEP / xT values (socceraction/kloppy, computed offline, shipped as values). */
    public static final class EventValue {
        public String eventId = "";
        public Double vaep;
        public Double xt;
    }

    /** Hook the analysis lane implements; the framework never calls it yet. */
    public interface EventValueProvider {
        /** Values for one imported match, keyed by event id; empty when none were computed. */
        List<EventValue> valuesFor(String matchKey);
    }

    public static final String STATS_BOMB = "statsbomb";
    public static final String ELEVEN_FOOTY = "11footy";
    public static final String OPENPLAY = "openplay";
    public static final String WYSCOUT = "wyscout";
    public static final String IMPECT = "impect";
    public static final String SKILLCORNER = "skillcorner";
    public static final String METRICA = "metrica";
    public static final String IDSSE = "idsse";
    public static final String SOCCERACTION = "socceraction";

    private MatchDataSources() {
    }

    /** The registry the picker reads. Core sources are AVAILABLE; the rest are honest stubs. */
    static List<SourceInfo> registry() {
        List<SourceInfo> out = new ArrayList<>();
        SourceInfo sb = new SourceInfo();
        sb.id = STATS_BOMB;
        sb.name = "StatsBomb Open Data";
        sb.licence = StatsBombCatalogue.LICENCE;
        sb.coverage = Coverage.statsBomb();
        sb.status = SourceStatus.AVAILABLE;
        sb.origin = StatsBombCatalogue.SOURCE_URL;
        out.add(sb);

        SourceInfo ef = new SourceInfo();
        ef.id = ELEVEN_FOOTY;
        ef.name = "11footy";
        ef.licence = ElevenFooty.LICENCE;
        ef.coverage = Coverage.elevenFooty();
        ef.status = SourceStatus.AVAILABLE;
        ef.origin = "https://" + ElevenFooty.REPO;
        out.add(ef);

        out.add(stub(OPENPLAY, "openplay",
                "CC BY 4.0 (WhoScored provenance — verify before commercial use)",
                "REPO + RELEASE 404 (re-checked 5 Dec 2026) — adapter parses converted "
                + "files only, import refuses without a configured base URL",
                new Coverage(true, true, true, true, true,
                        "Passes, shots and xG for 2014/15–2025/26. Snapshot, not live: "
                        + "2026/27 is not included. SOURCE UNREACHABLE — see the adapter.")));
        SourceInfo wy = new SourceInfo();
        wy.id = WYSCOUT;
        wy.name = "Wyscout classics";
        wy.licence = "CC BY 4.0 — cite Pappalardo et al. 2019";
        wy.coverage = new Coverage(true, false, true, true, true,
                "No xG — the Wyscout public dataset carries no expected-goals values. "
                + "1,941 matches: 2017/18 big-5 leagues, World Cup 2018 and Euro 2016. "
                + "CC BY 4.0 with attribution. Index parser exists; the full catalogue is "
                + "not yet bundled/searchable in-app (one sample bundled).");
        wy.status = SourceStatus.AVAILABLE;
        wy.origin = WyscoutAdapter.MIRROR_BASE;
        out.add(wy);
        SourceInfo im = new SourceInfo();
        im.id = IMPECT;
        im.name = "IMPECT Bundesliga 2023/24";
        im.licence = "Non-commercial · no redistribution/alteration · credit + logo";
        im.coverage = new Coverage(true, true, true, true, true,
                "Passes, shots and xG (IMPECT model) plus packing (bypassed opponents) and "
                + "expected threat (pxT) per event. Bundesliga 2023/24. Snapshot, not live.");
        im.status = SourceStatus.AVAILABLE;
        im.origin = ImpectAdapter.REPO_BASE;
        out.add(im);
        // Tracking sources (integration lane, 5 Dec 2026): the Kotlin lane's modules
        // were ported to Java in com.pitchcraft.coach.tracking — parsers, analytics,
        // viewer state machine (TrackingViewerState) + render model
        // (TrackingViewer.buildViewerFrame). The framework hook is implemented by
        // TrackingViewer.Hook (supports() for these three source ids).
        // Snapshot data only — never presented as live; the Compose viewer screen
        // that draws ViewerFrame is a follow-up, as is the Range-fetch wiring
        // behind TrackingCache (no end-to-end live fetch was run here).
        SourceInfo sc = new SourceInfo();
        sc.id = SKILLCORNER;
        sc.name = "SkillCorner tracking";
        sc.licence = "MIT";
        sc.coverage = new Coverage(false, false, false, false, false,
                "Tracking frames — player positions over time, needs the tracking viewer. "
                + "10 A-League Men matches (dataset lane; earlier code said 20 — recount before "
                + "publishing a number) · 10 fps · ~90 MB/match — one cached match at a time.");
        sc.status = SourceStatus.AVAILABLE;
        sc.origin = "https://github.com/SkillCorner/opendata";
        out.add(sc);
        SourceInfo me = new SourceInfo();
        me.id = METRICA;
        me.name = "Metrica sample";
        me.licence = "No licence found — EXCLUDED from shipped builds";
        me.coverage = new Coverage(false, false, false, false, false,
                "Excluded: no licence, so this must not be offered, bundled or searched "
                + "in a shipped build, however useful the sample looks.");
        me.status = SourceStatus.EXCLUDED;
        me.origin = "https://github.com/metrica-sports/sample-data";
        out.add(me);
        SourceInfo id = new SourceInfo();
        id.id = IDSSE;
        id.name = "IDSSE tracking";
        id.licence = "CC BY 4.0";
        id.coverage = new Coverage(false, false, false, false, false,
                "Tracking frames — player positions over time, needs the tracking viewer. "
                + "7 Bundesliga / 2. Bundesliga matches, 2022/23.");
        id.status = SourceStatus.AVAILABLE;
        id.origin = "https://huggingface.co/datasets/pysport/idsse-data";
        out.add(id);
        // VAEP/xT values (integration lane, 5 Dec 2026): the analysis lane's
        // computed values ship as assets (ActionValues adapter implements the
        // EventValueProvider hook). Full-match values for France v Croatia
        // 2018 (match 8658) live at assets/statsbomb/action-values-8658.json;
        // the trimmed-sample file action-values-8658-sample.json carries the
        // caveat (sample VAEP is approximate — see ActionValues).
        SourceInfo sa = new SourceInfo();
        sa.id = SOCCERACTION;
        sa.name = "socceraction VAEP/xT";
        sa.licence = "MIT / BSD-3 (libraries) — values computed offline, shipped as values";
        sa.coverage = new Coverage(false, false, false, false, false,
                "Per-event VAEP/xT values (computed offline, shipped as values). "
                + "France v Croatia 2018 (match 8658): 1,707 actions, VAEP + xT. "
                + "Sample file's VAEP is approximate — the UI must label it.");
        sa.status = SourceStatus.AVAILABLE;
        sa.origin = "https://github.com/ML-KULeuven/socceraction";
        out.add(sa);
        return out;
    }

    /**
     * Fixture + video + artwork sources (integration lane, 5 Dec 2026). These supply no
     * event data — their Coverage is empty by design ("no event data") — they feed steps
     * 1 and 3 of the search: OpenLigaDB fixtures, Highlightly clips (embed gate in
     * {@code HighlightVerification}), TheSportsDB artwork, and the archive link-outs.
     * Highlightly's direct-route auth header ({@code x-rapidapi-key}) is docs-only and
     * still needs confirming with a real key before shipping — see its NOTES §4.2.
     */
    static List<SourceInfo> fixtureAndVideoSources() {
        List<SourceInfo> out = new ArrayList<>();
        SourceInfo liga = new SourceInfo();
        liga.id = "openligadb";
        liga.name = "OpenLigaDB fixtures";
        liga.licence = MatchSearchImportSources.OPENLIGADB_LICENCE;
        liga.snapshotLabel = "German fixtures backbone — no key, 60 req/min, allowlist bl1/bl2/bl3/dfb/ucl/uel";
        liga.status = SourceStatus.AVAILABLE;
        liga.origin = "https://api.openligadb.de";  // D-11: client deleted, feeds in OpenCatalogues
        out.add(liga);

        SourceInfo hl = new SourceInfo();
        hl.id = "highlightly";
        hl.name = "Highlightly";
        hl.licence = MatchSearchImportSources.HIGHLIGHTLY_LICENCE;
        hl.snapshotLabel = "Free 100 req/day — limited leagues only, no top-5/UCL; auth header NOT verified live";
        hl.status = SourceStatus.AVAILABLE;
        hl.origin = HighlightlyClient.SOCCER_BASE_URL;
        out.add(hl);

        SourceInfo art = new SourceInfo();
        art.id = "thesportsdb";
        art.name = "TheSportsDB artwork";
        art.licence = MatchSearchImportSources.THESPORTSDB_LICENCE;
        art.snapshotLabel = "Artwork only, never match data — free key 123, 30 req/min";
        art.status = SourceStatus.AVAILABLE;
        art.origin = SportsDbArtworkClient.BASE_URL;
        out.add(art);

        SourceInfo arch = new SourceInfo();
        arch.id = "archive-link-outs";
        arch.name = "Archive link-outs (FIFA+ / UEFA.tv / DFB Play / FA Player)";
        arch.licence = MatchSearchImportSources.ARCHIVE_LINKOUT_NOTE;
        arch.snapshotLabel = "Link-outs only — homepages, no API, no embedding, personal viewing only";
        arch.status = SourceStatus.AVAILABLE;
        arch.origin = ArchiveLinkOuts.FIFA_PLUS_URL;
        out.add(arch);
        return out;
    }

    private static SourceInfo stub(String id, String name, String licence, String origin, Coverage c) {
        SourceInfo s = new SourceInfo();
        s.id = id;
        s.name = name;
        s.licence = licence;
        s.coverage = c;
        s.status = SourceStatus.NOT_IMPLEMENTED;
        s.origin = origin;
        return s;
    }

}
