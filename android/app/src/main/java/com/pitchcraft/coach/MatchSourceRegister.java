package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The code-side source register for the match index (match search, 16 Dec 2026). It mirrors
 * docs/data-sources-register.md: every source that can appear in a search result is recorded
 * here with its licence, attribution and terms before it is used.
 *
 * <p>Three uses (owner decision 21 Dec 2026: personal, unpublished,
 * non-profit education/research — see {@link PersonalUsePolicy}).
 * {@link Use#DATA_OPEN} sources are openly licensed and may supply
 * events/scores and be redistributed with attribution.
 * {@link Use#DATA_PERSONAL} sources may be fetched at modest,
 * robots-respecting rates, cached and analysed on this device only —
 * never bundled into a distributed build, republished or used
 * commercially. {@link Use#LINK_ONLY} sources are links the user
 * opens, never fetched for data. {@link IndexedMatch} and
 * {@link SourceAvailability} refuse any source id not listed here, so
 * a source cannot reach a search result before its terms are recorded.
 */
final class MatchSourceRegister {

    enum Use { DATA_OPEN, DATA_PERSONAL, LINK_ONLY }

    static final class Entry {
        final String id;
        final String name;
        final String licence;
        final String attribution;
        final String termsUrl;
        final Use use;
        final String scope;

        Entry(String id, String name, String licence, String attribution, String termsUrl,
              Use use, String scope) {
            this.id = id;
            this.name = name;
            this.licence = licence;
            this.attribution = attribution;
            this.termsUrl = termsUrl;
            this.use = use;
            this.scope = scope;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    static {
        add(new Entry("statsbomb", "StatsBomb Open Data",
                "StatsBomb Public Data User Agreement: research and analysis, no redistribution, no commercial use, credit StatsBomb with logo",
                "Data: StatsBomb Open Data, StatsBomb Public Data User Agreement",
                "https://github.com/hudl/open-data", Use.DATA_PERSONAL,
                "events, lineups, 360 — personal research/analysis on this device, attribution with logo; no redistribution, no commercial use incl. derived analysis"));
        add(new Entry("wyscout", "Wyscout Open Data",
                "CC BY 4.0 (checked 16 Dec 2026, see docs/data-sources-register.md)",
                "Data: Wyscout Open Data, Pappalardo et al., CC BY 4.0, doi:10.6084/m9.figshare.c.4415000",
                "https://doi.org/10.6084/m9.figshare.c.4415000", Use.DATA_OPEN, "events"));
        add(new Entry("idsse", "IDSSE tracking data",
                "CC BY 4.0, DFL-authorised (checked 16 Dec 2026)",
                "Data: IDSSE (spoho-datascience), DFL-authorised, CC BY 4.0",
                "https://github.com/spoho-datascience/idsse-data", Use.DATA_OPEN, "tracking"));
        add(new Entry("skillcorner", "SkillCorner Open Data",
                "MIT licence",
                "Data: SkillCorner Open Data, MIT licence",
                "https://github.com/SkillCorner/opendata", Use.DATA_OPEN, "tracking, 10 matches"));
        add(new Entry("11footy", "11footy dataset",
                "CC BY-NC 4.0, credit 11footy; personal use only, no commercial use",
                "Event data: 11footy dataset (github.com/fm-devlab/11footy-dataset), CC BY-NC 4.0",
                "https://github.com/fm-devlab/11footy-dataset", Use.DATA_PERSONAL,
                "shots with coordinates + match events without pass positions; imported match by match, personal use"));
        // Metrica is deliberately NOT registered: no licence was found, so
        // SourceAvailability refuses it and it cannot reach a search result.
        add(new Entry("openfootball", "OpenFootball",
                "CC0 1.0 (public domain dedication)",
                "Fixtures and scores: OpenFootball, CC0 1.0",
                "https://github.com/openfootball/champions-league", Use.DATA_OPEN, "fixtures, scores"));
        add(new Entry("openligadb", "OpenLigaDB",
                "ODbL 1.0: commercial use with attribution; share-alike for a public derived database",
                "Scores: OpenLigaDB, ODbL 1.0",
                "https://www.openligadb.de/", Use.DATA_OPEN,
                "German leagues fixtures/scores, near-live volunteer-entered, provisional"));
        add(new Entry("on-sport", "ON Sport (broadcaster's YouTube upload)",
                "YouTube official embedded player terms checked 17 Dec 2026 (docs/video-embed-terms.md). Embed or link; no capture, no download",
                "Link: ON Sport, opened on YouTube",
                "https://www.youtube.com/", Use.LINK_ONLY, "full-match link"));
        add(new Entry("koora", "Koora Now",
                "No data licence/API. Terms (updated 10 Dec 2026, re-read 21 Dec 2026) claim IP in design/texts/logo and forbid automated vote influence; they contain no scraping ban and no reuse grant. Robots.txt allows public pages, disallows /api/, /live/, /tab/, ?q=",
                "Scores/fixtures: Koora Now (koora.now), personal-use only, link back to source page",
                "https://koora.now/en/terms/", Use.DATA_PERSONAL,
                "fresh Egypt/CAF/Zamalek fixtures+scores from public pages only, facts only (teams/date/competition/score), modest rate, on-device cache, no text/news/logos/line-ups, no redistribution"));
        add(new Entry("api-football", "API-Football",
                "Own-account API terms: data for building projects/apps, no resale of the data, no licence to publish/redistribute raw data; account individual, free plan 100/day seasons 2022-2024 (verified 21 Dec 2026)",
                "Fixtures/scores: API-Football (owner's own key), personal-use only",
                "https://www.api-football.com/terms", Use.DATA_PERSONAL,
                "fixtures/scores/line-ups via owner's own key on this device; never ship a key or raw payloads"));
        add(new Entry("football-data", "football-data.org",
                "Registered API terms: attribution, credential confidentiality, cleanup on cancellation; free tier delayed/scoped",
                "Fixtures/scores: football-data.org (owner's own key), personal-use only",
                "https://www.football-data.org/", Use.DATA_PERSONAL,
                "fixtures/scores via owner's own key on this device"));
        add(new Entry("wikipedia", "Wikipedia / Wikimedia",
                "CC BY-SA 4.0: attribution + share-alike for adapted material",
                "Facts cross-checked: Wikipedia contributors, CC BY-SA 4.0",
                "https://www.wikimedia.org/", Use.DATA_OPEN,
                "season/fixture facts via official Wikimedia API with attribution; prose not copied wholesale"));
        add(new Entry("thesportsdb", "TheSportsDB",
                "Free v1 key capped, development/personal use; publishing an app store build needs paid plan; artwork rights per record",
                "Metadata: TheSportsDB, personal-use only",
                "https://www.thesportsdb.com/documentation", Use.DATA_PERSONAL,
                "teams/players/venues/events/tables metadata, cached on-device; unknown-licence artwork excluded"));
        add(new Entry("sportmonks", "Sportmonks Football API",
                "Own-account API terms; free plan 4 rotating leagues, xG is paid add-on",
                "Fixtures/stats: Sportmonks (owner's own key), personal-use only",
                "https://www.sportmonks.com/football-api/free-plan/", Use.DATA_PERSONAL,
                "fixtures/line-ups/stats via owner's own key; free tier does not cover top-5/Zamalek permanently"));
        add(new Entry("highlightly", "Highlightly",
                "Own-account API terms; free highlights league-restricted, embedUrl only",
                "Highlights: Highlightly (owner's own key), personal-use only",
                "https://highlightly.net/football-api/documentation/highlights/", Use.DATA_PERSONAL,
                "match data + highlight embed URLs via owner's own key; geo/embed rules of underlying platform apply"));
        add(new Entry("youtube", "YouTube official channels",
                "YouTube Terms/API: official embeddable player only, no download/cache/capture, metadata refresh/delete within 30 days",
                "Video: official YouTube channel, opened/embedded via official player",
                "https://www.youtube.com/", Use.LINK_ONLY, "official highlights/coaching video link or embed"));
        add(new Entry("dailymotion", "Dailymotion",
                "Public read API, no key; embed only when allow_embed, official player unmodified",
                "Video: Dailymotion, opened/embedded via official player",
                "https://www.dailymotion.com/", Use.LINK_ONLY, "highlight/coaching video link or embed"));
        add(new Entry("scorebat", "ScoreBat Video API",
                "Own token; free feed selected matches 7+ days old with ads/branding; embed HTML as supplied, no download/rehost",
                "Highlights: ScoreBat, embedded via supplied player",
                "https://www.scorebat.com/video-api/docs/", Use.LINK_ONLY, "official highlight embeds by team/competition"));
        add(new Entry("archive-org", "Internet Archive",
                "Free search/metadata APIs; licence is per item, scholarship/research terms",
                "Film: Internet Archive item, licence shown per item",
                "https://archive.org/", Use.LINK_ONLY, "historic match film, licence checked per item"));
        add(new Entry("wikimedia-commons", "Wikimedia Commons",
                "Free media, licence per file (CC BY/BY-SA etc.), attribution required",
                "Media: Wikimedia Commons contributor, licence shown per file",
                "https://commons.wikimedia.org/", Use.DATA_OPEN, "freely licensed training/stadium media with attribution"));
        add(new Entry("martj42", "martj42 international results",
                "CC0 1.0",
                "International results: martj42, CC0 1.0",
                "https://github.com/martj42/international_results", Use.DATA_OPEN,
                "men's internationals since 1872, World Cup/Euro archive results"));
        add(new Entry("fjelstul", "Fjelstul World Cup Database",
                "CC BY-SA 4.0 cited, site also says personal not commercial: follow stricter reading",
                "World Cup data: Fjelstul World Cup Database, CC BY-SA 4.0, personal use",
                "https://www.worldcups.ai/data", Use.DATA_PERSONAL,
                "World Cup matches/goals/squads history, on-device only"));
        add(new Entry("football-data-co-uk", "football-data.co.uk",
                "Free for private individuals/academic research; not commercial, not bots/scrapers/AI training products",
                "Results/stats CSV: football-data.co.uk, private use only",
                "https://football-data.co.uk/data.php", Use.LINK_ONLY,
                "manual CSV download by owner only; Trequo never auto-fetches it"));
        add(new Entry("fbref", "FBref",
                "Provider terms restrict automated access; advanced xG removed Jan 2026",
                "Link: FBref", "https://fbref.com/", Use.LINK_ONLY, "season stats page, opened not scraped"));
        add(new Entry("understat", "Understat",
                "No API/open licence; reference only, no scraping",
                "Link: Understat", "https://understat.com/", Use.LINK_ONLY, "xG reference page, opened not scraped"));
        add(new Entry("whoscored", "WhoScored",
                "Provider terms; link only, no scraping",
                "Link: WhoScored", "https://www.whoscored.com/", Use.LINK_ONLY, "ratings/team style page"));
        add(new Entry("sofascore", "Sofascore",
                "Provider terms; link only, no scraping",
                "Link: Sofascore", "https://www.sofascore.com/", Use.LINK_ONLY, "live match page incl. Egypt/CAF"));
        add(new Entry("fotmob", "FotMob",
                "Provider terms; link only, no scraping",
                "Link: FotMob", "https://www.fotmob.com/", Use.LINK_ONLY, "match page incl. Zamalek/CAF"));
        add(new Entry("transfermarkt", "Transfermarkt",
                "Provider terms; link only, no scraping",
                "Link: Transfermarkt", "https://www.transfermarkt.com/", Use.LINK_ONLY, "squad/transfer/injury pages"));
        add(new Entry("clubelo", "ClubElo",
                "Free CSV API, http only, patchy availability; ratings as strength prior",
                "Elo ratings: ClubElo, personal use",
                "http://clubelo.com/", Use.LINK_ONLY, "club Elo history, link/manual only in-app"));
        add(new Entry("impect", "IMPECT Open Data",
                "Free non-commercial research/teaching/personal; no raw redistribution, credit+logo",
                "Bundesliga 2023/24 events/KPIs: IMPECT, personal-use only",
                "https://github.com/ImpectAPI/open-data", Use.DATA_PERSONAL,
                "306 Bundesliga matches, packing/bypassed opponents, fetch-only"));
        add(new Entry("fivethirtyeight", "FiveThirtyEight SPI archive",
                "CC BY 4.0 archive, stopped updating Jun 2023, never present as current",
                "SPI ratings archive: FiveThirtyEight, CC BY 4.0",
                "https://github.com/fivethirtyeight/data", Use.DATA_OPEN,
                "historical attack/defence ratings and forecast calibration lab"));
        add(new Entry("soccertrack", "SoccerTrack v2",
                "Dataset CC BY 4.0, university level, video not shipped in app",
                "Tracking/events: SoccerTrack v2, CC BY 4.0",
                "https://atomscott.github.io/SoccerTrack-v2/", Use.DATA_OPEN,
                "10 university matches tracking+events for board education"));
        add(new Entry("official-sites", "Official league, UEFA and federation sites",
                "Provider terms. Link only",
                "Link: official competition site",
                "https://www.uefa.com/", Use.LINK_ONLY, "official match centre link"));
        // Article/video RSS (24 Dec 2026): publisher-provided feeds,
        // headline + feed summary + link only, opened in-app at the
        // original. Personal-use tier: cached on this device, never
        // redistributed; a paywalled article stays paywalled there.
        add(new Entry("espn", "ESPN Soccer",
                "ESPN RSS terms: display feed content only, link to the full article on espn.com, indicate ESPN provided it, no advertising in feed content (checked 24 Dec 2026)",
                "Headlines: ESPN, via its soccer RSS feed",
                "https://www.espn.com/espn/rss/soccer/news", Use.DATA_PERSONAL,
                "soccer headlines/summaries via publisher RSS, personal use, link back"));
        add(new Entry("coaches-voice", "Coaches' Voice",
                "Publisher RSS + YouTube channel feed; headline/summary/link only, article opened at source",
                "Articles/video: Coaches' Voice",
                "https://www.coachesvoice.com/", Use.DATA_PERSONAL,
                "coaching articles and video headlines via publisher feeds, personal use"));
        add(new Entry("guardian", "The Guardian Football",
                "Publisher RSS; headline/summary/link only, article opened at source",
                "Headlines: The Guardian",
                "https://www.theguardian.com/football", Use.DATA_PERSONAL,
                "football headlines via publisher RSS, personal use"));
        add(new Entry("bbc", "BBC Sport Football",
                "Publisher RSS; headline/summary/link only, article opened at source",
                "Headlines: BBC Sport",
                "https://www.bbc.co.uk/sport/football", Use.DATA_PERSONAL,
                "football headlines via publisher RSS, personal use"));
        add(new Entry("sky", "Sky Sports Football",
                "Publisher RSS; headline/summary/link only, article opened at source",
                "Headlines: Sky Sports",
                "https://www.skysports.com/football", Use.DATA_PERSONAL,
                "football headlines via publisher RSS, personal use"));
        add(new Entry("fifa-plus", "FIFA+",
                "Personal, non-commercial viewing; no API, no embedding, link only",
                "Link: FIFA+ official archive",
                "https://www.fifa.com/fifaplus/", Use.LINK_ONLY,
                "World Cup full-match archive link-out"));
        add(new Entry("uefa-tv", "UEFA.tv",
                "Free with MyUEFA registration; some Premium/geo-restricted; link only, no embedding",
                "Link: UEFA.tv",
                "https://www.uefa.tv/", Use.LINK_ONLY,
                "UCL/UEL/Euro re-runs and highlights link-out"));
        add(new Entry("dfb-play", "DFB Play",
                "Free, no login; rights vary by country; personal viewing, link only",
                "Link: DFB Play",
                "https://www.dfbplay.tv/", Use.LINK_ONLY,
                "DFB-Pokal live/on-demand link-out"));
        add(new Entry("fa-player", "The FA Player",
                "Free with sign-up; content varies by region; link only",
                "Link: The FA Player",
                "https://www.thefa.com/", Use.LINK_ONLY,
                "WSL/Lionesses full replays link-out"));
        add(new Entry("open-meteo", "Open-Meteo",
                "CC BY 4.0, no key for non-commercial use",
                "Weather: Open-Meteo, CC BY 4.0",
                "https://open-meteo.com/", Use.DATA_OPEN,
                "session-planning weather forecast, attribution applies"));
    }

    private static void add(Entry e) {
        ENTRIES.put(e.id, e);
    }

    private MatchSourceRegister() {
    }

    /** The entry for an id, or null when the source is not recorded. */
    static Entry get(String id) {
        return id == null ? null : ENTRIES.get(id);
    }

    /** The entry for an id. Throws when the source has no recorded licence. */
    static Entry require(String id) {
        Entry e = get(id);
        if (e == null) {
            throw new IllegalArgumentException("source not in register, licence not recorded: " + id);
        }
        return e;
    }

    /** Honest shippable-coverage line for search screens; never "any match". */
    static final String COVERAGE_LINE =
            "Personal catalogues: Wyscout 1,941 event matches (CC BY 4.0, no xG), "
            + "IDSSE 7 tracking (CC BY 4.0), SkillCorner 10 tracking (MIT), "
            + "OpenFootball CC0 top-5/Egypt/World Cup/Euro, martj42 CC0 "
            + "internationals since 1872 (year/AFCON/qualifier search), "
            + "OpenLigaDB ODbL German scores incl. 2./3. Liga, "
            + "StatsBomb events and Koora Now fresh Egypt/CAF scores "
            + "(both personal-use only, this device), API-Football with your own "
            + "key, plus matches you import. Still not every match ever played: "
            + "outside these a match is video-only or unavailable with data. "
            + PersonalUsePolicy.LABEL;

    /** Openly licensed only — personal-use sources are never shippable. */
    static boolean isShippable(String id) {
        return "wyscout".equals(id) || "idsse".equals(id) || "skillcorner".equals(id)
                || "openfootball".equals(id) || "openligadb".equals(id)
                || "wikipedia".equals(id) || "wikimedia-commons".equals(id)
                || "martj42".equals(id) || "fivethirtyeight".equals(id)
                || "soccertrack".equals(id) || "open-meteo".equals(id);
    }

    static boolean isPersonalOnly(String id) {
        Entry e = get(id);
        return e != null && e.use == Use.DATA_PERSONAL;
    }

    static List<Entry> all() {
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES.values()));
    }
}
