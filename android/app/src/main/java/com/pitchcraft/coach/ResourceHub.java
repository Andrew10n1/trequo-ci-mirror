package com.pitchcraft.coach;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Resource hub (21 Dec 2026): every other resource usable in this
 * personal, unpublished, non-profit education app, in one guided
 * directory — matches, clips, event/tracking data, stats and guided
 * analysis. Each entry names a source recorded in
 * {@link MatchSourceRegister} with its tier (open / personal-use
 * on-device / link-only), what it gives, how to use it in Trequo and
 * the next step, so no resource is a dead end.
 *
 * <p>Hard rules encoded here: video is only ever the official
 * player/embed or a link (never downloaded, captured or
 * frame-analysed); personal-use data stays on this device;
 * link-only stats sites are opened, not scraped; a source with no
 * licence grant (Metrica) stays excluded. Pure logic, no Android.
 */
final class ResourceHub {

    enum Category { MATCHES, CLIPS, DATA, STATS, GUIDED }

    /** D-09 honest wiring state, shown on every row. */
    enum Wiring {
        WIRED("Wired in Trequo"),
        NEEDS_KEY("Wired — needs your own key in Settings"),
        USER_FILES("Your files only — nothing bundled or fetched"),
        LINK_ONLY("Link only — opened, not fetched"),
        NOT_YET("Not wired yet — manual/link route only");
        final String label;
        Wiring(String label) { this.label = label; }
    }

    static final class Resource {
        final Category category;
        final String sourceId;
        final String title;
        final String gives;
        final String how;
        final String nextStep;
        final String url;
        final Wiring wiring;

        Resource(Category category, String sourceId, String title, String gives,
                 String how, String nextStep, String url) {
            this(category, sourceId, title, gives, how, nextStep, url, Wiring.LINK_ONLY);
        }

        Resource(Category category, String sourceId, String title, String gives,
                 String how, String nextStep, String url, Wiring wiring) {
            MatchSourceRegister.require(sourceId);
            this.category = category;
            this.sourceId = sourceId;
            this.title = title;
            this.gives = gives;
            this.how = how;
            this.nextStep = nextStep;
            this.url = url;
            this.wiring = wiring == null ? Wiring.LINK_ONLY : wiring;
        }

        String label() {
            return title + " [" + wiring.label + "] — " + gives + ". " + how
                    + " Next: " + nextStep + " "
                    + MatchSourceRegister.require(sourceId).attribution + ". "
                    + PersonalUsePolicy.rowLabel(sourceId);
        }
    }

    private static final List<Resource> ALL = new ArrayList<>();

    static {
        // ---- Matches: fixtures, scores, fresh + archive ----
        add(Category.MATCHES, "openfootball", "OpenFootball catalogues",
                "top-5 + Egypt/Zamalek fresh/previous season, archive on demand by year from 2010/11, World Cups/Euros by year (CC0)",
                "Wired: auto-refresh catalogues in Analyse + Match Search; older seasons load on demand by year.",
                "Pick a match, then import data or find its official video.",
                "https://github.com/openfootball/football.json", Wiring.WIRED);
        add(Category.MATCHES, "openligadb", "OpenLigaDB",
                "near-live German league scores, provisional (ODbL)",
                "Wired: Bundesliga + Champions League/Europa League/DFB-Pokal in the fresh catalogue refresh (provisional).",
                "Use for today/last-night Bundesliga; confirm score officially.",
                "https://www.openligadb.de/", Wiring.WIRED);
        add(Category.MATCHES, "koora", "Koora Now fresh Egypt/CAF/Zamalek",
                "fresh Egypt Premier League, CAF and Zamalek fixtures+scores",
                "Wired: public-page facts fetched on-device, personal use only.",
                "Pick the Zamalek/CAF match, then analyse video-only or import data.",
                "https://koora.now/en/", Wiring.WIRED);
        add(Category.MATCHES, "api-football", "API-Football (your key)",
                "fixtures, line-ups, events, statistics by league/team (free: 2022-2024, 100/day)",
                "Key-gated — wired with your own key in Settings: catalogue picker (Zamalek 1040, Egypt 233, CAF CL 12, AFCON 6) + date search; archive 2022-2024 on free plan, plan blocks shown.",
                "Search Zamalek (team 1040), Egypt (233), CAF CL (12), AFCON (6).",
                "https://www.api-football.com/", Wiring.NEEDS_KEY);
        add(Category.MATCHES, "football-data", "football-data.org (your key)",
                "fixtures/scores for 13 competitions, delayed free tier",
                "Key-gated — wired with your own key in Settings; without a key this "
                        + "route returns no rows and says so (key pending "
                        + "is an owner step, never invented).",
                "Add your free key in Settings, then cross-check a top-5 "
                        + "fixture date/score.",
                "https://www.football-data.org/", Wiring.NEEDS_KEY);
        add(Category.MATCHES, "thesportsdb", "TheSportsDB",
                "teams, players, venues, events, tables, artwork (free key limited, premium fuller)",
                "Artwork client exists in code but no screen route yet — link/manual only today; free search is capped, artwork rights are per record.",
                "Look up a team/venue/player, cache on-device, credit source.",
                "https://www.thesportsdb.com/documentation", Wiring.NOT_YET);
        add(Category.MATCHES, "wikipedia", "Wikipedia / Wikidata",
                "season pages, squads, stadiums, honours, club facts (CC BY-SA / CC0)",
                "Open facts with attribution; prose is not copied wholesale.",
                "Cross-check a season, squad or stadium fact.",
                "https://www.wikidata.org/", Wiring.LINK_ONLY);

        // ---- Clips: official player / embed / link only ----
        add(Category.CLIPS, "youtube", "YouTube official channels",
                "UEFA, FIFA, DFB, FA, Bundesliga, Premier League, LaLiga, Serie A, Ligue 1 highlights and coaching",
                "Search in Match Search step 3 or open a channel; embed only if the video allows it.",
                "Paste a link (free) or search (quota), then tag timestamps in Study.",
                "https://www.youtube.com/", Wiring.WIRED);
        add(Category.CLIPS, "dailymotion", "Dailymotion",
                "public highlight/coaching search, no key for public reads",
                "Open/search; embed only when allow_embed is true.",
                "Use as fallback when YouTube has no embeddable official clip.",
                "https://www.dailymotion.com/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "scorebat", "ScoreBat Video API",
                "structured official highlights by team/competition (free feed: selected matches 7+ days old)",
                "Not wired: needs your free token and a future integration; link only today.",
                "Get a free token, then pull the free feed for a competition.",
                "https://www.scorebat.com/video-api/docs/", Wiring.NOT_YET);
        add(Category.CLIPS, "archive-org", "Internet Archive film",
                "historic matches, newsreels, public-domain/CC football film",
                "Search is free; licence is per item — check it before playback.",
                "Find a historic match film and note its licence.",
                "https://archive.org/advancedsearch.php", Wiring.LINK_ONLY);
        add(Category.CLIPS, "wikimedia-commons", "Wikimedia Commons media",
                "freely licensed training, grassroots and stadium video",
                "Free API; show creator + licence next to the clip.",
                "Find a CC training clip for a lesson.",
                "https://commons.wikimedia.org/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "official-sites", "UEFA / FIFA / DFB / FA sites",
                "official match centres, articles and video pages",
                "Link only: open the original page in-app, never scrape its player.",
                "Open the official match centre for line-ups and report.",
                "https://www.uefa.com/", Wiring.LINK_ONLY);

        // ---- Data: event + tracking for analysis ----
        add(Category.DATA, "statsbomb", "StatsBomb Open Data",
                "events, line-ups and 360 freeze-frames for covered competitions",
                "Wired: catalogue browse (competition + team/year search) + import, personal research. 360 exists only for some matches and is checked per match on import — freeze frames are event data, not tracking.",
                "Import a match and run guided analysis on its events; the import states whether 360 freeze frames exist for it.",
                "https://github.com/hudl/open-data", Wiring.WIRED);
        add(Category.DATA, "statsbomb", "StatsBomb 360 freeze frames (checked per match)",
                "sparse player positions at event moments, visible area only",
                "Wired into StatsBomb import: the three-sixty file is fetched on pick; missing file = events-only, stated. Missing players are not estimated; combined analysis is withheld without freeze frames.",
                "Import a covered match and read the 360 coverage line before any combined claim.",
                "https://github.com/hudl/open-data", Wiring.WIRED);
        add(Category.DATA, "wyscout", "Wyscout Open Data",
                "1,941 event matches: top-5 2017/18, World Cup 2018, Euro 2016 (CC BY 4.0)",
                "Wired: 1,941-match index loads from Analyse catalogue options (figshare matches.zip, cached); events import on pick from the match screen.",
                "Pick a Wyscout match for pass networks and shot maps.",
                "https://doi.org/10.6084/m9.figshare.c.4415000", Wiring.WIRED);
        add(Category.DATA, "idsse", "IDSSE tracking (DFL)",
                "7 Bundesliga matches with tracking + events (CC BY 4.0)",
                "Wired: bundled 250-frame snippets open in the tracking "
                        + "replay (Study > tracking clip); your own tracking "
                        + "file imports there too (clip JSON / CSV). Snippets "
                        + "are windows, not full matches.",
                "Study spacing, pressing and off-ball runs frame by frame.",
                "https://github.com/spoho-datascience/idsse-data", Wiring.WIRED);
        add(Category.DATA, "skillcorner", "SkillCorner Open Data",
                "10 matches with tracking, phases and dynamic events (MIT)",
                "Wired: import UI in Match Search (SkillCorner route below) — "
                        + "pick the match JSON, the tracking JSONL and optionally "
                        + "the dynamic-events and phases CSVs; validated with "
                        + "counted refusals, then replayed in Study > tracking "
                        + "clip. Nothing is bundled or fetched by Trequo "
                        + "(~90 MB per match stays your download); provenance "
                        + "and the MIT licence label travel with the import.",
                "Download one match folder from the repo, tap the SkillCorner "
                        + "import route below, then study off-ball runs and "
                        + "team shape in the tracking replay.",
                "https://github.com/SkillCorner/opendata", Wiring.WIRED);
        add(Category.DATA, "football-data-co-uk", "football-data.co.uk CSVs",
                "32 seasons results, match stats and odds CSVs, private use",
                "Manual download only — its notice bans bots/scrapers/AI training, so Trequo never auto-fetches it.",
                "Download a league CSV yourself and import it for trend analysis.",
                "https://football-data.co.uk/data.php", Wiring.LINK_ONLY);

        // ---- Stats: open, look, compare (link-only unless noted) ----
        add(Category.STATS, "fbref", "FBref",
                "squad/player season stats, shooting, possession, defensive actions",
                "Link only: open the page, compare by eye, note numbers yourself.",
                "Compare two squads' pressing and progression numbers.",
                "https://fbref.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "understat", "Understat",
                "xG, xA and shot maps for top leagues",
                "Link only: open the page; do not scrape its data feeds.",
                "Check whether a team's results match its xG.",
                "https://understat.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "whoscored", "WhoScored",
                "ratings, team styles, strengths/weaknesses",
                "Link only: open the page for a quick opponent read.",
                "Read an opponent's style before planning a session.",
                "https://www.whoscored.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "sofascore", "Sofascore",
                "live scores, line-ups, momentum, player ratings incl. Egypt/CAF",
                "Link only: open the match page; no scraping.",
                "Follow a Zamalek match live, then analyse it here.",
                "https://www.sofascore.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "fotmob", "FotMob",
                "scores, line-ups, xG and shot maps incl. Zamalek/CAF",
                "Link only: open the match page; no scraping.",
                "Check Zamalek line-up and shot map after a match.",
                "https://www.fotmob.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "transfermarkt", "Transfermarkt",
                "squads, market values, transfers, injuries, formations",
                "Link only: open the club/player page.",
                "Check squad depth and injuries before opponent analysis.",
                "https://www.transfermarkt.com/", Wiring.LINK_ONLY);
        add(Category.STATS, "clubelo", "ClubElo",
                "club Elo ratings and history back to 1939 (free CSV API, http only)",
                "Link/manual only in-app because the API is http; use ratings as a strength prior.",
                "Compare two clubs' Elo before a guided prediction.",
                "http://clubelo.com/", Wiring.LINK_ONLY);

        // ---- Guided analysis: workflows, not dead ends ----
        add(Category.GUIDED, "statsbomb", "Guided match analysis",
                "question, evidence, freeze-frames, commit, reveal, transfer",
                "Built in: import StatsBomb/Wyscout data, then Guided Analysis walks each phase.",
                "Start with one question: how did they progress through midfield?",
                "https://github.com/hudl/open-data", Wiring.WIRED);
        add(Category.GUIDED, "youtube", "Guided clip study",
                "watch, pause at timestamps, tag, compare, decide",
                "Built in: official video + native notes/board beside it, never over it.",
                "Tag three moments: build-up, press trigger, final-third entry.",
                "https://www.youtube.com/", Wiring.WIRED);
        add(Category.GUIDED, "koora", "Zamalek / CAF weekly loop",
                "fresh fixture, official clip, stats cross-check, session idea",
                "Koora fresh score, YouTube/FotMob/Sofascore cross-check, then plan one drill.",
                "After the next Zamalek match, write one coaching point and one drill.",
                "https://koora.now/en/", Wiring.WIRED);
        add(Category.GUIDED, "understat", "xG reality check",
                "result vs xG, shot quality, finishing variance",
                "Open Understat/FBref, compare with the score, explain the gap honestly.",
                "Pick one match where the score lied and say why.",
                "https://understat.com/", Wiring.LINK_ONLY);
        add(Category.GUIDED, "clubelo", "Strength prior check",
                "Elo gap, home edge, expected result range with uncertainty",
                "Use ClubElo as a prior, never as a certain prediction.",
                "Rate both teams, then state a range, not a single score.",
                "http://clubelo.com/", Wiring.LINK_ONLY);
        add(Category.MATCHES, "sportmonks", "Sportmonks (your key)",
                "fixtures, line-ups, stats; free plan 4 rotating leagues, xG paid add-on",
                "Not wired: no in-app integration. Link only; top-5 permanently needs paid league slots.",
                "Test one free league, then decide if paid xG is worth it.",
                "https://www.sportmonks.com/football-api/free-plan/", Wiring.NOT_YET);
        add(Category.MATCHES, "martj42", "International results archive",
                "men's internationals since 1872 incl. World Cup/Euros/AFCON/qualifiers/friendlies (CC0)",
                "Wired: put a year in Match Search (\"Egypt 2019\") for that year's internationals, or search AFCON/qualifiers/international for the recent slice; only the slice is cached on-device.",
                "Build an Egypt/AFCON/World Cup results timeline, then find the official video.",
                "https://github.com/martj42/international_results", Wiring.WIRED);
        add(Category.MATCHES, "fjelstul", "Fjelstul World Cup Database",
                "World Cup matches, goals, bookings, squads 1930-2022",
                "Personal use, attribution, share-alike caution; on-device only.",
                "Study one World Cup squad/line-up history.",
                "https://www.worldcups.ai/data", Wiring.LINK_ONLY);
        add(Category.CLIPS, "highlightly", "Highlightly highlights",
                "highlight embed URLs by match (free league-restricted)",
                "Client + embed verification exist in code but no screen route and the auth header is unverified live — needs your free key; link only today.",
                "Test whether Zamalek/CAF highlights are in your free leagues.",
                "https://highlightly.net/football-api/documentation/highlights/", Wiring.NOT_YET);
        add(Category.GUIDED, "wyscout", "Own xG model",
                "shot quality from location, angle, body part, assist type, pattern",
                "Not built: no own-xG engine in Trequo yet (provider xG only). Future: train on Wyscout CC BY events, separate penalties, report calibration.",
                "Score one match's shots and compare xG with the result.",
                "https://doi.org/10.6084/m9.figshare.c.4415000", Wiring.NOT_YET);
        add(Category.GUIDED, "wyscout", "xT and VAEP action value",
                "expected threat and value of every pass/carry/shot (socceraction SPADL)",
                "Built in: xT grid pooled across imported matches (refuses below "
                        + "5,000 actions / 200 provider-xG shots, counts shown; "
                        + "split-half + jackknife validation when the pool allows); "
                        + "VAEP-style values FITTED on StatsBomb open data (422 matches / 7 groups) "
                        + "(64 matches, holdout-checked) until the on-device "
                        + "refit pipeline earns adoption on held-out matches "
                        + "(6+ matches / 10,000+ actions), ordinal band only, "
                        + "decimals in labelled CSV only.",
                "Rank a midfielder's actions by xT added, then watch the top three.",
                "https://github.com/ML-KULeuven/socceraction", Wiring.WIRED);
        add(Category.GUIDED, "statsbomb", "PPDA and pressing",
                "passes allowed per defensive action, high turnovers, defensive height",
                "Built in: PPDA zone defined once (opponent passes x<=72, defensive "
                        + "actions x>=48, action set stated); providers differ.",
                "Compare pressing intensity before and after a goal.",
                "https://github.com/hudl/open-data", Wiring.WIRED);
        add(Category.GUIDED, "skillcorner", "Pitch control and shape",
                "team length/width, centroid, line heights, off-ball runs from tracking",
                "Built in: velocity-aware time-to-intercept pitch control "
                        + "(Spearman family, ASSUMED constants) over imported "
                        + "tracking, coverage-gated — below 5 observed players "
                        + "per team it refuses a percentage; nearest-player "
                        + "Voronoi is kept only as a labelled baseline, not "
                        + "professional pitch control. Tracking import/viewer "
                        + "is wired (IDSSE snippets + your file); this is not "
                        + "SkillCorner Game Intelligence or GPS truth.",
                "Measure compactness in and out of possession in one sample match.",
                "https://github.com/SkillCorner/opendata", Wiring.WIRED);
        add(Category.DATA, "impect", "IMPECT Bundesliga 2023/24",
                "306 matches events, packing, bypassed opponents, player KPIs",
                "Adapter + converter exist, but import needs a configured converted-files base URL that is not set — link/manual only today, credit IMPECT, never redistribute raw.",
                "Study line-breaking passes and packing in one Bundesliga match.",
                "https://github.com/ImpectAPI/open-data", Wiring.NOT_YET);
        add(Category.STATS, "fivethirtyeight", "SPI ratings archive",
                "attack/defence ratings and match probabilities 2016-2023 (CC BY)",
                "Historical lab only, stopped 2023; rebuild the idea on open results.",
                "Check how well SPI forecasts were calibrated.",
                "https://github.com/fivethirtyeight/data", Wiring.LINK_ONLY);
        add(Category.DATA, "soccertrack", "SoccerTrack v2",
                "10 university matches tracking + ball-action events (CC BY)",
                "Not wired: link/manual only; level is university, video stays out of app.",
                "Replay team shape from tracking coordinates.",
                "https://atomscott.github.io/SoccerTrack-v2/", Wiring.NOT_YET);
        // ---- Registered but previously missing from the hub ----
        add(Category.DATA, "11footy", "11footy event data",
                "shots with coordinates + match events without pass positions (CC BY-NC, personal use)",
                "Wired: imported match by match in Match Search from a downloaded part; shots/goals/cards only, so no pass network or pressing triggers — stated on the import.",
                "Import one match and compare shot quality with the score.",
                "https://github.com/fm-devlab/11footy-dataset", Wiring.WIRED);
        add(Category.CLIPS, "on-sport", "ON Sport full matches (YouTube)",
                "broadcaster's own Zamalek/Egypt full-match uploads",
                "Link only: opened/embedded via the official YouTube player, never downloaded or frame-analysed.",
                "Watch the full Zamalek match, tag timestamps in Study.",
                "https://www.youtube.com/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "fifa-plus", "FIFA+ archive",
                "every World Cup game ever recorded, 2,500+ videos (free, personal viewing)",
                "Link only: no API and no embedding, so the official archive opens in-app; never downloaded.",
                "Watch a historic World Cup match in full, then analyse video-only.",
                "https://www.fifa.com/fifaplus/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "uefa-tv", "UEFA.tv",
                "UCL/UEL/Euro re-runs and post-match highlights (free with MyUEFA registration)",
                "Link only: flagship matches are not live free and some content is Premium/geo-restricted — stated, never circumvented.",
                "Re-watch a Champions League match and tag three moments.",
                "https://www.uefa.tv/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "dfb-play", "DFB Play",
                "DFB-Pokal live and on demand, highlights and archive (free, no login)",
                "Link only: rights vary by country; personal viewing only.",
                "Watch a DFB-Pokal tie and note one session idea.",
                "https://www.dfbplay.tv/", Wiring.LINK_ONLY);
        add(Category.CLIPS, "fa-player", "The FA Player",
                "WSL full replays, Women's FA Cup, Lionesses (free with sign-up)",
                "Link only: content varies by region; personal viewing only.",
                "Watch a full WSL replay for pressing/build-up study.",
                "https://www.thefa.com/", Wiring.LINK_ONLY);
        // ---- Articles: publisher RSS wired in the coaching feed ----
        add(Category.GUIDED, "coaches-voice", "Coaches' Voice articles + video",
                "coaching analysis articles and video headlines",
                "Wired: publisher RSS + YouTube channel feed in the coaching feed; headline/summary cached on-device, article opens in-app at the source.",
                "Read one analysis, then plan the drill it suggests.",
                "https://www.coachesvoice.com/", Wiring.WIRED);
        add(Category.GUIDED, "espn", "ESPN Soccer headlines",
                "global soccer headlines and summaries",
                "Wired: ESPN soccer RSS in the coaching feed under its RSS terms (feed content only, link back, ESPN credited).",
                "Scan headlines, open one story in-app, note one coaching point.",
                "https://www.espn.com/soccer/", Wiring.WIRED);
        add(Category.GUIDED, "guardian", "The Guardian Football",
                "football reporting and tactics writing",
                "Wired: publisher RSS in the coaching feed; article opens in-app at the source.",
                "Read one match report against your own notes.",
                "https://www.theguardian.com/football", Wiring.WIRED);
        add(Category.GUIDED, "bbc", "BBC Sport Football",
                "football news, reports and analysis",
                "Wired: publisher RSS in the coaching feed; article opens in-app at the source.",
                "Cross-check a result/report, then analyse the match here.",
                "https://www.bbc.co.uk/sport/football", Wiring.WIRED);
        add(Category.GUIDED, "sky", "Sky Sports Football",
                "football news and reports",
                "Wired: publisher RSS in the coaching feed (football paths only); article opens in-app at the source.",
                "Scan for team news before opponent analysis.",
                "https://www.skysports.com/football", Wiring.WIRED);
        add(Category.GUIDED, "open-meteo", "Open-Meteo weather",
                "hourly temperature, precipitation and wind for session planning (CC BY 4.0, no key)",
                "Registered open source; forecast lookup is link/manual today — no in-app fetch route yet, stated honestly.",
                "Check wind/rain before planning a crossing/finishing session.",
                "https://open-meteo.com/", Wiring.NOT_YET);
    }

    private static void add(Category c, String sourceId, String title, String gives,
                            String how, String nextStep, String url) {
        ALL.add(new Resource(c, sourceId, title, gives, how, nextStep, url));
    }

    private static void add(Category c, String sourceId, String title, String gives,
                            String how, String nextStep, String url, Wiring wiring) {
        ALL.add(new Resource(c, sourceId, title, gives, how, nextStep, url, wiring));
    }

    private ResourceHub() {}

    static List<Resource> all() {
        return Collections.unmodifiableList(ALL);
    }

    static List<Resource> byCategory(Category c) {
        List<Resource> out = new ArrayList<>();
        for (Resource r : ALL) if (r.category == c) out.add(r);
        return out;
    }

    /**
     * Owner-picked-files import routes, rendered separately by match
     * search so each keeps its own licence label and pick flow:
     * Metrica (Phase 2) has no licence, so it can never be a Resource
     * row or a search result — only this route, acknowledgement first.
     * SkillCorner (partial #3) is MIT-registered and wired above, but
     * its ~90 MB/match tracking file is never bundled or fetched, so
     * the import itself is also an owner-picked-files route. The hub
     * must dispatch by route id (see UserImportRoutes.routes()).
     */
    static List<UserImportRoutes.Route> userFileRoutes() {
        List<UserImportRoutes.Route> out = new ArrayList<>();
        for (UserImportRoutes.Route r : UserImportRoutes.routes()) {
            if (r.userFilesOnly) out.add(r);
        }
        return out;
    }

    static String categoryTitle(Category c) {
        switch (c) {
            case MATCHES: return "Matches — fresh and archive";
            case CLIPS: return "Clips — official player only";
            case DATA: return "Data — events and tracking";
            case STATS: return "Stats — compare and cross-check";
            default: return "Guided analysis — workflows";
        }
    }

    /** Search URL for a clip/stats query on a link-only source. */
    static String searchUrl(String sourceId, String query) {
        String q = encode(query == null ? "" : query.trim());
        if (q.isEmpty()) return termsOrHome(sourceId);
        switch (sourceId) {
            case "youtube":
                return "https://www.youtube.com/results?search_query=" + q;
            case "dailymotion":
                return "https://www.dailymotion.com/search/" + q;
            case "archive-org":
                return "https://archive.org/search?query=" + q + "+AND+mediatype%3Amovies";
            case "wikimedia-commons":
                return "https://commons.wikimedia.org/w/index.php?search=" + q + "+filetype%3Avideo";
            case "fbref":
                return "https://fbref.com/en/search/search.fcgi?search=" + q;
            case "transfermarkt":
                return "https://www.transfermarkt.com/schnellsuche/ergebnis/schnellsuche?query=" + q;
            case "wikipedia":
                return "https://en.wikipedia.org/w/index.php?search=" + q;
            default:
                return termsOrHome(sourceId);
        }
    }

    /** Never an empty/dead URL: fall back to the source's hub row. */
    private static String termsOrHome(String sourceId) {
        String terms = MatchSourceRegister.require(sourceId).termsUrl;
        if (terms != null && terms.startsWith("http")) return terms;
        for (Resource r : ALL) if (r.sourceId.equals(sourceId)) return r.url;
        return "https://www.uefa.com/";
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return s.replace(" ", "%20");
        }
    }
}
