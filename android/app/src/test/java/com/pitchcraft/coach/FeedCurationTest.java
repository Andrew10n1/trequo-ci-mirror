package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/* Lane 7 (12 Dec 2026): curation is mechanical, so it is fully testable — date parsing,
   dedup, tags, relevance, ranking, and the honesty of the reason line. Robolectric
   because the JSON bridge touches org.json (android.jar stubs throw otherwise). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedCurationTest {

    private static final long NOW = 1797076800000L; // 12 Dec 2026, 12:00 UTC

    // German residual5: generated feed text takes caller-supplied labels;
    // EN labels reproduce the old hardcoded wording byte-identical.
    private static FeedCuration.Labels enLabels() {
        java.util.Map<String, String> tags = new java.util.HashMap<>();
        for (String id : new String[] {"pressing", "build-up", "defending",
                "transitions", "set pieces", "goalkeeping", "analysis",
                "session design", "leadership", "youth development",
                "match management", "recruitment", "general"}) tags.put(id, id);
        java.util.Map<String, String> axes = new java.util.HashMap<>();
        for (String id : new String[] {"observation", "interpretation",
                "falsification", "principle"}) axes.put(id, id);
        return new FeedCuration.Labels("today", "just now", "%1$dm ago",
                "%1$dh ago", "%1$dd ago", "For your %1$s work",
                "Exercises %1$s \u00b7 %2$s", "Feed", java.util.Locale.UK, tags, axes);
    }

    private static FeedCuration.Labels deLabels() {
        java.util.Map<String, String> tags = new java.util.HashMap<>();
        tags.put("pressing", "Pressing");
        tags.put("analysis", "Analyse");
        java.util.Map<String, String> axes = new java.util.HashMap<>();
        axes.put("falsification", "Falsifikation");
        return new FeedCuration.Labels("heute", "gerade eben", "vor %1$d Min.",
                "vor %1$d Std.", "vor %1$d T.", "F\u00fcr deine %1$s-Arbeit",
                "Trainiert %1$s \u00b7 %2$s", "Feed", java.util.Locale.GERMAN, tags, axes);
    }

    private static FeedCuration.Item item(String title, String link, String sourceId,
                                          String summary, long dateMs) {
        List<String> tags = FeedCuration.tagsFor(title, summary);
        return new FeedCuration.Item(title, link, sourceId, sourceId, summary, "", "",
                dateMs, tags, FeedCuration.relevanceOf(sourceId, title, summary, tags));
    }

    @Test public void parsesRfc822AndAtomDates() {
        assertTrue(FeedCuration.parseDateMs("Sat, 12 Dec 2026 10:00:00 GMT") > 0);
        assertTrue(FeedCuration.parseDateMs("Sat, 12 Dec 2026 10:00:00 +0000") > 0);
        assertTrue(FeedCuration.parseDateMs("2026-12-12T10:00:00+00:00") > 0);
        assertTrue(FeedCuration.parseDateMs("2026-12-12T10:00:00Z") > 0);
        assertEquals(FeedCuration.parseDateMs("Sat, 12 Dec 2026 10:00:00 GMT"),
                FeedCuration.parseDateMs("2026-12-12T10:00:00Z"));
        assertEquals(0, FeedCuration.parseDateMs(""));
        assertEquals(0, FeedCuration.parseDateMs(null));
        assertEquals(0, FeedCuration.parseDateMs("not a date"));
    }

    @Test public void ageLabelsAreHonest() {
        assertEquals("just now", FeedCuration.ageLabel(NOW - 60000, NOW, enLabels()));
        assertEquals("2h ago", FeedCuration.ageLabel(NOW - 2 * 3600000L, NOW, enLabels()));
        assertEquals("3d ago", FeedCuration.ageLabel(NOW - 3 * 86400000L, NOW, enLabels()));
        assertEquals("", FeedCuration.ageLabel(0, NOW, enLabels()));
    }

    @Test public void tagsComeFromLiteralKeywords() {
        assertTrue(FeedCuration.tagsFor("The counter-press explained", "")
                .contains("pressing"));
        assertTrue(FeedCuration.tagsFor("Set piece routines", "corner drills")
                .contains("set pieces"));
        assertTrue(FeedCuration.tagsFor("Transfer gossip round-up", "").isEmpty()
                || FeedCuration.tagsFor("Transfer gossip round-up", "").contains("recruitment"));
        assertTrue(FeedCuration.tagsFor("Match report: late winner", "a dramatic finish")
                .isEmpty());
    }

    @Test public void coachingSourceOutranksGeneralNewsOnRelevance() {
        int cv = FeedCuration.relevanceOf("cv", "Pressing masterclass",
                "coaching analysis of the counter-press", Arrays.asList("pressing"));
        int bbc = FeedCuration.relevanceOf("bbc", "Late winner in thriller",
                "a dramatic finish", Arrays.<String>asList());
        assertTrue(cv > bbc);
    }

    @Test public void dedupAcrossSourcesKeepsFirstCopy() {
        FeedCuration.Item cv = item("Pressing traps explained",
                "https://www.coachesvoice.com/pressing-traps/?utm_source=feed", "cv", "", NOW);
        FeedCuration.Item dupLink = item("Pressing traps explained",
                "https://www.coachesvoice.com/pressing-traps", "gdn", "", NOW);
        FeedCuration.Item dupTitle = item("Pressing traps explained!",
                "https://www.theguardian.com/football/pressing", "gdn", "", NOW);
        FeedCuration.Item other = item("Build-up patterns",
                "https://www.coachesvoice.com/build-up/", "cv", "", NOW);
        List<FeedCuration.Item> out = FeedCuration.dedup(
                Arrays.asList(cv, dupLink, dupTitle, other));
        assertEquals(2, out.size());
        assertEquals("cv", out.get(0).sourceId);
    }

    @Test public void canonicalLinkStripsTracking() {
        assertEquals("example.com/a?x=1",
                FeedCuration.canonicalLink("https://Example.com/a/?utm_medium=rss&x=1#frag"));
    }

    @Test public void rankPrefersRecentCoachingMatchAndExplainsItself() {
        FeedCuration.Item pressing = item("Counter-pressing masterclass",
                "https://www.coachesvoice.com/cp/", "cv",
                "coaching analysis", NOW - 2 * 3600000L);
        FeedCuration.Item gossip = item("Transfer latest",
                "https://www.skysports.com/football/news/1", "sky",
                "who moves where", NOW - 3600000L);
        List<FeedCuration.Item> ranked = FeedCuration.rank(
                Arrays.asList(gossip, pressing),
                new FeedCuration.Context("principle", "pressing track"), NOW, enLabels());
        assertEquals(pressing.title, ranked.get(0).title);
        assertTrue(ranked.get(0).reason.contains("For your pressing work"));
        assertTrue(ranked.get(0).reason.contains("2h ago"));
        // No learner-context claim is made for the non-matching story.
        assertFalse(ranked.get(1).reason.contains("For your"));
    }

    @Test public void rankWithoutContextClaimsNoMatch() {
        FeedCuration.Item a = item("Pressing traps", "https://x.example/a", "cv", "", NOW);
        List<FeedCuration.Item> ranked = FeedCuration.rank(
                Arrays.asList(a), FeedCuration.Context.none(), NOW, enLabels());
        assertFalse(ranked.get(0).reason.contains("For your"));
        assertFalse(ranked.get(0).reason.contains("Exercises"));
    }

    @Test public void weakAxisMatchIsNamed() {
        FeedCuration.Item a = item("Opposition analysis with data",
                "https://x.example/a", "gdn", "expected goals", NOW);
        List<FeedCuration.Item> ranked = FeedCuration.rank(
                Arrays.asList(a), new FeedCuration.Context("falsification", ""), NOW, enLabels());
        assertTrue(ranked.get(0).reason.contains("Exercises falsification"));
    }


    @Test public void germanLabelsGenerateGermanReasonAndAge() {
        assertEquals("gerade eben", FeedCuration.ageLabel(NOW - 60000, NOW, deLabels()));
        assertEquals("vor 2 Std.", FeedCuration.ageLabel(NOW - 2 * 3600000L, NOW, deLabels()));
        FeedCuration.Item a = item("Opposition analysis with data",
                "https://x.example/a", "gdn", "expected goals", NOW - 3600000L);
        List<FeedCuration.Item> ranked = FeedCuration.rank(
                Arrays.asList(a), new FeedCuration.Context("falsification", ""),
                NOW, deLabels());
        assertTrue(ranked.get(0).reason.contains("Trainiert Falsifikation"));
        assertTrue(ranked.get(0).reason.contains("Analyse"));
        assertFalse(ranked.get(0).reason.contains("Exercises"));
    }

    @Test public void jsonBridgeGuardsJsonNull() throws Exception {
        JSONObject o = new JSONObject()
                .put("title", "Pressing").put("link", "https://x.example/a")
                .put("source", "Coaches' Voice").put("sourceId", "cv")
                .put("summary", JSONObject.NULL).put("date", "Sat, 12 Dec 2026 10:00:00 GMT");
        FeedCuration.Item item = FeedCuration.fromJson(o);
        assertEquals("", item.summary); // never the literal "null"
        assertTrue(item.dateMs > 0);
        assertTrue(item.tags.contains("pressing"));
        JSONArray arr = new JSONArray().put(o).put(new JSONObject().put("title", ""));
        assertEquals(1, FeedCuration.fromJsonArray(arr).size());
    }
}
