package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The canonical library: parsing, the train/test split, and the bundled file itself. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CanonicalLibraryTest {

    private static JSONObject file(String matchesJson) throws Exception {
        return new JSONObject("{\"schemaVersion\":1,\"matches\":" + matchesJson + "}");
    }

    private static String moment(int minute, String eventId) {
        return "{\"minute\":" + minute + ",\"eventId\":\"" + eventId + "\",\"type\":\"Shot\","
                + "\"player\":\"A Player\",\"team\":\"A Team\",\"description\":\"A moment.\"}";
    }

    @Test public void parsesEntriesAndSkipsMomentWithoutEventId() throws Exception {
        CanonicalLibrary.resetForTests();
        CanonicalLibrary.load(file("[{\"matchId\":8658,\"home\":\"France\",\"away\":\"Croatia\","
                + "\"homeScore\":4,\"awayScore\":2,\"date\":\"2018-07-15\","
                + "\"competition\":\"FIFA World Cup\",\"season\":\"2018\",\"stage\":\"Final\","
                + "\"archetype\":\"cup-final\",\"brief\":\"B.\",\"source\":\"s\","
                + "\"moments\":[" + moment(17, "ev-1") + "," + moment(27, "") + "]},"
                + "{\"matchId\":0,\"home\":\"A\",\"away\":\"B\"},"
                + "{\"matchId\":999,\"home\":\"A\",\"away\":\"\"}]"));
        assertEquals(CanonicalLibrary.State.READY, CanonicalLibrary.state());
        assertEquals(1, CanonicalLibrary.all().size());
        CanonicalLibrary.Match m = CanonicalLibrary.byId(8658);
        assertEquals("France v Croatia", m.title());
        assertEquals("4–2", m.scoreLine());
        assertEquals(1, m.moments.size());
        assertEquals("ev-1", m.moments.get(0).eventId);
        assertTrue(CanonicalLibrary.isCanonical(8658));
        assertFalse(CanonicalLibrary.isCanonical(7580));
        assertEquals(1, CanonicalLibrary.momentsFor(8658).size());
        assertTrue(CanonicalLibrary.momentsFor(12345).isEmpty());
        assertNull(CanonicalLibrary.byId(12345));
    }

    @Test public void wrongSchemaIsInvalidAndEmptyListIsEmpty() throws Exception {
        CanonicalLibrary.resetForTests();
        CanonicalLibrary.load(new JSONObject("{\"schemaVersion\":2,\"matches\":[]}"));
        assertEquals(CanonicalLibrary.State.INVALID_ASSET, CanonicalLibrary.state());
        CanonicalLibrary.load(file("[]"));
        assertEquals(CanonicalLibrary.State.EMPTY, CanonicalLibrary.state());
        assertTrue(CanonicalLibrary.all().isEmpty());
        assertTrue(CanonicalLibrary.canonicalIds().isEmpty());
        assertFalse(CanonicalLibrary.isCanonical(8658));
    }

    @Test public void storedStubCarriesMetaForLiveFetch() throws Exception {
        CanonicalLibrary.resetForTests();
        CanonicalLibrary.load(file("[{\"matchId\":8658,\"home\":\"France\",\"away\":\"Croatia\","
                + "\"homeScore\":4,\"awayScore\":2,\"date\":\"2018-07-15\","
                + "\"competition\":\"FIFA World Cup\",\"season\":\"2018\",\"stage\":\"Final\"}]"));
        StatsBombStore.Match stub = CanonicalLibrary.storedStub(8658);
        assertNotNull(stub);
        assertEquals(8658, stub.id);
        assertEquals("France", stub.homeTeam);
        assertEquals("Croatia", stub.awayTeam);
        assertEquals(Integer.valueOf(4), stub.homeScore);
        assertEquals(Integer.valueOf(2), stub.awayScore);
        assertTrue(stub.events.isEmpty());
        assertNull(CanonicalLibrary.storedStub(1));
    }

    @Test public void bundledFileIsTwelveVerifiedMatchesWithFiftyMoments() throws Exception {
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
        assertEquals(CanonicalLibrary.State.READY, CanonicalLibrary.state());
        List<CanonicalLibrary.Match> all = CanonicalLibrary.all();
        assertEquals(CanonicalLibrary.EXPECTED_MATCHES, all.size());
        Set<Long> ids = new HashSet<>();
        int moments = 0;
        int clipVerified = 0;
        for (CanonicalLibrary.Match m : all) {
            assertTrue("duplicate match id " + m.matchId, ids.add(m.matchId));
            assertFalse("match " + m.matchId + " needs teams", m.home.isEmpty() || m.away.isEmpty());
            assertFalse("match " + m.matchId + " needs an archetype", m.archetype.isEmpty());
            assertFalse("match " + m.matchId + " needs a brief", m.brief.isEmpty());
            assertFalse("match " + m.matchId + " needs a source", m.source.isEmpty());
            assertTrue("match " + m.matchId + " needs 3-5 moments", m.moments.size() >= 3 && m.moments.size() <= 5);
            if (m.clipVerified) clipVerified++;
            for (CanonicalLibrary.Moment mo : m.moments) {
                assertFalse("moment needs an event id", mo.eventId.isEmpty());
                assertTrue("moment minute must be in a match", mo.minute >= 0 && mo.minute <= 130);
                moments++;
            }
        }
        assertEquals(12, ids.size());
        assertEquals(50, moments);
        // Match #1 is France-Croatia 2018, verified live from matches/43/3.json on 5 Dec 2026.
        CanonicalLibrary.Match first = CanonicalLibrary.byId(8658);
        assertNotNull(first);
        assertEquals("France", first.home);
        assertEquals("Croatia", first.away);
        assertEquals(5, first.moments.size());
        assertTrue(first.clipVerified);
        // Exactly two matches have a verified per-match clip; the Clasico has none on file.
        assertEquals(2, clipVerified);
        assertTrue(CanonicalLibrary.byId(16196).clipUrl.isEmpty());
        assertFalse(CanonicalLibrary.byId(16196).clipVerified);
        // The transfer matches are outside the 12: the train/test split is explicit.
        assertFalse(CanonicalLibrary.isCanonical(7580));
        assertFalse(CanonicalLibrary.isCanonical(7576));
        assertFalse(CanonicalLibrary.isCanonical(3788746));
        assertEquals(12, CanonicalLibrary.canonicalIds().size());
    }
}
