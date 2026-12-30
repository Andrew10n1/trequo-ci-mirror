package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Highlightly — highlight video links bundled with fixtures, in one REST API.
 *
 * Verified live 5 Dec 2026 against the provider's own docs,
 * {@code https://highlightly.net/football-api/documentation/highlights/}
 * (docs updated 2026-09-27):
 * <ul>
 *   <li>Highlights endpoint {@code GET https://soccer.highlightly.net/highlights}
 *       (All Sports API: {@code https://sports.highlightly.net/football/highlights}).
 *       Refresh once a minute; pagination {@code limit}/{@code offset}, up to 40
 *       per page; at least one primary query parameter is required.</li>
 *   <li>Response fields verified from the docs: {@code id, type, imgUrl, title,
 *       description, url, embedUrl, match{id, round, date, country, homeTeam,
 *       awayTeam, league, state, score}, channel, source, category, pagination,
 *       plan{tier, message}}. {@code type} is {@code VERIFIED} or
 *       {@code UNVERIFIED}; {@code source} is e.g. {@code youtube, twitter,
 *       reddit, espn}; {@code category} is e.g. {@code match-highlights,
 *       goal-clip, post-match-content, press-conference}.</li>
 *   <li>Free plan: <b>100 requests/day per sport, no card</b>. Highlights on the
 *       free plan come ONLY from the league list in {@link #FREE_LEAGUE_NAMES}
 *       (copied verbatim from the docs page) — no Premier League, La Liga,
 *       Bundesliga, Serie A, Ligue 1 or Champions League on free.</li>
 *   <li>Geo restrictions: {@code GET .../highlights/geo-restrictions/{id}},
 *       refresh once an hour — <b>NOT available on Basic/Free</b>. The app
 *       therefore cannot geo-check on the free plan and must treat an unknown
 *       geo state as "unknown", never as "allowed everywhere"
 *       (see {@link HighlightVerification}).</li>
 *   <li>Auth in every docs example is the header {@code x-rapidapi-key}. The
 *       direct highlightly.net route and the RapidAPI route share one key per
 *       the provider's docs; which header the direct route expects was NOT
 *       verified live (no key was available in this lane), so the header name
 *       is a constructor parameter — see NOTES.md.</li>
 * </ul>
 *
 * The API key is supplied by the caller (Coach K proxy pattern / user settings).
 * It is never logged, never stored in this class's output, and never shipped in
 * the app binary. This class only ever calls the highlights and geo-restrictions
 * endpoints — fixtures/standings come from OpenLigaDB, not from here.
 */
public final class HighlightlyClient {

    public static final String SOCCER_BASE_URL = "https://soccer.highlightly.net";
    public static final String ALL_SPORTS_BASE_URL = "https://sports.highlightly.net/football";

    /** Free tier: 100 requests/day per sport, no card. */
    public static final int FREE_REQUESTS_PER_DAY = 100;
    /** Pagination cap per the docs. */
    public static final int MAX_PAGE_SIZE = 40;

    /**
     * Leagues whose highlights the free plan returns, copied verbatim from the
     * provider's highlights docs page (updated 2026-09-27). Anything not in
     * this set needs a Pro plan or higher.
     */
    public static final Set<String> FREE_LEAGUE_NAMES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(
                    "Liga I", "Superettan", "I Liga", "1. SNL", "Premier League",
                    "A Lyga", "Virsliga", "First League", "Premier Soccer League",
                    "Primera División - Apertura", "Primera División", "Veikkausliiga",
                    "Superliga", "Championship", "USL Championship", "USL League One",
                    "Major League Soccer", "Eredivisie", "Süper Lig", "1. Lig",
                    "2. Lig", "Super Cup", "Cup")));

    /**
     * Same free list as (country, league) pairs, country spelled exactly as the
     * docs page spells it — including "Kazahstan" and "Netherland" (their
     * spellings, kept verbatim). "Primera División" appears for Uruguay,
     * Chile and Peru; "Premier League" for Kazahstan and Singapore; "Super Cup"
     * and "Cup" for Turkey.
     */
    public static final Set<String> FREE_LEAGUE_COUNTRIES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(
                    "Romania|Liga I",
                    "Sweden|Superettan",
                    "Poland|I Liga",
                    "Slovenia|1. SNL",
                    "Kazahstan|Premier League",
                    "Lithuania|A Lyga",
                    "Latvia|Virsliga",
                    "Bulgaria|First League",
                    "South Africa|Premier Soccer League",
                    "Singapore|Premier League",
                    "Uruguay|Primera División - Apertura",
                    "Chile|Primera División",
                    "Peru|Primera División",
                    "Finland|Veikkausliiga",
                    "Denmark|Superliga",
                    "England|Championship",
                    "USA|USL Championship",
                    "USA|USL League One",
                    "USA|Major League Soccer",
                    "Netherland|Eredivisie",
                    "Turkey|Süper Lig",
                    "Turkey|1. Lig",
                    "Turkey|2. Lig",
                    "Turkey|Super Cup",
                    "Turkey|Cup")));

    /** Header name used in every docs example (RapidAPI route). Override via constructor. */
    public static final String DEFAULT_KEY_HEADER = "x-rapidapi-key";

    private final HttpGet http;
    private final String baseUrl;
    private final String apiKey;
    private final String keyHeader;

    public HighlightlyClient(HttpGet http, String apiKey) {
        this(http, SOCCER_BASE_URL, apiKey, DEFAULT_KEY_HEADER);
    }

    public HighlightlyClient(HttpGet http, String baseUrl, String apiKey, String keyHeader) {
        if (http == null) throw new IllegalArgumentException("http must not be null");
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Highlightly API key must be supplied by the proxy/settings, never hardcoded");
        }
        this.http = http;
        this.baseUrl = baseUrl == null || baseUrl.isEmpty() ? SOCCER_BASE_URL : baseUrl;
        this.apiKey = apiKey;
        this.keyHeader = keyHeader == null || keyHeader.isEmpty() ? DEFAULT_KEY_HEADER : keyHeader;
    }

    /** True when the free plan returns highlights for this league name (case-insensitive). */
    public static boolean isFreePlanLeague(String leagueName) {
        if (leagueName == null) return false;
        for (String free : FREE_LEAGUE_NAMES) {
            if (free.equalsIgnoreCase(leagueName.trim())) return true;
        }
        return false;
    }

    /**
     * Country+league check — prefer this over the bare-name check. The docs'
     * free list spells the country as "Kazahstan" (their spelling, kept
     * verbatim) and lists the bare name "Premier League" twice (Kazakhstan and
     * Singapore), so a bare name alone cannot tell the English Premier League
     * from the Kazakh one. The Highlight response carries both country and
     * league, so callers have both values.
     */
    public static boolean isFreePlanLeague(String countryName, String leagueName) {
        if (countryName == null || leagueName == null) return false;
        String country = countryName.trim();
        String league = leagueName.trim();
        for (String pair : FREE_LEAGUE_COUNTRIES) {
            int bar = pair.indexOf('|');
            if (bar < 0) continue;
            if (pair.substring(0, bar).equalsIgnoreCase(country)
                    && pair.substring(bar + 1).equalsIgnoreCase(league)) return true;
        }
        return false;
    }

    // ---- URL builders (pure, unit-testable, no network) ----

    public String urlHighlightsByMatch(long matchId) {
        return baseUrl + "/highlights?matchId=" + matchId;
    }

    public String urlHighlightsByMatch(long matchId, int limit, int offset) {
        return urlHighlightsByMatch(matchId)
                + "&limit=" + clampPageSize(limit) + "&offset=" + Math.max(0, offset);
    }

    public String urlHighlightsByDate(String yyyyMmDd) {
        return baseUrl + "/highlights?date=" + encode(yyyyMmDd);
    }

    public String urlHighlightsByLeague(String leagueName) {
        return baseUrl + "/highlights?leagueName=" + encode(leagueName);
    }

    public String urlHighlightsByTeams(String homeTeamName, String awayTeamName) {
        return baseUrl + "/highlights?homeTeamName=" + encode(homeTeamName)
                + "&awayTeamName=" + encode(awayTeamName);
    }

    /** Geo-restrictions for one highlight. NOT available on Basic/Free — callers
     * must expect an error/empty answer on the free plan and handle it. */
    public String urlGeoRestrictions(long highlightId) {
        return baseUrl + "/highlights/geo-restrictions/" + highlightId;
    }

    public static int clampPageSize(int limit) {
        if (limit <= 0) return MAX_PAGE_SIZE;
        return Math.min(limit, MAX_PAGE_SIZE);
    }

    private static String encode(String value) {
        if (value == null) return "";
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }

    // ---- Fetches ----

    /**
     * Fetches highlights for one Highlightly match id. The {@link HttpGet} passed
     * to this client must already carry the API-key header — build it with
     * {@code new UrlConnectionHttpGet(headers)} where headers holds the key
     * (see {@link UrlConnectionHttpGet#UrlConnectionHttpGet(java.util.Map)}).
     * A keyless {@link HttpGet} cannot call this API, by design: keys never
     * travel in code that does not know about them.
     */
    public HighlightsPage fetchHighlightsByMatch(long matchId) throws IOException {
        return parseHighlights(http.get(urlHighlightsByMatch(matchId)));
    }

    public HighlightsPage fetchHighlightsByDate(String yyyyMmDd) throws IOException {
        return parseHighlights(http.get(urlHighlightsByDate(yyyyMmDd)));
    }

    /** Geo check; returns null when the plan does not offer it (Basic/Free) or the call fails. */
    public GeoRestrictions fetchGeoRestrictions(long highlightId) {
        try {
            return parseGeoRestrictions(http.get(urlGeoRestrictions(highlightId)));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Integration seam (5 Dec 2026): one Highlightly clip as a framework
     * {@link YouTubeVideoSearch.VideoCandidate}. The candidate is a LINK-OUT until the
     * embed gate passes: {@code linkOutUrl} is always set to the clip's URL, so
     * {@code embeddable()} is false. The caller must run
     * {@link HighlightVerification#decide} (plus the app's oEmbed check) and only build
     * an embeddable candidate — same id, {@code linkOutUrl} cleared — when the verdict
     * is {@code EMBED_OK}. A Highlightly clip is never embedded on the strength of its
     * own VERIFIED flag alone.
     */
    public static YouTubeVideoSearch.VideoCandidate toCandidate(Highlight highlight,
                                                                long fetchedAtMs) {
        YouTubeVideoSearch.VideoCandidate c = new YouTubeVideoSearch.VideoCandidate();
        if (highlight == null) return c;
        String id = YouTubeUrl.extract(highlight.url);
        c.youtubeId = id == null ? "" : id;
        c.title = highlight.title;
        c.channel = highlight.channel;
        c.linkOutUrl = highlight.url;
        c.linkOutLabel = "Highlightly: " + highlight.title;
        c.fetchedAtMs = fetchedAtMs;
        return c;
    }

    // ---- Response model ----

    /** One highlight clip as Highlightly reports it. */
    public static final class Highlight {
        public final long id;
        /** "VERIFIED", "UNVERIFIED", or "" when the payload says something else. */
        public final String type;
        public final String title;
        public final String description;
        public final String url;
        public final String embedUrl;
        public final String imgUrl;
        /** Aggregation source: "youtube", "twitter", "reddit", "espn", … */
        public final String source;
        public final String channel;
        /** e.g. "match-highlights", "goal-clip", "post-match-content", "other". */
        public final String category;
        public final long matchId;
        public final String matchDate;
        public final String leagueName;
        public final String homeTeam;
        public final String awayTeam;
        public final String scoreCurrent;

        Highlight(long id, String type, String title, String description, String url,
                  String embedUrl, String imgUrl, String source, String channel,
                  String category, long matchId, String matchDate, String leagueName,
                  String homeTeam, String awayTeam, String scoreCurrent) {
            this.id = id;
            this.type = type == null ? "" : type;
            this.title = title == null ? "" : title;
            this.description = description == null ? "" : description;
            this.url = url == null ? "" : url;
            this.embedUrl = embedUrl == null ? "" : embedUrl;
            this.imgUrl = imgUrl == null ? "" : imgUrl;
            this.source = source == null ? "" : source;
            this.channel = channel == null ? "" : channel;
            this.category = category == null ? "" : category;
            this.matchId = matchId;
            this.matchDate = matchDate == null ? "" : matchDate;
            this.leagueName = leagueName == null ? "" : leagueName;
            this.homeTeam = homeTeam == null ? "" : homeTeam;
            this.awayTeam = awayTeam == null ? "" : awayTeam;
            this.scoreCurrent = scoreCurrent == null ? "" : scoreCurrent;
        }

        public boolean isVerified() {
            return "VERIFIED".equalsIgnoreCase(type);
        }

        public boolean isYoutube() {
            return "youtube".equalsIgnoreCase(source);
        }
    }

    /** One page of highlights plus the plan block the API returns. */
    public static final class HighlightsPage {
        public final List<Highlight> highlights;
        public final int totalCount;
        public final int offset;
        public final int limit;
        public final String planTier;
        public final String planMessage;

        HighlightsPage(List<Highlight> highlights, int totalCount, int offset, int limit,
                       String planTier, String planMessage) {
            this.highlights = Collections.unmodifiableList(new ArrayList<>(highlights));
            this.totalCount = totalCount;
            this.offset = offset;
            this.limit = limit;
            this.planTier = planTier == null ? "" : planTier;
            this.planMessage = planMessage == null ? "" : planMessage;
        }
    }

    /** Geo-restriction state for one highlight (paid plans only). */
    public static final class GeoRestrictions {
        public static final String NO_RESTRICTIONS = "No restricitons applied";
        public static final String ALLOWED_ONLY = "Allowed countries restriction";
        public static final String BLOCKED_LIST = "Blocked countries restriction";
        public static final String UNKNOWN = "Unknown restrictions";

        public final String state;
        public final List<String> allowedCountries;
        public final List<String> blockedCountries;
        /** Whether the host permits embedding; null when the payload does not say. */
        public final Boolean embeddable;

        GeoRestrictions(String state, List<String> allowedCountries,
                        List<String> blockedCountries, Boolean embeddable) {
            this.state = state == null ? "" : state;
            this.allowedCountries = allowedCountries == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(allowedCountries));
            this.blockedCountries = blockedCountries == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(blockedCountries));
            this.embeddable = embeddable;
        }

        /** True when a viewer in this ISO 3166 country code may NOT watch the clip. */
        public boolean blocks(String countryCode) {
            if (countryCode == null || countryCode.trim().isEmpty()) return false;
            String cc = countryCode.trim().toUpperCase(java.util.Locale.ROOT);
            if (BLOCKED_LIST.equalsIgnoreCase(state)) return contains(blockedCountries, cc);
            if (ALLOWED_ONLY.equalsIgnoreCase(state)) return !contains(allowedCountries, cc);
            return false;
        }

        private static boolean contains(List<String> codes, String cc) {
            for (String c : codes) {
                if (c != null && cc.equalsIgnoreCase(c.trim())) return true;
            }
            return false;
        }
    }

    // ---- Parsing (pure; the docs example response is a test fixture) ----

    public static HighlightsPage parseHighlights(String json) {
        List<Highlight> out = new ArrayList<>();
        int total = 0;
        int offset = 0;
        int limit = 0;
        String tier = "";
        String message = "";
        if (json == null || json.trim().isEmpty()) {
            return new HighlightsPage(out, total, offset, limit, tier, message);
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray data = root.optJSONArray("data");
            for (int i = 0; data != null && i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                JSONObject match = o.optJSONObject("match");
                JSONObject league = match == null ? null : match.optJSONObject("league");
                JSONObject home = match == null ? null : match.optJSONObject("homeTeam");
                JSONObject away = match == null ? null : match.optJSONObject("awayTeam");
                JSONObject state = match == null ? null : match.optJSONObject("state");
                JSONObject score = state == null ? null : state.optJSONObject("score");
                out.add(new Highlight(
                        o.optLong("id", 0),
                        o.optString("type", ""),
                        o.optString("title", ""),
                        o.optString("description", ""),
                        o.optString("url", ""),
                        o.optString("embedUrl", ""),
                        o.optString("imgUrl", ""),
                        o.optString("source", ""),
                        o.optString("channel", ""),
                        o.optString("category", ""),
                        match == null ? 0 : match.optLong("id", 0),
                        match == null ? "" : match.optString("date", ""),
                        league == null ? "" : league.optString("name", ""),
                        home == null ? "" : home.optString("name", ""),
                        away == null ? "" : away.optString("name", ""),
                        score == null ? "" : score.optString("current", "")));
            }
            JSONObject pagination = root.optJSONObject("pagination");
            if (pagination != null) {
                total = pagination.optInt("totalCount", 0);
                offset = pagination.optInt("offset", 0);
                limit = pagination.optInt("limit", 0);
            }
            JSONObject plan = root.optJSONObject("plan");
            if (plan != null) {
                tier = plan.optString("tier", "");
                message = plan.optString("message", "");
            }
        } catch (Exception e) {
            return new HighlightsPage(out, total, offset, limit, tier, message);
        }
        return new HighlightsPage(out, total, offset, limit, tier, message);
    }

    /** Parses a geo-restrictions response; null when the payload is unreadable. */
    public static GeoRestrictions parseGeoRestrictions(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(json);
            List<String> allowed = strings(o.optJSONArray("allowedCountries"));
            List<String> blocked = strings(o.optJSONArray("blockedCountries"));
            Boolean embeddable = o.has("embeddable") ? o.optBoolean("embeddable") : null;
            return new GeoRestrictions(o.optString("state", ""), allowed, blocked, embeddable);
        } catch (Exception e) {
            return null;
        }
    }

    private static List<String> strings(JSONArray arr) {
        List<String> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
