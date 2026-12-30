package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/* Lane 7 (12 Dec 2026): fixture RSS/Atom parsing — dates, tags, and the feed's own
   media:thumbnail/enclosure image (never scraped). Robolectric: XmlPullParser + org.json. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingFeedParseTest {

    private static final String RSS =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            + "<rss version=\"2.0\" xmlns:media=\"http://search.yahoo.com/mrss/\">"
            + "<channel><title>Coaches' Voice</title>"
            + "<item><title>Counter-pressing masterclass</title>"
            + "<link>https://www.coachesvoice.com/cp/</link>"
            + "<pubDate>Sat, 12 Dec 2026 10:00:00 GMT</pubDate>"
            + "<description>Coaching analysis of the counter-press.</description>"
            + "<media:thumbnail url=\"https://www.coachesvoice.com/img/cp.jpg\"/>"
            + "</item>"
            + "<item><title>Build-up patterns</title>"
            + "<link>https://www.coachesvoice.com/bu/</link>"
            + "<pubDate>Fri, 11 Dec 2026 09:00:00 GMT</pubDate>"
            + "<description>Playing out from the back.</description>"
            + "<enclosure url=\"https://www.coachesvoice.com/img/bu.png\" type=\"image/png\"/>"
            + "</item>"
            + "<item><title>Insecure image is dropped</title>"
            + "<link>https://www.coachesvoice.com/x/</link>"
            + "<pubDate>Fri, 11 Dec 2026 08:00:00 GMT</pubDate>"
            + "<media:thumbnail url=\"http://insecure.example/x.jpg\"/>"
            + "</item>"
            + "</channel></rss>";

    private static final String ATOM =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            + "<feed xmlns=\"http://www.w3.org/2005/Atom\" "
            + "xmlns:media=\"http://search.yahoo.com/mrss/\">"
            + "<entry><title>Pressing traps | Tactics Explained</title>"
            + "<link href=\"https://www.youtube.com/watch?v=abc123XYZ\"/>"
            + "<published>2026-12-12T08:00:00+00:00</published>"
            + "<summary>How press traps work.</summary>"
            + "<media:thumbnail url=\"https://i.ytimg.com/vi/abc123XYZ/hq.jpg\"/>"
            + "</entry></feed>";

    @Test public void rssParsesDateTagsAndFeedImage() throws Exception {
        JSONArray items = CoachingFeed.parse(
                RSS.getBytes(StandardCharsets.UTF_8), CoachingFeed.SOURCES[0]);
        assertEquals(3, items.length());
        JSONObject first = items.getJSONObject(0);
        assertTrue(first.optLong("dateMs", 0) > 0);
        assertEquals("https://www.coachesvoice.com/img/cp.jpg", first.optString("image"));
        boolean pressing = false;
        JSONArray tags = first.optJSONArray("tags");
        for (int i = 0; tags != null && i < tags.length(); i++) {
            if ("pressing".equals(tags.optString(i))) pressing = true;
        }
        assertTrue(pressing);
        assertEquals("https://www.coachesvoice.com/img/bu.png",
                items.getJSONObject(1).optString("image"));
        // http (non-https) feed image is refused, item itself kept.
        assertFalse(items.getJSONObject(2).has("image"));
    }

    @Test public void atomParsesPublishedAndThumbnail() throws Exception {
        JSONArray items = CoachingFeed.parse(
                ATOM.getBytes(StandardCharsets.UTF_8), CoachingFeed.SOURCES[1]);
        assertEquals(1, items.length());
        JSONObject item = items.getJSONObject(0);
        assertTrue(item.optLong("dateMs", 0) > 0);
        assertEquals("https://i.ytimg.com/vi/abc123XYZ/hq.jpg", item.optString("image"));
    }

    @Test public void curatedCacheDedupsAndSortsNewestFirst() throws Exception {
        JSONArray raw = new JSONArray()
                .put(new JSONObject().put("title", "Old story")
                        .put("link", "https://x.example/old").put("source", "BBC")
                        .put("sourceId", "bbc").put("dateMs", 1000L))
                .put(new JSONObject().put("title", "New story")
                        .put("link", "https://x.example/new?utm_source=rss")
                        .put("source", "Coaches' Voice").put("sourceId", "cv")
                        .put("dateMs", 3000L))
                .put(new JSONObject().put("title", "New story")
                        .put("link", "https://x.example/new").put("source", "Guardian")
                        .put("sourceId", "gdn").put("dateMs", 3000L));
        JSONArray out = CoachingFeed.curatedCache(raw);
        assertEquals(2, out.length());
        assertEquals("New story", out.getJSONObject(0).optString("title"));
        assertEquals("cv", out.getJSONObject(0).optString("sourceId"));
    }
}
