package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** YouTube Data API v3: parsers, quota constants and the 30-day rule (verified live 5 Dec 2026). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class YouTubeVideoSearchTest {

    static final String SEARCH = "{"
            + "\"kind\":\"youtube#searchListResponse\",\"etag\":\"x\","
            + "\"nextPageToken\":\"CAUQAA\","
            + "\"pageInfo\":{\"totalResults\":2,\"resultsPerPage\":2},"
            + "\"items\":["
            + "{\"kind\":\"youtube#searchResult\",\"id\":{\"kind\":\"youtube#video\",\"videoId\":\"dQw4w9WgXcQ\"},"
            + "\"snippet\":{\"publishedAt\":\"2018-07-15T18:00:00Z\",\"channelId\":\"UC1234567890123456789012\","
            + "\"title\":\"France 4-2 Croatia | Highlights\",\"description\":\"...\","
            + "\"channelTitle\":\"FIFA\",\"liveBroadcastContent\":\"none\",\"publishTime\":\"2018-07-15T18:00:00Z\"}},"
            + "{\"kind\":\"youtube#searchResult\",\"id\":{\"kind\":\"youtube#channel\",\"channelId\":\"UCxxx\"},"
            + "\"snippet\":{\"title\":\"A channel, not a video\"}},"
            + "{\"kind\":\"youtube#searchResult\",\"id\":{\"kind\":\"youtube#video\",\"videoId\":\"short\"},"
            + "\"snippet\":{\"title\":\"Bad id is skipped\"}}"
            + "]}";

    static final String CHANNELS = "{"
            + "\"items\":[{\"contentDetails\":{\"relatedPlaylists\":{\"uploads\":\"UU1234567890123456789012\"}}}]}";

    static final String PLAYLIST = "{"
            + "\"items\":["
            + "{\"snippet\":{\"publishedAt\":\"2018-07-15T18:00:00Z\",\"channelId\":\"UC123\","
            + "\"title\":\"France 4-2 Croatia | Highlights\",\"channelTitle\":\"FIFA\","
            + "\"resourceId\":{\"kind\":\"youtube#video\",\"videoId\":\"dQw4w9WgXcQ\"}}}"
            + "]}";

    static final String VIDEOS = "{"
            + "\"items\":[{\"id\":\"dQw4w9WgXcQ\","
            + "\"snippet\":{\"title\":\"France 4-2 Croatia | Highlights\",\"channelTitle\":\"FIFA\","
            + "\"channelId\":\"UC123\",\"publishedAt\":\"2018-07-15T18:00:00Z\"}}]}";

    @Test
    public void parseSearchKeepsOnlyVideosWithValidIds() {
        List<YouTubeVideoSearch.VideoCandidate> cs = YouTubeVideoSearch.parseSearch(SEARCH, 1000L);
        assertEquals(1, cs.size());
        YouTubeVideoSearch.VideoCandidate c = cs.get(0);
        assertEquals("dQw4w9WgXcQ", c.youtubeId);
        assertEquals("France 4-2 Croatia | Highlights", c.title);
        assertEquals("FIFA", c.channel);
        assertEquals(1000L, c.fetchedAtMs);
        assertTrue(c.embeddable());
        assertFalse(c.isLinkOut());
    }

    @Test
    public void parseUploadsPlaylistId() {
        assertEquals("UU1234567890123456789012", YouTubeVideoSearch.parseUploadsPlaylistId(CHANNELS));
        assertEquals("", YouTubeVideoSearch.parseUploadsPlaylistId("{}"));
        assertEquals("", YouTubeVideoSearch.parseUploadsPlaylistId("nope"));
    }

    @Test
    public void parsePlaylistItems() {
        List<YouTubeVideoSearch.VideoCandidate> cs = YouTubeVideoSearch.parsePlaylistItems(PLAYLIST, 2000L);
        assertEquals(1, cs.size());
        assertEquals("dQw4w9WgXcQ", cs.get(0).youtubeId);
        assertEquals("FIFA", cs.get(0).channel);
    }

    @Test
    public void parseVideoReturnsFirst() {
        YouTubeVideoSearch.VideoCandidate c = YouTubeVideoSearch.parseVideo(VIDEOS, 3000L);
        assertNotNull(c);
        assertEquals("dQw4w9WgXcQ", c.youtubeId);
        assertNull(YouTubeVideoSearch.parseVideo("{\"items\":[]}", 3000L));
    }

    @Test
    public void nextPageToken() {
        assertEquals("CAUQAA", YouTubeVideoSearch.nextPageToken(SEARCH));
        assertEquals("", YouTubeVideoSearch.nextPageToken(VIDEOS));
        assertEquals("", YouTubeVideoSearch.nextPageToken(null));
    }

    @Test
    public void expiryIsThirtyDays() {
        long now = 1_700_000_000_000L;
        assertFalse(YouTubeVideoSearch.isExpired(now - 1000L, now));
        assertTrue(YouTubeVideoSearch.isExpired(now - YouTubeVideoSearch.MAX_AGE_MS - 1, now));
        assertTrue(YouTubeVideoSearch.isExpired(0, now));
        assertEquals(30L * 24L * 60L * 60L * 1000L, YouTubeVideoSearch.MAX_AGE_MS);
    }

    @Test
    public void quotaConstants() {
        assertEquals(100, YouTubeVideoSearch.QUOTA_SEARCH);
        assertEquals(1, YouTubeVideoSearch.QUOTA_READ);
        assertEquals(10_000, YouTubeVideoSearch.DAILY_QUOTA);
        assertEquals(9_900, YouTubeVideoSearch.quotaLeft(100));
        assertEquals(0, YouTubeVideoSearch.quotaLeft(99_999));
        assertEquals(10_000, YouTubeVideoSearch.quotaLeft(-5));
    }

    @Test
    public void queryForFixture() {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.homeTeam = "France";
        f.awayTeam = "Croatia";
        f.competition = "FIFA World Cup";
        f.season = "2018";
        assertEquals("France v Croatia highlights FIFA World Cup 2018",
                YouTubeVideoSearch.queryFor(f));
        assertEquals("", YouTubeVideoSearch.queryFor(null));
    }

    @Test
    public void searchUrlPrefersEmbeddable() {
        String url = YouTubeVideoSearch.searchUrl("France v Croatia highlights", null, 10, null, "KEY");
        assertTrue(url.contains("type=video"));
        assertTrue(url.contains("videoEmbeddable=true"));
        assertTrue(url.contains("maxResults=10"));
    }
}
