package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Step 3 of match search: FIND THE OFFICIAL VIDEO — YouTube Data API v3 (5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §3.4).
 *
 * <p>Endpoint + shapes verified live from Google's docs 5 Dec 2026:
 * {@code GET https://youtube.googleapis.com/youtube/v3/search}, params {@code q},
 * {@code type[]=video}, {@code order}, {@code videoEmbeddable=true}, {@code channelId},
 * {@code maxResults}, {@code pageToken}, {@code part=snippet}. Response:
 * {@code {kind: "youtube#searchListResponse", pageInfo: {totalResults, resultsPerPage},
 * items: [{id: {kind: "youtube#video", videoId}, snippet: {publishedAt, channelId, title,
 * description, thumbnails, channelTitle, liveBroadcastContent, publishTime}}]}}.
 * {@code channels.list} gives a channel's uploads playlist
 * ({@code contentDetails.relatedPlaylists.uploads}); {@code playlistItems.list} lists it;
 * {@code videos.list} verifies one id.
 *
 * <p>Quota design (HARD RULE — 10,000 units/day per project): {@code search.list} costs
 * 100 units (~100 searches/day for the whole project); every other read costs 1 unit. So
 * prefer {@code playlistItems.list} (1 unit) on a KNOWN channel's uploads over
 * {@code search.list} (100 units), and let the user paste a video URL directly (0 search
 * units; verify with 1 unit via {@code videos.list}, or free via the existing oEmbed check
 * the app already does on picker open). No live call was made (no key yet) — parsers are
 * tolerant, so a shape drift degrades to "no results", never a crash.
 *
 * <p>30-day rule (YouTube API Services ToS + developer policies): stored API data must be
 * refreshed or deleted within 30 days. Every candidate carries {@code fetchedAtMs};
 * {@link #isExpired} is the check the picker/cache uses.
 *
 * <p>A candidate is offered for embedding only after the existing oEmbed check
 * ({@link StudyMatchVerification}) returns 200 with a non-empty title. An unverified clip
 * is never embedded. Fail soft to "Open in YouTube" when no embeddable official video exists.
 *
 * <p>Keys: never in the binary. They come from {@link ApiKeyStore} (per-user settings) or
 * the search proxy at call time; this class never holds one. URL builders take the key as a
 * parameter and never log it.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner.
 */
final class YouTubeVideoSearch {
    static final String BASE = "https://youtube.googleapis.com/youtube/v3";
    /** search.list costs 100 units; every other read costs 1 unit. */
    static final int QUOTA_SEARCH = 100;
    static final int QUOTA_READ = 1;
    /** Default daily quota per project. */
    static final int DAILY_QUOTA = 10_000;
    /** Stored YouTube API data must be refreshed or deleted within 30 days. */
    static final long MAX_AGE_MS = 30L * 24L * 60L * 60L * 1000L;
    static final int DEFAULT_MAX_RESULTS = 10;

    static final class VideoCandidate {
        String youtubeId = "";
        String title = "";
        String channel = "";
        String channelId = "";
        String publishedAt = "";
        /** Link-out only (FIFA+ / UEFA.tv / DFB Play / FA Player): no YouTube id, never embedded. */
        String linkOutUrl = "";
        String linkOutLabel = "";
        /** Epoch ms the API data was fetched; 0 = unknown (treat as expired). */
        long fetchedAtMs;

        boolean isLinkOut() {
            return youtubeId.isEmpty() && !linkOutUrl.isEmpty();
        }

        /** Embeddable only with a valid id and no link-out. Verification is separate (oEmbed). */
        boolean embeddable() {
            return YouTubeUrl.isValidId(youtubeId) && linkOutUrl.isEmpty();
        }

        String watchUrl() {
            return YouTubeUrl.watchUrl(youtubeId);
        }
    }

    private YouTubeVideoSearch() {
    }

    /** "Arsenal v Chelsea highlights Premier League 2023" — the search query for a fixture. */
    static String queryFor(FixtureSearch.Fixture fixture) {
        if (fixture == null || fixture.homeTeam.isEmpty() || fixture.awayTeam.isEmpty()) return "";
        String q = fixture.homeTeam + " v " + fixture.awayTeam + " highlights"
                + (fixture.competition.isEmpty() ? "" : " " + fixture.competition)
                + (fixture.season.isEmpty() ? "" : " " + fixture.season);
        return q;
    }

    /** search.list URL (100 units). Key is appended by the caller; never stored here. */
    static String searchUrl(String query, String channelId, int maxResults, String pageToken, String apiKey) {
        StringBuilder sb = new StringBuilder(BASE + "/search?part=snippet&type=video"
                + "&videoEmbeddable=true&order=relevance&maxResults="
                + Math.max(1, Math.min(50, maxResults)));
        sb.append("&q=").append(encode(query == null ? "" : query));
        if (channelId != null && !channelId.isEmpty()) sb.append("&channelId=").append(encode(channelId));
        if (pageToken != null && !pageToken.isEmpty()) sb.append("&pageToken=").append(encode(pageToken));
        if (apiKey != null && !apiKey.isEmpty()) sb.append("&key=").append(encode(apiKey));
        return sb.toString();
    }

    /** channels.list URL (1 unit): resolves a channel's uploads playlist id. */
    static String channelsUrl(String channelId, String apiKey) {
        StringBuilder sb = new StringBuilder(BASE + "/channels?part=contentDetails&id=" + encode(channelId));
        if (apiKey != null && !apiKey.isEmpty()) sb.append("&key=").append(encode(apiKey));
        return sb.toString();
    }

    /** playlistItems.list URL (1 unit): pages a known channel's uploads. */
    static String playlistItemsUrl(String playlistId, int maxResults, String pageToken, String apiKey) {
        StringBuilder sb = new StringBuilder(BASE + "/playlistItems?part=snippet&playlistId="
                + encode(playlistId) + "&maxResults=" + Math.max(1, Math.min(50, maxResults)));
        if (pageToken != null && !pageToken.isEmpty()) sb.append("&pageToken=").append(encode(pageToken));
        if (apiKey != null && !apiKey.isEmpty()) sb.append("&key=").append(encode(apiKey));
        return sb.toString();
    }

    /** videos.list URL (1 unit): verifies one id and reads its title/channel. */
    static String videosUrl(String videoId, String apiKey) {
        StringBuilder sb = new StringBuilder(BASE + "/videos?part=snippet&id=" + encode(videoId));
        if (apiKey != null && !apiKey.isEmpty()) sb.append("&key=").append(encode(apiKey));
        return sb.toString();
    }

    /** Parses a search.list response. Only kind youtube#video with a valid id is kept. */
    static List<VideoCandidate> parseSearch(String json, long fetchedAtMs) {
        List<VideoCandidate> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json.trim());
            JSONArray items = root.optJSONArray("items");
            if (items == null) return out;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                JSONObject id = item.optJSONObject("id");
                if (id == null || !"youtube#video".equals(id.optString("kind", ""))) continue;
                String videoId = id.optString("videoId", "");
                if (!YouTubeUrl.isValidId(videoId)) continue;
                out.add(candidateFromSnippet(item.optJSONObject("snippet"), videoId, fetchedAtMs));
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Parses a channels.list response: the uploads playlist id, or "" when absent. */
    static String parseUploadsPlaylistId(String json) {
        if (json == null || json.trim().isEmpty()) return "";
        try {
            JSONObject root = new JSONObject(json.trim());
            JSONArray items = root.optJSONArray("items");
            if (items == null || items.length() == 0) return "";
            JSONObject first = items.optJSONObject(0);
            if (first == null) return "";
            JSONObject details = first.optJSONObject("contentDetails");
            if (details == null) return "";
            JSONObject playlists = details.optJSONObject("relatedPlaylists");
            if (playlists == null) return "";
            return playlists.optString("uploads", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** Parses a playlistItems.list response (a channel's uploads, 1 unit a page). */
    static List<VideoCandidate> parsePlaylistItems(String json, long fetchedAtMs) {
        List<VideoCandidate> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json.trim());
            JSONArray items = root.optJSONArray("items");
            if (items == null) return out;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                JSONObject snippet = item.optJSONObject("snippet");
                if (snippet == null) continue;
                JSONObject resource = snippet.optJSONObject("resourceId");
                if (resource == null || !"youtube#video".equals(resource.optString("kind", ""))) continue;
                String videoId = resource.optString("videoId", "");
                if (!YouTubeUrl.isValidId(videoId)) continue;
                out.add(candidateFromSnippet(snippet, videoId, fetchedAtMs));
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Parses a videos.list response for one id; null when the video is absent. */
    static VideoCandidate parseVideo(String json, long fetchedAtMs) {
        List<VideoCandidate> all = parseSearchVideos(json, fetchedAtMs);
        return all.isEmpty() ? null : all.get(0);
    }

    private static List<VideoCandidate> parseSearchVideos(String json, long fetchedAtMs) {
        List<VideoCandidate> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json.trim());
            JSONArray items = root.optJSONArray("items");
            if (items == null) return out;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                String videoId = item.optString("id", "");
                if (!YouTubeUrl.isValidId(videoId)) continue;
                out.add(candidateFromSnippet(item.optJSONObject("snippet"), videoId, fetchedAtMs));
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    private static VideoCandidate candidateFromSnippet(JSONObject snippet, String videoId, long fetchedAtMs) {
        VideoCandidate c = new VideoCandidate();
        c.youtubeId = videoId;
        c.fetchedAtMs = fetchedAtMs;
        if (snippet != null) {
            c.title = snippet.optString("title", "");
            c.channel = snippet.optString("channelTitle", "");
            c.channelId = snippet.optString("channelId", "");
            c.publishedAt = snippet.optString("publishedAt", "");
        }
        return c;
    }

    /** Next page token of a search/playlist response, or "" when there is none. */
    static String nextPageToken(String json) {
        if (json == null || json.trim().isEmpty()) return "";
        try {
            return new JSONObject(json.trim()).optString("nextPageToken", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** True when stored API data is older than the 30-day rule (or has no fetch time). */
    static boolean isExpired(long fetchedAtMs, long nowMs) {
        if (fetchedAtMs <= 0) return true;
        return nowMs - fetchedAtMs > MAX_AGE_MS;
    }

    /** Units left today from the daily quota after the given spend. Never negative. */
    static int quotaLeft(int usedUnits) {
        return Math.max(0, DAILY_QUOTA - Math.max(0, usedUnits));
    }

    private static String encode(String s) {
        if (s == null) return "";
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }
}
