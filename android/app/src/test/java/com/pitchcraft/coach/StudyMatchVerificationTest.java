package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Pure-logic checks for live match verification. evaluate()/parse()/serialize()
    touch no Android view/network classes and never hit the network — but they do
    use org.json, so they run under the Robolectric runner like the other tests. */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyMatchVerificationTest {
    private static final String OEMBED =
            "{\"title\":\"Bayer Leverkusen vs Arsenal 1-1 | Highlights\","
            + "\"author_name\":\"Arsenal\",\"author_url\":\"https://www.youtube.com/@arsenal\","
            + "\"type\":\"video\"}";

    @Test public void tifoAuthorIsVerified() {
        String tifo = "{\"title\":\"What is a False Nine?\","
                + "\"author_name\":\"Tifo Football\",\"author_url\":\"https://www.youtube.com/@tifo\","
                + "\"type\":\"video\"}";
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(tifo, 200, "Tifo Football");
        assertEquals(StudyMatchVerification.Status.VERIFIED, r.status);
        assertEquals("Tifo Football", r.author);
    }

    @Test public void matchingAuthorIsVerified() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(OEMBED, 200, "Arsenal");
        assertEquals(StudyMatchVerification.Status.VERIFIED, r.status);
        assertEquals("Arsenal", r.author);
        assertTrue(r.title, !r.title.isEmpty());
    }

    @Test public void authorMatchIsCaseInsensitive() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(OEMBED, 200, "arsenal");
        assertEquals(StudyMatchVerification.Status.VERIFIED, r.status);
    }

    @Test public void noStoredChannelNeedsOnlyATitle() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(OEMBED, 200, "");
        assertEquals(StudyMatchVerification.Status.VERIFIED, r.status);
    }

    @Test public void differentAuthorIsMismatchNotHidden() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(OEMBED, 200, "FIFA");
        assertEquals(StudyMatchVerification.Status.MISMATCH, r.status);
        assertEquals("Arsenal", r.author);
        assertTrue(!StudyMatchVerification.warningLine(r).isEmpty());
    }

    @Test public void notFoundIsDead() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(null, 404, "Arsenal");
        assertEquals(StudyMatchVerification.Status.DEAD, r.status);
    }

    @Test public void unauthorizedIsBlocked() {
        StudyMatchVerification.Result r =
                StudyMatchVerification.evaluate(null, 401, "Arsenal");
        assertEquals(StudyMatchVerification.Status.BLOCKED, r.status);
        assertTrue(!StudyMatchVerification.warningLine(r).isEmpty());
    }

    @Test public void other4xxIsBlocked() {
        assertEquals(StudyMatchVerification.Status.BLOCKED,
                StudyMatchVerification.evaluate(null, 403, "Arsenal").status);
    }

    @Test public void networkFailureIsUnknown() {
        assertEquals(StudyMatchVerification.Status.UNKNOWN,
                StudyMatchVerification.evaluate(null, 0, "Arsenal").status);
        assertEquals(StudyMatchVerification.Status.UNKNOWN,
                StudyMatchVerification.evaluate(null, -1, "Arsenal").status);
    }

    @Test public void serverErrorIsUnknown() {
        assertEquals(StudyMatchVerification.Status.UNKNOWN,
                StudyMatchVerification.evaluate(null, 500, "Arsenal").status);
    }

    @Test public void emptyTitleOn200IsNotVerified() {
        String noTitle = "{\"title\":\"\",\"author_name\":\"Arsenal\"}";
        assertEquals(StudyMatchVerification.Status.UNKNOWN,
                StudyMatchVerification.evaluate(noTitle, 200, "Arsenal").status);
    }

    @Test public void storedChannelWithNoAuthorIsUnknown() {
        String noAuthor = "{\"title\":\"Some title\"}";
        assertEquals(StudyMatchVerification.Status.UNKNOWN,
                StudyMatchVerification.evaluate(noAuthor, 200, "Arsenal").status);
    }

    @Test public void cacheRoundTrip() {
        Map<String, StudyMatchVerification.Result> cache = new HashMap<>();
        cache.put("lev-ars-highlights", new StudyMatchVerification.Result(
                StudyMatchVerification.Status.VERIFIED, "Arsenal", "Highlights", 1775145600000L));
        cache.put("gone", new StudyMatchVerification.Result(
                StudyMatchVerification.Status.DEAD, "", "", 1775145600000L));
        String json = StudyMatchVerification.serialize(cache);
        Map<String, StudyMatchVerification.Result> back = StudyMatchVerification.parse(json);
        assertEquals(2, back.size());
        assertEquals(StudyMatchVerification.Status.VERIFIED,
                back.get("lev-ars-highlights").status);
        assertEquals("Arsenal", back.get("lev-ars-highlights").author);
        assertEquals("Highlights", back.get("lev-ars-highlights").title);
        assertEquals(1775145600000L, back.get("lev-ars-highlights").checkedAtMs);
        assertEquals(StudyMatchVerification.Status.DEAD, back.get("gone").status);
    }

    @Test public void corruptCacheReadsAsEmpty() {
        assertTrue(StudyMatchVerification.parse("not json at all").isEmpty());
        assertTrue(StudyMatchVerification.parse("").isEmpty());
        assertTrue(StudyMatchVerification.parse(null).isEmpty());
        assertTrue(StudyMatchVerification.parse("{\"a\": {\"status\": \"NOPE\"}}").isEmpty());
    }

    @Test public void storeRoundTripThroughKeyValueStore() {
        Map<String, String> backing = new HashMap<>();
        KeyValueStore store = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = backing.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) {
                backing.put(key, value);
            }
        };
        Map<String, StudyMatchVerification.Result> cache = new HashMap<>();
        cache.put("a", new StudyMatchVerification.Result(
                StudyMatchVerification.Status.MISMATCH, "Someone", "Title", 1000L));
        StudyMatchVerification.save(store, cache);
        Map<String, StudyMatchVerification.Result> back = StudyMatchVerification.load(store);
        assertEquals(1, back.size());
        assertEquals(StudyMatchVerification.Status.MISMATCH, back.get("a").status);
        assertEquals(StudyMatchVerification.CACHE_KEY, "study.matches.verification.v1");
    }
}
