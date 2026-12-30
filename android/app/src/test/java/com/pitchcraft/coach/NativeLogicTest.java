package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NativeLogicTest {
    static final String ATOM = "<?xml version='1.0'?><feed xmlns:yt='http://www.youtube.com/xml/schemas/2015' xmlns:media='http://search.yahoo.com/mrss/' xmlns='http://www.w3.org/2005/Atom'>"
        + "<link rel='self' href='http://www.youtube.com/feeds/videos.xml?channel_id=X'/><title>Coaches' Voice</title>"
        + "<entry><id>yt:video:nEhhsug72GA</id><title>Sean Dyche - Beating a high press</title><link rel='alternate' href='https://www.youtube.com/watch?v=nEhhsug72GA'/>"
        + "<published>2026-11-23T16:27:39+00:00</published><media:group><media:title>Sean Dyche - Beating a high press</media:title><media:description>A masterclass.</media:description></media:group></entry>"
        + "<entry><id>b</id><title>Bad link</title><link rel='alternate' href='http://insecure.example/x'/></entry></feed>";

    static String allText(View v) {
        StringBuilder b = new StringBuilder();
        if (v instanceof TextView) b.append(((TextView) v).getText()).append('\n');
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) b.append(allText(g.getChildAt(i))); }
        return b.toString();
    }

    @Test public void atomParsesYoutubeAndDropsInsecureLinks() throws Exception {
        CoachingFeed.Source s = new CoachingFeed.Source("cvv", "Coaches' Voice (video)", "https://x", "https://y");
        JSONArray items = CoachingFeed.parse(ATOM.getBytes("UTF-8"), s);
        assertEquals(1, items.length());
        assertEquals("https://www.youtube.com/watch?v=nEhhsug72GA", items.getJSONObject(0).getString("link"));
        assertEquals("cvv", items.getJSONObject(0).getString("sourceId"));
        assertTrue(items.getJSONObject(0).getString("title").startsWith("Sean Dyche"));
    }

    @Test public void relevanceKeepsFootballPathsFromGeneralPublishers() {
        CoachingFeed.Source sky = new CoachingFeed.Source("sky", "Sky", "https://x", "https://y");
        CoachingFeed.Source cv = new CoachingFeed.Source("cv", "CV", "https://x", "https://y");
        assertTrue(CoachingFeed.relevantLink(sky, "https://www.skysports.com/football/news/12040/1/x"));
        assertFalse(CoachingFeed.relevantLink(sky, "https://www.skysports.com/rugby-union/news/12040/1/x"));
        assertFalse(CoachingFeed.relevantLink(sky, "https://www.skysports.com/f1/news/12040/1/x"));
        assertTrue(CoachingFeed.relevantLink(cv, "https://learning.coachesvoice.com/cv/x/"));
    }

    @Test public void youtubeIdAndSafeLinks() {
        assertEquals("nEhhsug72GA", ArticleWebActivity.youtubeId("https://www.youtube.com/watch?v=nEhhsug72GA"));
        assertEquals("abc12345", ArticleWebActivity.youtubeId("https://youtu.be/abc12345"));
        assertNull(ArticleWebActivity.youtubeId("https://www.youtube.com/watch?v=<script>"));
        assertNull(ArticleWebActivity.youtubeId("https://evil.example/watch?v=nEhhsug72GA"));
        assertFalse(CoachingFeed.safeArticleLink("javascript:alert(1)"));
        assertFalse(CoachingFeed.safeArticleLink("http://www.bbc.co.uk/x"));
        assertFalse(CoachingFeed.safeArticleLink("file:///etc/passwd"));
        assertFalse(CoachingFeed.safeArticleLink("intent://x#Intent;end"));
        assertTrue(CoachingFeed.safeArticleLink("https://www.bbc.co.uk/sport/football"));
    }

    @Test public void articleActivityRefusesNonHttpsAndShowsHost() {
        Intent bad = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), ArticleWebActivity.class)
            .putExtra(ArticleWebActivity.EXTRA_URL, "javascript:alert(1)");
        org.robolectric.android.controller.ActivityController<ArticleWebActivity> c = Robolectric.buildActivity(ArticleWebActivity.class, bad).create();
        assertTrue(c.get().isFinishing());
        Intent ok = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), ArticleWebActivity.class)
            .putExtra(ArticleWebActivity.EXTRA_URL, "https://www.bbc.co.uk/sport/football/1")
            .putExtra(ArticleWebActivity.EXTRA_TITLE, "A title").putExtra(ArticleWebActivity.EXTRA_SOURCE, "BBC").putExtra(ArticleWebActivity.EXTRA_SUMMARY, "Summary here");
        ArticleWebActivity a = Robolectric.buildActivity(ArticleWebActivity.class, ok).create().get();
        assertFalse(a.isFinishing());
        String t = allText(a.getWindow().getDecorView());
        assertTrue(t, t.contains("www.bbc.co.uk") && t.contains("A title") && t.contains("Summary here") && t.contains("Open in browser"));
    }

    static byte[] res(String n) throws Exception {
        try (java.io.InputStream in = NativeLogicTest.class.getClassLoader().getResourceAsStream(n)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int r;
            while ((r = in.read(b)) > 0) o.write(b, 0, r); return o.toByteArray();
        }
    }

    @Test public void realFeedsParse() throws Exception {
        for (String n : new String[]{"cv", "bbc", "sky"}) {
            CoachingFeed.Source s = new CoachingFeed.Source(n, n, "https://x", "https://y");
            JSONArray items = CoachingFeed.parse(res(n + ".xml"), s);
            System.out.println("FEED " + n + " items=" + items.length() + " first=" + (items.length() > 0 ? items.getJSONObject(0).optString("title") + " | " + items.getJSONObject(0).optString("link") : ""));
            assertTrue(n, items.length() > 0);
            for (int i = 0; i < items.length(); i++) assertTrue(CoachingFeed.safeArticleLink(items.getJSONObject(i).getString("link")));
        }
    }

    @Test public void lessonSituationNotesGatedUntilCritique() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        java.lang.reflect.Method open = MainActivity.class.getDeclaredMethod("openLesson", String.class); open.setAccessible(true);
        open.invoke(a, "a-10"); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        java.lang.reflect.Field step = MainActivity.class.getDeclaredField("lessonStep"); step.setAccessible(true);
        java.lang.reflect.Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true); java.lang.reflect.Method render = show; render.setAccessible(true);
        org.json.JSONObject lesson = a.curriculum.lesson("a-10");
        String read = lesson.getJSONObject("situationScene").getString("read");
        String key = read.substring(0, 40);
        step.setInt(a, 1); show.invoke(a, "lesson"); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        String t1 = allText(a.getWindow().getDecorView());
        System.out.println("STEP1 TEXT:\n" + t1);
        assertFalse("read text visible before answer", t1.contains(key));
        assertFalse(t1.contains("About the situation"));
        assertTrue(t1.contains("Decide first"));
        step.setInt(a, 2); show.invoke(a, "lesson"); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        String t2 = allText(a.getWindow().getDecorView());
        assertTrue("critique lacks notes", t2.contains("About the situation"));
    }

    @Test public void hostileXmlIsRejectedBeforeParsing() throws Exception {
        String[] hostile = {
            "<?xml version='1.0'?><!DOCTYPE feed [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss><channel><item><title>&x;</title><link>https://a.example/x</link></item></channel></rss>",
            "<?xml version='1.0'?><!DOCTYPE feed [<!ENTITY % p SYSTEM 'http://169.254.169.254/latest/'> %p;]><rss><channel><item><title>t</title><link>https://a.example/x</link></item></channel></rss>",
            "<?xml version='1.0'?><!DOCTYPE lolz [<!ENTITY a 'aaaaaaaaaa'><!ENTITY b '&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;'><!ENTITY c '&b;&b;&b;&b;&b;&b;&b;&b;&b;&b;'>]><rss><channel><item><title>&c;</title><link>https://a.example/x</link></item></channel></rss>",
            "<?xml version='1.0'?><!dOcTyPe feed SYSTEM 'http://evil.example/x.dtd'><rss><channel><item><title>t</title><link>https://a.example/x</link></item></channel></rss>",
            "<rss><channel><!ENTITY y 'z'><item><title>t</title><link>https://a.example/x</link></item></channel></rss>"
        };
        CoachingFeed.Source s = new CoachingFeed.Source("h", "h", "https://x", "https://y");
        for (String h : hostile) {
            try { CoachingFeed.parse(h.getBytes("UTF-8"), s); fail("accepted: " + h.substring(0, 60)); }
            catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("not allowed")); }
        }
        String doc = "<?xml version='1.0' encoding='%s'?><!DOCTYPE f [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss><channel><item><title>&x;</title><link>https://a.example/x</link></item></channel></rss>";
        String clean = "<?xml version='1.0' encoding='%s'?><rss><channel><item><title>t</title><link>https://a.example/x</link></item></channel></rss>";
        Object[][] enc = {{"UTF-16LE", false, "UTF-16"}, {"UTF-16BE", false, "UTF-16"}, {"UTF-16", true, "UTF-16"}, {"UTF-32LE", false, "UTF-32"}, {"UTF-8", false, "UTF-16"}, {"UTF-8", false, "EBCDIC"}};
        for (Object[] e : enc) {
            for (String body : new String[]{doc, clean}) {
                byte[] raw = String.format(body, e[2]).getBytes(java.nio.charset.Charset.forName((String) e[0]));
                if ((Boolean) e[1]) { // add BOM for plain UTF-16 (Java writes BE BOM)
                    byte[] withBom = new byte[raw.length]; System.arraycopy(raw, 0, withBom, 0, raw.length); raw = withBom;
                }
                try { CoachingFeed.parse(raw, s); fail("accepted " + e[0] + " declared " + e[2]); }
                catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("not allowed")); }
            }
        }
        // explicit BOMs, UTF-16LE and BE
        byte[] le = concat(new byte[]{(byte) 0xFF, (byte) 0xFE}, String.format(clean, "UTF-16").getBytes("UTF-16LE"));
        byte[] be = concat(new byte[]{(byte) 0xFE, (byte) 0xFF}, String.format(clean, "UTF-16").getBytes("UTF-16BE"));
        for (byte[] b : new byte[][]{le, be}) {
            try { CoachingFeed.parse(b, s); fail("accepted BOM utf-16"); } catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("not allowed")); }
        }
        // ordinary UTF-8 feeds, with and without declaration, and with a UTF-8 BOM, still parse
        assertEquals(1, CoachingFeed.parse(String.format(clean, "UTF-8").getBytes("UTF-8"), s).length());
        assertEquals(1, CoachingFeed.parse("<rss><channel><item><title>t</title><link>https://a.example/x</link></item></channel></rss>".getBytes("UTF-8"), s).length());
        assertEquals(1, CoachingFeed.parse(concat(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, String.format(clean, "utf-8").getBytes("UTF-8")), s).length());
    }

    static byte[] concat(byte[] a, byte[] b) { byte[] r = new byte[a.length + b.length]; System.arraycopy(a, 0, r, 0, a.length); System.arraycopy(b, 0, r, a.length, b.length); return r; }
}
