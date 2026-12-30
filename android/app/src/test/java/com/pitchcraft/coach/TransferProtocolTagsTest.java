package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Principle tags (assets/transfer_principle_tags.json) and the lesson wiring they enable. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TransferProtocolTagsTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** Fixture mirroring the real tags file's shape (scenario + lesson + item tags). */
    private static JSONObject tagsJson() throws Exception {
        return new JSONObject("{"
                + "\"schemaVersion\":1,"
                + "\"scenarios\":{\"press-trigger\":\"pressing-trigger\",\"corner-def\":\"set-piece-defence\"},"
                + "\"lessons\":{\"l2-3\":[\"set-piece-defence\"],\"l1-2\":[\"pressing-trigger\"]},"
                + "\"transferItems\":{\"T-SP-01\":\"set-piece-defence\",\"T-PT-01\":\"pressing-trigger\"}"
                + "}");
    }

    private static String itemJson(String id, String principle) {
        return "{\"id\":\"" + id + "\",\"principle\":\"" + principle + "\",\"siblingOf\":\"s\","
                + "\"matchId\":0,\"minute\":10,\"home\":\"A\",\"away\":\"B\",\"homeScore\":0,\"awayScore\":0,"
                + "\"question\":\"What do you do?\","
                + "\"options\":[{\"id\":\"o-strong\",\"text\":\"Strong.\",\"verdict\":\"strong\",\"why\":\"W.\",\"cost\":\"C.\"},"
                + "{\"id\":\"o-risky\",\"text\":\"Risky.\",\"verdict\":\"risky\",\"why\":\"W.\",\"cost\":\"C.\"}],"
                + "\"checks\":{\"cue\":[\"side-on\"],\"cost\":[\"exposed\"],"
                + "\"change\":[\"support closer\"],\"response\":[\"long ball\"]}}";
    }

    private static void loadBankAndTags() throws Exception {
        TransferProtocol.resetForTests();
        TransferProtocol.resetTagsForTests();
        CanonicalLibrary.resetForTests();
        TransferProtocol.load(new JSONObject("{\"schemaVersion\":1,\"items\":["
                + itemJson("T-SP-01", "set-piece-defence") + ","
                + itemJson("T-SP-02", "set-piece-defence") + ","
                + itemJson("T-PT-01", "pressing-trigger")
                + "]}"));
        TransferProtocol.loadTags(tagsJson());
    }

    private static JSONObject passAttempt(TransferProtocol p, String itemId, long now) {
        return p.record(itemId, "o-strong",
                "The receiver is side-on.",
                "If it fails we are exposed.",
                "With support closer I would drop off.",
                "They would play a long ball.", now);
    }

    @Test public void loadsTagsAndAnswersLookups() throws Exception {
        loadBankAndTags();
        assertEquals(TransferProtocol.State.READY, TransferProtocol.tagsState());
        assertEquals("pressing-trigger", TransferProtocol.principleForScenario("press-trigger"));
        assertEquals("set-piece-defence", TransferProtocol.principleForScenario("corner-def"));
        assertEquals("", TransferProtocol.principleForScenario("unknown-scenario"));
        assertEquals("set-piece-defence", TransferProtocol.principleForLesson("l2-3"));
        assertEquals("", TransferProtocol.principleForLesson("l9-9"));
        List<String> l12 = TransferProtocol.principlesForLesson("l1-2");
        assertEquals(1, l12.size());
        assertEquals("pressing-trigger", l12.get(0));
        assertTrue(TransferProtocol.principlesForLesson("l9-9").isEmpty());
        assertEquals("set-piece-defence", TransferProtocol.principleForItem("T-SP-01"));
    }

    @Test public void nextItemForLessonFollowsTheLessonsPrinciple() throws Exception {
        loadBankAndTags();
        TransferProtocol p = new TransferProtocol(new MapStore());
        TransferProtocol.Item next = p.nextItemForLesson("l2-3");
        assertNotNull(next);
        assertEquals("T-SP-01", next.id);
        assertEquals("set-piece-defence", next.principle);
        assertNull(p.nextItemForLesson("l9-9"));
    }

    @Test public void twoFirstAttemptPassesOnDifferentItemsTransferTheLessonsPrinciple() throws Exception {
        loadBankAndTags();
        TransferProtocol p = new TransferProtocol(new MapStore());
        assertFalse(p.transferStatusForLesson("l2-3").transferred);
        passAttempt(p, "T-SP-01", 1000L);
        TransferProtocol.PrincipleStatus one = p.transferStatusForLesson("l2-3");
        assertEquals(1, one.passes);
        assertFalse(one.transferred);
        // A re-attempt on the same item changes nothing: the first attempt stands.
        JSONObject again = p.record("T-SP-01", "o-risky",
                "side-on", "exposed", "support closer", "long ball", 2000L);
        assertFalse(again.optBoolean("counted"));
        assertEquals(1, p.transferStatusForLesson("l2-3").passes);
        passAttempt(p, "T-SP-02", 3000L);
        TransferProtocol.PrincipleStatus two = p.transferStatusForLesson("l2-3");
        assertEquals(2, two.passes);
        assertTrue(two.transferred);
        assertEquals(2, two.passedItemIds.size());
        assertTrue(p.transferredPrinciples().contains("set-piece-defence"));
        // The bank for the principle is now exhausted: no next item, but the last
        // attempted item is still reviewable.
        assertNull(p.nextItemForLesson("l2-3"));
        assertNotNull(p.lastAttemptedFor("set-piece-defence"));
        assertEquals("T-SP-02", p.lastAttemptedFor("set-piece-defence").id);
    }

    @Test public void untaggedLessonHasNoTransferStanding() throws Exception {
        loadBankAndTags();
        TransferProtocol p = new TransferProtocol(new MapStore());
        TransferProtocol.PrincipleStatus st = p.transferStatusForLesson("l9-9");
        assertEquals("", st.principle);
        assertEquals(0, st.passes);
        assertFalse(st.transferred);
        assertNull(p.lastAttemptedFor("set-piece-defence"));
    }

    @Test public void malformedTagsAreSkippedNeverRepaired() throws Exception {
        TransferProtocol.resetTagsForTests();
        TransferProtocol.loadTags(new JSONObject("{"
                + "\"schemaVersion\":1,"
                + "\"scenarios\":{\"good\":\"pressing-trigger\",\"empty\":\"\",\"nullv\":null},"
                + "\"lessons\":{\"l2-3\":[\"set-piece-defence\",null,\"\"],\"l9-9\":[]},"
                + "\"transferItems\":{}}"));
        assertEquals(TransferProtocol.State.READY, TransferProtocol.tagsState());
        assertEquals("pressing-trigger", TransferProtocol.principleForScenario("good"));
        assertEquals("", TransferProtocol.principleForScenario("empty"));
        assertEquals("", TransferProtocol.principleForScenario("nullv"));
        assertEquals("set-piece-defence", TransferProtocol.principleForLesson("l2-3"));
        assertEquals("", TransferProtocol.principleForLesson("l9-9"));
    }

    @Test public void wrongSchemaVersionIsInvalid() throws Exception {
        TransferProtocol.resetTagsForTests();
        TransferProtocol.loadTags(new JSONObject("{\"schemaVersion\":2,\"scenarios\":{}}"));
        assertEquals(TransferProtocol.State.INVALID_ASSET, TransferProtocol.tagsState());
        assertEquals("", TransferProtocol.principleForLesson("l2-3"));
        TransferProtocol.resetTagsForTests();
        TransferProtocol.loadTags(new JSONObject("{\"schemaVersion\":1}"));
        assertEquals(TransferProtocol.State.EMPTY, TransferProtocol.tagsState());
    }
}
