package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * TheSportsDB — artwork only. Team badges, logos, banners, fanart, event
 * posters/thumbs and league badges for the match/study screens.
 *
 * Verified live 5 Dec 2026 against the provider's own docs
 * ({@code https://www.thesportsdb.com/free_sports_api}) and the live V1 API:
 * <ul>
 *   <li>Free V1 API, key in the URL path:
 *       {@code https://www.thesportsdb.com/api/v1/json/123/searchteams.php?t=Arsenal}.
 *       The current free key is {@code 123} (the docs page says so verbatim;
 *       the older key {@code 3} is also cited in community write-ups).</li>
 *   <li>Free limit: <b>30 requests/minute</b>. Results are capped on the free
 *       key (team search returns 1 team). V2 is Patreon-only and is NOT used.</li>
 *   <li>Live spot-checks 5 Dec 2026 (HTTP 200 throughout):
 *       {@code searchteams.php?t=Arsenal} → Arsenal, idTeam 133604, Emirates
 *       Stadium; {@code searchevents.php?e=Arsenal_vs_Chelsea&s=2024-2025} →
 *       Arsenal 1-0 Chelsea, 2025-03-16; an unknown event returns HTTP 200
 *       with {@code {"event":null}}.</li>
 *   <li>Field names verified against the live payloads — note the corrections
 *       to the usual guesses: the team badge is {@code strBadge} (NOT
 *       {@code strTeamBadge}, which does not exist), the logo is
 *       {@code strLogo}, fanart is {@code strFanart1}–{@code strFanart4},
 *       banner {@code strBanner}. There is NO stadium-photo field on the team
 *       object (only the stadium name {@code strStadium}) — stadium photos are
 *       therefore NOT offered here. The event carries {@code strPoster},
 *       {@code strThumb}, {@code strHomeTeamBadge}, {@code strAwayTeamBadge},
 *       {@code strLeagueBadge} and {@code strVideo}.</li>
 *   <li>{@code strVideo} on an event is a YouTube URL on the free key in the
 *       live check — but the docs list YouTube highlight links as a premium
 *       feature, so it is treated as an unverified link-out candidate: it must
 *       pass {@link HighlightVerification#decideUrl(String, boolean)} and is
 *       never auto-embedded.</li>
 * </ul>
 *
 * ARTWORK ONLY — never use this source for match data: it is capped,
 * crowd-sourced and late. The public test key {@code 123} is published in the
 * provider's own docs and is not a secret; a premium key must never be shipped
 * in the app binary (Coach K proxy pattern).
 */
public final class SportsDbArtworkClient {

    public static final String BASE_URL = "https://www.thesportsdb.com/api/v1/json";

    /** Public test key, published in the provider's own free-API docs. Not a secret. */
    public static final String FREE_KEY = "123";

    /** Free tier: 30 requests/minute. */
    public static final int FREE_REQUESTS_PER_MINUTE = 30;
    /** Minimum gap between calls if the caller serialises through one client. */
    public static final long MIN_INTERVAL_MS = 60_000L / FREE_REQUESTS_PER_MINUTE;

    private final HttpGet http;
    private final String apiKey;

    public SportsDbArtworkClient(HttpGet http) {
        this(http, FREE_KEY);
    }

    public SportsDbArtworkClient(HttpGet http, String apiKey) {
        if (http == null) throw new IllegalArgumentException("http must not be null");
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("apiKey must not be blank");
        }
        this.http = http;
        this.apiKey = apiKey;
    }

    // ---- URL builders (pure, unit-testable, no network) ----

    public String urlSearchTeam(String teamName) {
        return BASE_URL + "/" + apiKey + "/searchteams.php?t=" + encode(teamName);
    }

    public String urlLookupTeam(String teamId) {
        return BASE_URL + "/" + apiKey + "/lookupteam.php?id=" + encode(teamId);
    }

    public String urlSearchEvents(String eventTitle) {
        return BASE_URL + "/" + apiKey + "/searchevents.php?e=" + encode(eventTitle);
    }

    public String urlSearchEvents(String eventTitle, String season) {
        return BASE_URL + "/" + apiKey + "/searchevents.php?e=" + encode(eventTitle)
                + "&s=" + encode(season);
    }

    public String urlSearchEvents(String eventTitle, String season, String date) {
        return BASE_URL + "/" + apiKey + "/searchevents.php?e=" + encode(eventTitle)
                + "&s=" + encode(season) + "&d=" + encode(date);
    }

    public String urlSearchFilename(String filename) {
        return BASE_URL + "/" + apiKey + "/searchfilename.php?e=" + encode(filename);
    }

    public String urlLookupLeague(String leagueId) {
        return BASE_URL + "/" + apiKey + "/lookupleague.php?id=" + encode(leagueId);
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

    /** First team matching the name (free key returns at most 1); null when none. */
    public TeamArtwork fetchTeam(String teamName) throws IOException {
        return parseTeam(http.get(urlSearchTeam(teamName)));
    }

    public TeamArtwork fetchTeamById(String teamId) throws IOException {
        return parseTeam(http.get(urlLookupTeam(teamId)));
    }

    /** First event matching the title/season; null when none. */
    public EventArtwork fetchEvent(String eventTitle, String season) throws IOException {
        return parseEvent(http.get(urlSearchEvents(eventTitle, season)));
    }

    // ---- Response model ----

    /** Artwork for one team. Every URL is "" when the provider has none. */
    public static final class TeamArtwork {
        public final String teamId;
        public final String teamName;
        public final String badgeUrl;
        public final String logoUrl;
        public final String bannerUrl;
        public final List<String> fanartUrls;
        public final String stadiumName;

        TeamArtwork(String teamId, String teamName, String badgeUrl, String logoUrl,
                    String bannerUrl, List<String> fanartUrls, String stadiumName) {
            this.teamId = teamId == null ? "" : teamId;
            this.teamName = teamName == null ? "" : teamName;
            this.badgeUrl = badgeUrl == null ? "" : badgeUrl;
            this.logoUrl = logoUrl == null ? "" : logoUrl;
            this.bannerUrl = bannerUrl == null ? "" : bannerUrl;
            this.fanartUrls = fanartUrls == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(fanartUrls));
            this.stadiumName = stadiumName == null ? "" : stadiumName;
        }
    }

    /** Artwork for one event (match). Every URL is "" when the provider has none. */
    public static final class EventArtwork {
        public final String eventId;
        public final String eventName;
        public final String homeBadgeUrl;
        public final String awayBadgeUrl;
        public final String leagueBadgeUrl;
        public final String posterUrl;
        public final String thumbUrl;
        /**
         * The provider's video link for this event (a YouTube URL in the live
         * check). Unverified link-out candidate only — see the class Javadoc.
         */
        public final String videoUrl;

        EventArtwork(String eventId, String eventName, String homeBadgeUrl,
                     String awayBadgeUrl, String leagueBadgeUrl, String posterUrl,
                     String thumbUrl, String videoUrl) {
            this.eventId = eventId == null ? "" : eventId;
            this.eventName = eventName == null ? "" : eventName;
            this.homeBadgeUrl = homeBadgeUrl == null ? "" : homeBadgeUrl;
            this.awayBadgeUrl = awayBadgeUrl == null ? "" : awayBadgeUrl;
            this.leagueBadgeUrl = leagueBadgeUrl == null ? "" : leagueBadgeUrl;
            this.posterUrl = posterUrl == null ? "" : posterUrl;
            this.thumbUrl = thumbUrl == null ? "" : thumbUrl;
            this.videoUrl = videoUrl == null ? "" : videoUrl;
        }
    }

    /**
     * A tiny client-side throttle for the 30 req/min free limit: at most one
     * call per {@link #MIN_INTERVAL_MS}. No threads, no sleep — the caller
     * decides what to do when a call is refused (skip, queue, or fail soft).
     */
    public static final class Throttle {
        private long lastCallMs = Long.MIN_VALUE;

        public boolean tryAcquire(long nowMs) {
            if (lastCallMs != Long.MIN_VALUE && nowMs - lastCallMs < MIN_INTERVAL_MS) {
                return false;
            }
            lastCallMs = nowMs;
            return true;
        }
    }

    // ---- Parsing (pure; tests run against real captured payloads) ----

    /** Parses a team response ({@code {"teams":[...]}}); null when no team. */
    public static TeamArtwork parseTeam(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray teams = root.optJSONArray("teams");
            if (teams == null || teams.length() == 0) return null;
            JSONObject t = teams.optJSONObject(0);
            if (t == null) return null;
            List<String> fanart = new ArrayList<>();
            for (int i = 1; i <= 4; i++) {
                String f = t.optString("strFanart" + i, "");
                if (!f.isEmpty()) fanart.add(f);
            }
            return new TeamArtwork(
                    t.optString("idTeam", ""),
                    t.optString("strTeam", ""),
                    t.optString("strBadge", ""),
                    t.optString("strLogo", ""),
                    t.optString("strBanner", ""),
                    fanart,
                    t.optString("strStadium", ""));
        } catch (Exception e) {
            return null;
        }
    }

    /** Parses all teams in a response (premium returns more than one; free caps at 1). */
    public static List<TeamArtwork> parseTeams(String json) {
        List<TeamArtwork> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray teams = root.optJSONArray("teams");
            for (int i = 0; teams != null && i < teams.length(); i++) {
                JSONObject t = teams.optJSONObject(i);
                if (t == null) continue;
                String single = new JSONObject().put("teams", new JSONArray().put(t)).toString();
                TeamArtwork a = parseTeam(single);
                if (a != null) out.add(a);
            }
        } catch (Exception e) {
            return out;
        }
        return out;
    }

    /** Parses an event response ({@code {"event":[...]}}); null when no event. */
    public static EventArtwork parseEvent(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray events = root.optJSONArray("event");
            if (events == null || events.length() == 0) return null;
            JSONObject e = events.optJSONObject(0);
            if (e == null) return null;
            return new EventArtwork(
                    e.optString("idEvent", ""),
                    e.optString("strEvent", ""),
                    e.optString("strHomeTeamBadge", ""),
                    e.optString("strAwayTeamBadge", ""),
                    e.optString("strLeagueBadge", ""),
                    e.optString("strPoster", ""),
                    e.optString("strThumb", ""),
                    e.optString("strVideo", ""));
        } catch (Exception e) {
            return null;
        }
    }
}
