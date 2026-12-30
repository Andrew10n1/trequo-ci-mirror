package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Catalogue of the tracking sources the app can import.
 *
 * Every fact here was verified live on 5 Dec 2026 (see the tracking lane
 * NOTES.md): file names, sizes, frame rates, match lists, licences and URLs.
 * The catalogue is data, not behaviour: the import UI reads it to offer
 * the user the matches that actually exist, instead of letting the user
 * type an id that has no file behind it.
 */
public final class TrackingSources {

    /** One importable tracked match. */
    public static final class CatalogMatch {
        public final TrackingSource source;
        public final String matchId;
        public final String label;
        /** Competition code the file names need (IDSSE only). */
        public final String competition;
        /** Approximate tracking-file size in bytes (0 when unknown). */
        public final long trackingBytesApprox;

        public CatalogMatch(TrackingSource source, String matchId, String label) {
            this(source, matchId, label, null, 0L);
        }

        public CatalogMatch(TrackingSource source, String matchId, String label,
                            String competition, long trackingBytesApprox) {
            this.source = source;
            this.matchId = matchId;
            this.label = label;
            this.competition = competition;
            this.trackingBytesApprox = trackingBytesApprox;
        }
    }

    /** SkillCorner: 20 A-League Men 2024/25 matches (ids from matches.json, verified live). */
    public static final List<String> SKILLCORNER_MATCH_IDS = Arrays.asList(
            "2017461", "2016236", "2015213", "2013725", "2011166",
            "2010085", "2007721", "2007448", "2006363", "2006229",
            "1996435", "1996436", "1986691", "1959846", "1953632",
            "1927964", "1925299", "1899585", "1886347", "1874553");

    /**
     * The first cached match for the viewer: Melbourne Victory vs Auckland
     * FC, 2025-05-17, Melbourne Rectangular Stadium, 0-1. Fully verified
     * live (match.json, tracking frame 2717, dynamic events, phases).
     * Its tracking file is 89,543,442 bytes.
     */
    public static final CatalogMatch SKILLCORNER_FIRST_MATCH = new CatalogMatch(
            TrackingSource.SKILLCORNER,
            "2017461",
            "Melbourne Victory vs Auckland FC (17 May 2025)",
            null,
            89543442L);

    /** Metrica: 3 anonymised sample games. */
    public static final List<CatalogMatch> METRICA_GAMES = Arrays.asList(
            new CatalogMatch(TrackingSource.METRICA_CSV, "1", "Metrica Sample Game 1 (CSV, 25 fps)"),
            new CatalogMatch(TrackingSource.METRICA_CSV, "2", "Metrica Sample Game 2 (CSV, 25 fps)"),
            new CatalogMatch(TrackingSource.METRICA_EPTS, "3", "Metrica Sample Game 3 (FIFA EPTS, 25 fps)"));

    /**
     * IDSSE: 7 Bundesliga / 2. Bundesliga matches, 2022/23.
     * Fixtures from kloppy's `sportec.load_open_event_data` docstring,
     * cross-checked against the HuggingFace file listing (5 Dec 2026).
     * J03WMX + J03WN1 are 1. Bundesliga; the other five are 2. Bundesliga.
     */
    public static final Map<String, CatalogMatch> IDSSE_MATCHES = new LinkedHashMap<>();

    static {
        IDSSE_MATCHES.put("J03WMX", new CatalogMatch(
                TrackingSource.IDSSE, "J03WMX",
                "1. FC Köln vs FC Bayern München (27 May 2023, 1-2)",
                "DFL-COM-000001", 418524833L));
        IDSSE_MATCHES.put("J03WN1", new CatalogMatch(
                TrackingSource.IDSSE, "J03WN1",
                "VfL Bochum vs Bayer 04 Leverkusen (2022/23)",
                "DFL-COM-000001", 391722803L));
        IDSSE_MATCHES.put("J03WPY", new CatalogMatch(
                TrackingSource.IDSSE, "J03WPY",
                "Fortuna Düsseldorf vs 1. FC Nürnberg (2022/23)",
                "DFL-COM-000002", 371688499L));
        IDSSE_MATCHES.put("J03WOH", new CatalogMatch(
                TrackingSource.IDSSE, "J03WOH",
                "Fortuna Düsseldorf vs SSV Jahn Regensburg (2022/23)",
                "DFL-COM-000002", 348945715L));
        IDSSE_MATCHES.put("J03WQQ", new CatalogMatch(
                TrackingSource.IDSSE, "J03WQQ",
                "Fortuna Düsseldorf vs FC St. Pauli (2022/23)",
                "DFL-COM-000002", 356219423L));
        IDSSE_MATCHES.put("J03WOY", new CatalogMatch(
                TrackingSource.IDSSE, "J03WOY",
                "Fortuna Düsseldorf vs F.C. Hansa Rostock (2022/23)",
                "DFL-COM-000002", 362567859L));
        IDSSE_MATCHES.put("J03WR9", new CatalogMatch(
                TrackingSource.IDSSE, "J03WR9",
                "Fortuna Düsseldorf vs 1. FC Kaiserslautern (2022/23)",
                "DFL-COM-000002", 372934140L));
    }

    private TrackingSources() {
    }

    /** All importable matches, in the order the import UI should offer them. */
    public static List<CatalogMatch> allMatches() {
        List<CatalogMatch> list = new ArrayList<>();
        list.add(SKILLCORNER_FIRST_MATCH);
        for (String id : SKILLCORNER_MATCH_IDS) {
            if (!id.equals(SKILLCORNER_FIRST_MATCH.matchId)) {
                list.add(new CatalogMatch(TrackingSource.SKILLCORNER, id,
                        "SkillCorner match " + id + " (A-League Men 2024/25)"));
            }
        }
        list.addAll(METRICA_GAMES);
        list.addAll(IDSSE_MATCHES.values());
        return list;
    }

    /** Source documentation URLs (for the data-source detail screen). */
    public static String docsUrl(TrackingSource source) {
        switch (source) {
            case SKILLCORNER:
                return "https://skillcorner.github.io/opendata/";
            case METRICA_CSV:
            case METRICA_EPTS:
                return "https://github.com/metrica-sports/sample-data";
            case IDSSE:
                return "https://github.com/spoho-datascience/idsse-data";
            case BROADCAST_CV:
            case DETECTED_FROM_VIDEO:
                return ""; // own desktop pipeline: tools/tracking/README.md
            case PITCH_REPLAY:
                return "https://github.com/Sujar-Henry/pitch-replay/blob/main/docs/tracking-format.md";
            default:
                throw new IllegalArgumentException("unknown tracking source: " + source);
        }
    }

    public static String repoUrl(TrackingSource source) {
        switch (source) {
            case SKILLCORNER:
                return "https://github.com/SkillCorner/opendata";
            case METRICA_CSV:
            case METRICA_EPTS:
                return "https://github.com/metrica-sports/sample-data";
            case IDSSE:
                return "https://huggingface.co/datasets/pysport/idsse-data";
            case BROADCAST_CV:
            case DETECTED_FROM_VIDEO:
                return ""; // own desktop pipeline: tools/tracking/README.md
            case PITCH_REPLAY:
                return "https://github.com/Sujar-Henry/pitch-replay";
            default:
                throw new IllegalArgumentException("unknown tracking source: " + source);
        }
    }
}
