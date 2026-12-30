package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The transfer protocol: bank parsing, first-attempt-only storage, per-principle transfer. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TransferProtocolTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static String itemJson(String id, String principle, long matchId) {
        return "{\"id\":\"" + id + "\",\"principle\":\"" + principle + "\",\"siblingOf\":\"s\","
                + "\"matchId\":" + matchId + ",\"minute\":10,\"home\":\"A\",\"away\":\"B\","
                + "\"homeScore\":0,\"awayScore\":0,"
                + "\"freeze\":{\"text\":\"Freeze.\",\"events\":[{\"eventId\":\"e1\",\"minute\":10,"
                + "\"type\":\"Pass\",\"player\":\"P\",\"team\":\"A\"}]},"
                + "\"question\":\"What do you do?\","
                + "\"options\":[{\"id\":\"o-strong\",\"text\":\"Strong.\",\"verdict\":\"strong\",\"why\":\"W.\",\"cost\":\"C.\"},"
                + "{\"id\":\"o-risky\",\"text\":\"Risky.\",\"verdict\":\"risky\",\"why\":\"W.\",\"cost\":\"C.\"}],"
                + "\"checks\":{\"cue\":[\"side-on\",\"isolated\"],\"cost\":[\"exposed\",\"counter\"],"
                + "\"change\":[\"support closer\",\"drop off\"],\"response\":[\"long ball\",\"second ball\"]},"
                + "\"groundTruth\":{\"eventId\":\"e2\",\"minute\":10,\"type\":\"Interception\",\"player\":\"Q\",\"team\":\"B\",\"description\":\"D.\"},"
                + "\"validation\":\"validated\",\"judgment\":\"J.\"}";
    }

    private static JSONObject bank(String itemsJson) throws Exception {
        return new JSONObject("{\"schemaVersion\":1,\"items\":[" + itemsJson + "]}");
    }

    private static void loadTwoPlusOne() throws Exception {
        TransferProtocol.resetForTests();
        CanonicalLibrary.resetForTests();
        TransferProtocol.load(bank(itemJson("T-1", "pressing-trigger", 111)
                + "," + itemJson("T-2", "pressing-trigger", 222)
                + "," + itemJson("T-3", "overload-2v1", 333)));
    }

    /** Four reasoning answers, each containing a keyword from the fixture item's lists. */
    private static JSONObject passAttempt(TransferProtocol p, String itemId, long now) {
        return p.record(itemId, "o-strong",
                "The receiver is side-on and isolated.",
                "If it fails we are exposed to the counter.",
                "If the support was closer I would drop off.",
                "They would play a long ball over the press.", now);
    }

    @Test public void parsesBankAndRefusesUnknownOrCanonical() throws Exception {
        loadTwoPlusOne();
        assertEquals(TransferProtocol.State.READY, TransferProtocol.state());
        assertEquals(3, TransferProtocol.all().size());
        assertEquals("pressing-trigger", TransferProtocol.byId("T-1").principle);
        assertEquals(1, TransferProtocol.byId("T-1").freezeEvents.size());
        assertEquals("e2", TransferProtocol.byId("T-1").groundTruth.eventId);
        // A canonical match is refused at load: the training set is never a transfer test.
        CanonicalLibrary.resetForTests();
        CanonicalLibrary.load(new JSONObject("{\"schemaVersion\":1,\"matches\":["
                + "{\"matchId\":8658,\"home\":\"France\",\"away\":\"Croatia\"}]}"));
        TransferProtocol.resetForTests();
        TransferProtocol.load(bank(itemJson("T-C", "pressing-trigger", 8658)
                + "," + itemJson("T-OK", "pressing-trigger", 111)));
        assertEquals(1, TransferProtocol.all().size());
        assertEquals("T-OK", TransferProtocol.all().get(0).id);
    }

    @Test public void wrongSchemaIsInvalidAndEmptyBankIsEmpty() throws Exception {
        TransferProtocol.resetForTests();
        TransferProtocol.load(new JSONObject("{\"schemaVersion\":2,\"items\":[]}"));
        assertEquals(TransferProtocol.State.INVALID_ASSET, TransferProtocol.state());
        TransferProtocol.load(bank(""));
        assertEquals(TransferProtocol.State.EMPTY, TransferProtocol.state());
        assertTrue(TransferProtocol.all().isEmpty());
        assertNull(TransferProtocol.byId("nope"));
    }

    @Test public void firstAttemptPassesAndReattemptNeverOverwrites() throws Exception {
        loadTwoPlusOne();
        TransferProtocol p = new TransferProtocol(new MapStore());
        assertTrue(p.isFirstAttempt("T-1"));
        JSONObject first = passAttempt(p, "T-1", 1000L);
        assertTrue(first.optBoolean("counted"));
        assertTrue(first.optJSONObject("attempt").optBoolean("passed"));
        assertTrue(first.optJSONObject("attempt").optBoolean("first"));
        assertEquals("strong", first.optJSONObject("score").optString("verdict"));
        assertFalse(p.isFirstAttempt("T-1"));
        TransferProtocol.PrincipleStatus st = p.principleStatus("pressing-trigger");
        assertEquals(1, st.firstAttempts);
        assertEquals(1, st.passes);
        assertFalse(st.transferred);
        // Re-attempt after reading feedback: stored nowhere, changes nothing.
        JSONObject second = p.record("T-1", "o-risky",
                "side-on", "exposed", "support closer", "long ball", 2000L);
        assertFalse(second.optBoolean("counted"));
        assertEquals("o-strong", second.optJSONObject("attempt").optString("optionId"));
        assertEquals("o-strong", p.last("T-1").optString("optionId"));
        assertEquals(1, p.principleStatus("pressing-trigger").firstAttempts);
        assertEquals(1, p.principleStatus("pressing-trigger").passes);
        // A new protocol over the same store still sees the first attempt (no-overwrite survives reload).
        MapStore shared = new MapStore();
        TransferProtocol proto = new TransferProtocol(shared);
        passAttempt(proto, "T-1", 1000L);
        TransferProtocol reloaded = new TransferProtocol(shared);
        assertNotNull(reloaded.last("T-1"));
        assertEquals("o-strong", reloaded.last("T-1").optString("optionId"));
        assertFalse(reloaded.isFirstAttempt("T-1"));
    }

    @Test public void twoPassesOnTwoItemsTransferThePrinciple() throws Exception {
        loadTwoPlusOne();
        MapStore store = new MapStore();
        TransferProtocol p = new TransferProtocol(store);
        passAttempt(p, "T-1", 1000L);
        assertFalse(p.principleStatus("pressing-trigger").transferred);
        passAttempt(p, "T-2", 2000L);
        TransferProtocol.PrincipleStatus st = p.principleStatus("pressing-trigger");
        assertEquals(2, st.firstAttempts);
        assertEquals(2, st.passes);
        assertEquals(2, st.passedItemIds.size());
        assertTrue(st.transferred);
        assertEquals(1, p.transferredPrinciples().size());
        assertEquals("pressing-trigger", p.transferredPrinciples().get(0));
        // Two passes on the SAME item would not transfer; the no-overwrite rule makes that
        // unreachable, but the aggregation itself must count distinct items only.
        TransferProtocol q = new TransferProtocol(new MapStore());
        passAttempt(q, "T-1", 1000L);
        assertFalse(q.principleStatus("pressing-trigger").transferred);
    }

    @Test public void wrongOptionOrMissingCheckDoesNotPass() throws Exception {
        loadTwoPlusOne();
        TransferProtocol p = new TransferProtocol(new MapStore());
        JSONObject wrong = p.record("T-1", "o-risky",
                "The receiver is side-on and isolated.",
                "If it fails we are exposed to the counter.",
                "If the support was closer I would drop off.",
                "They would play a long ball over the press.", 1000L);
        assertTrue(wrong.optBoolean("counted"));
        assertFalse(wrong.optJSONObject("score").optBoolean("passed"));
        assertEquals("risky", wrong.optJSONObject("score").optString("verdict"));
        TransferProtocol q = new TransferProtocol(new MapStore());
        JSONObject missing = q.record("T-1", "o-strong",
                "The receiver is side-on and isolated.",
                "If it fails we are exposed to the counter.",
                "I would do something else entirely.",
                "They would play a long ball over the press.", 1000L);
        assertFalse(missing.optJSONObject("score").optBoolean("passed"));
        assertFalse(missing.optJSONObject("score").optBoolean("change"));
        assertTrue(missing.optJSONObject("score").optBoolean("cue"));
        // A two-letter answer is not a reason.
        TransferProtocol r = new TransferProtocol(new MapStore());
        JSONObject shortAns = r.record("T-1", "o-strong", "ok", "exposed", "support closer", "long ball", 1000L);
        assertFalse(shortAns.optJSONObject("score").optBoolean("passed"));
        assertFalse(shortAns.optJSONObject("score").optBoolean("cue"));
    }

    @Test public void nextItemSkipsAttemptedItems() throws Exception {
        loadTwoPlusOne();
        TransferProtocol p = new TransferProtocol(new MapStore());
        assertEquals("T-1", p.nextItem("pressing-trigger").id);
        passAttempt(p, "T-1", 1000L);
        assertEquals("T-2", p.nextItem("pressing-trigger").id);
        passAttempt(p, "T-2", 2000L);
        assertNull(p.nextItem("pressing-trigger"));
        assertNull(p.nextItem("no-such-principle"));
        assertEquals(1, p.unattemptedFor("overload-2v1").size());
    }

    @Test public void unknownItemOrOptionThrowsAndCorruptStoreReadsEmpty() throws Exception {
        loadTwoPlusOne();
        MapStore store = new MapStore();
        store.put(TransferProtocol.KEY, "{not json");
        TransferProtocol p = new TransferProtocol(store);
        assertNull(p.last("T-1"));
        try {
            p.record("nope", "o-strong", "a", "b", "c", "d", 1000L);
            assertTrue("unknown item must throw", false);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Unknown transfer item"));
        }
        try {
            p.record("T-1", "nope", "a", "b", "c", "d", 1000L);
            assertTrue("unknown option must throw", false);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Unknown option"));
        }
    }

    @Test public void bundledBankIsSixtyItemsTwoPerPrincipleOutsideTheTwelve() throws Exception {
        CanonicalLibrary.resetForTests();
        InputStream in = getClass().getResourceAsStream("/canonical_library.json");
        assertNotNull("bundled canonical_library.json must be on the test classpath", in);
        byte[] bytes = new byte[in.available()];
        int read = 0;
        while (read < bytes.length) {
            int n = in.read(bytes, read, bytes.length - read);
            if (n < 0) break;
            read += n;
        }
        in.close();
        CanonicalLibrary.load(new JSONObject(new String(bytes, "UTF-8")));
        assertEquals(12, CanonicalLibrary.all().size());
        TransferProtocol.resetForTests();
        InputStream bin = getClass().getResourceAsStream("/transfer_bank.json");
        assertNotNull("bundled transfer_bank.json must be on the test classpath", bin);
        byte[] bbytes = new byte[bin.available()];
        int bread = 0;
        while (bread < bbytes.length) {
            int n = bin.read(bbytes, bread, bbytes.length - bread);
            if (n < 0) break;
            bread += n;
        }
        bin.close();
        TransferProtocol.load(new JSONObject(new String(bbytes, "UTF-8")));
        assertEquals(TransferProtocol.State.READY, TransferProtocol.state());
        List<TransferProtocol.Item> all = TransferProtocol.all();
        assertEquals(60, all.size());
        Set<String> principles = new HashSet<>();
        Map<String, Set<Long>> perPrinciple = new HashMap<>();
        for (TransferProtocol.Item item : all) {
            principles.add(item.principle);
            assertFalse("transfer item must not use a canonical match: " + item.id,
                    CanonicalLibrary.isCanonical(item.matchId));
            assertFalse("item " + item.id + " needs a sibling scenario", item.siblingOf.isEmpty());
            assertFalse("item " + item.id + " needs a freeze", item.freezeEvents.isEmpty());
            assertFalse("item " + item.id + " needs a question", item.question.isEmpty());
            assertEquals("item " + item.id + " needs 4 options", 4, item.options.size());
            boolean hasStrong = false;
            for (TransferProtocol.Option o : item.options) {
                if ("strong".equals(o.verdict)) hasStrong = true;
            }
            assertTrue("item " + item.id + " needs one strong option", hasStrong);
            for (String check : new String[]{"cue", "cost", "change", "response"}) {
                assertFalse("item " + item.id + " needs " + check + " keywords",
                        item.checks.get(check) == null || item.checks.get(check).isEmpty());
            }
            assertEquals("item " + item.id + " must be validated real data", "validated", item.validation);
            assertFalse("item " + item.id + " needs a ground-truth description",
                    item.groundTruth.description.isEmpty());
            Set<Long> matches = perPrinciple.get(item.principle);
            if (matches == null) {
                matches = new HashSet<>();
                perPrinciple.put(item.principle, matches);
            }
            matches.add(item.matchId);
        }
        assertEquals(30, principles.size());
        for (Map.Entry<String, Set<Long>> e : perPrinciple.entrySet()) {
            assertEquals("principle " + e.getKey() + " needs 2 items on 2 different matches",
                    2, e.getValue().size());
        }
        // The 60 items draw on 30 distinct unseen matches (several principles share a
        // match, but no two items of one principle share a match).
        Set<Long> distinctMatches = new HashSet<>();
        for (TransferProtocol.Item item : all) distinctMatches.add(item.matchId);
        assertEquals(30, distinctMatches.size());
    }
}
