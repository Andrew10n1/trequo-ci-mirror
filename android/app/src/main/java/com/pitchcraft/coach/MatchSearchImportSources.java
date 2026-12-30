package com.pitchcraft.coach;

/**
 * Licence, terms and attribution strings for the four sources in this feature.
 *
 * Plain-English readings of each provider's own terms page as found 5 Dec 2026
 * (see NOTES.md for the verification log). This is not legal advice; the
 * provider's own terms govern. Every string here is shown in the app next to
 * the data it covers, so attribution is never dropped by a later UI pass.
 */
public final class MatchSearchImportSources {

    private MatchSearchImportSources() {
    }

    // ---- OpenLigaDB (ODbL 1.0) ----

    /** Exact attribution required by the ODbL 1.0 licence. */
    public static final String OPENLIGADB_ATTRIBUTION =
            "Daten von OpenLigaDB (www.openligadb.de), lizenziert unter ODbL 1.0";

    public static final String OPENLIGADB_LICENCE =
            "ODbL 1.0 — free to use, including commercially, with attribution; "
                    + "a changed copy of the database must keep the same licence. "
                    + "No key, no registration. Official limit: 60 requests/minute per IP; "
                    + "poll /getlastchangedate and fetch full data only when it changed.";

    // ---- Highlightly (proprietary API; clips aggregated from third parties) ----

    public static final String HIGHLIGHTLY_ATTRIBUTION = "Video links: Highlightly";

    public static final String HIGHLIGHTLY_LICENCE =
            "Proprietary API. Free Basic tier: 100 requests/day per sport, no card. "
                    + "On the free plan highlights come only from a limited league list "
                    + "(MLS, Eredivisie, Championship and others — see "
                    + "HighlightlyClient.FREE_LEAGUE_NAMES); no top-5 leagues and no "
                    + "Champions League highlights on free. Clips are aggregated from "
                    + "YouTube, Twitter, Reddit and other sources as VERIFIED or UNVERIFIED; "
                    + "only VERIFIED clips from a reputable source may be embedded, and only "
                    + "after the app's own oEmbed check. An unverified clip must never be "
                    + "embedded. The geo-restrictions endpoint is NOT available on Basic/Free.";

    // ---- TheSportsDB (provider terms; crowd-sourced data) ----

    public static final String THESPORTSDB_ATTRIBUTION = "Artwork: TheSportsDB";

    public static final String THESPORTSDB_LICENCE =
            "Provider terms; data is crowd-sourced and can be incomplete or late. "
                    + "Free V1 API with the public test key 123: 30 requests/minute, capped "
                    + "results (team search returns 1 team). Artwork only — never use it for "
                    + "match data. The public test key 123 is published in the provider's own "
                    + "docs; a premium key must never be shipped in the app binary.";

    // ---- Archive link-outs (no API, no embed — open externally) ----

    public static final String ARCHIVE_LINKOUT_NOTE =
            "Link-outs only: FIFA+, UEFA.tv, DFB Play and The FA Player have no API and "
                    + "no embedding. The app opens the owner's platform in the browser; it "
                    + "never downloads, hosts or re-plays their footage. Personal, "
                    + "non-commercial viewing only; availability varies by country.";

    /** Attribution text for a record from the given source. */
    public static String attributionFor(ImportedMatch.Source source) {
        if (source == null) return "";
        switch (source) {
            case OPENLIGA_DB:
                return OPENLIGADB_ATTRIBUTION;
            case HIGHLIGHTLY:
                return HIGHLIGHTLY_ATTRIBUTION;
            case THESPORTSDB:
                return THESPORTSDB_ATTRIBUTION;
            default:
                return "";
        }
    }

    /** Licence/terms note for a record from the given source. */
    public static String licenceNoteFor(ImportedMatch.Source source) {
        if (source == null) return "";
        switch (source) {
            case OPENLIGA_DB:
                return OPENLIGADB_LICENCE;
            case HIGHLIGHTLY:
                return HIGHLIGHTLY_LICENCE;
            case THESPORTSDB:
                return THESPORTSDB_LICENCE;
            default:
                return "";
        }
    }
}
