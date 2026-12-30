package com.pitchcraft.coach;

import org.junit.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/* Covers the pure evaluate()/cache logic of StudyResourceLinks. fetch()/verifyAll()
   touch the network and are NOT tested here — they need a device or a live run.
   Runs under the Robolectric runner: serialize()/parse() use org.json, which is the
   Android-framework copy in this project. Written, not run (no Java/Android toolchain here). */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyResourceLinksTest {

    private static final KeyValueStore MEMORY = new KeyValueStore() {
        private final Map<String, String> data = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String v = data.get(key);
            return v == null ? fallback : v;
        }

        @Override public void put(String key, String value) {
            data.put(key, value);
        }
    };

    @Test public void aliveOn2xx() {
        assertEquals(StudyResourceLinks.Status.ALIVE, StudyResourceLinks.evaluate(200).status);
        assertEquals(StudyResourceLinks.Status.ALIVE, StudyResourceLinks.evaluate(204).status);
    }

    @Test public void deadOn404And410() {
        assertEquals(StudyResourceLinks.Status.DEAD, StudyResourceLinks.evaluate(404).status);
        assertEquals(StudyResourceLinks.Status.DEAD, StudyResourceLinks.evaluate(410).status);
    }

    @Test public void unknownOnOther4xx() {
        // A 401/403 paywall or bot-block is not proof the resource is gone.
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(401).status);
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(403).status);
    }

    @Test public void unknownOn5xxRedirectAndNoAnswer() {
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(500).status);
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(301).status);
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(-1).status);
        assertEquals(StudyResourceLinks.Status.UNKNOWN, StudyResourceLinks.evaluate(0).status);
    }

    @Test public void cacheRoundTrip() {
        Map<String, StudyResourceLinks.Result> cache = new LinkedHashMap<>();
        cache.put("https://example.com/a", new StudyResourceLinks.Result(StudyResourceLinks.Status.ALIVE, 1000L));
        cache.put("https://example.com/b", new StudyResourceLinks.Result(StudyResourceLinks.Status.DEAD, 2000L));
        Map<String, StudyResourceLinks.Result> back = StudyResourceLinks.parse(StudyResourceLinks.serialize(cache));
        assertEquals(2, back.size());
        assertEquals(StudyResourceLinks.Status.ALIVE, back.get("https://example.com/a").status);
        assertEquals(1000L, back.get("https://example.com/a").checkedAtMs);
        assertEquals(StudyResourceLinks.Status.DEAD, back.get("https://example.com/b").status);
        assertEquals(2000L, back.get("https://example.com/b").checkedAtMs);
    }

    @Test public void corruptCacheReadsAsEmpty() {
        assertTrue(StudyResourceLinks.parse("not json {").isEmpty());
        assertTrue(StudyResourceLinks.parse(null).isEmpty());
        assertTrue(StudyResourceLinks.parse("").isEmpty());
        assertEquals("{}", StudyResourceLinks.serialize(null));
        assertEquals("{}", StudyResourceLinks.serialize(new LinkedHashMap<String, StudyResourceLinks.Result>()));
    }

    @Test public void badEntrySkippedGoodOnesKept() {
        Map<String, StudyResourceLinks.Result> back =
                StudyResourceLinks.parse("{\"https://example.com/a\":{\"status\":\"ALIVE\",\"checkedAtMs\":1000},"
                        + "\"https://example.com/b\":{\"status\":\"NOPE\",\"checkedAtMs\":2000}}");
        assertEquals(1, back.size());
        assertEquals(StudyResourceLinks.Status.ALIVE, back.get("https://example.com/a").status);
    }

    @Test public void storeRoundTrip() {
        Map<String, StudyResourceLinks.Result> cache = new LinkedHashMap<>();
        cache.put("https://example.com/a", new StudyResourceLinks.Result(StudyResourceLinks.Status.UNKNOWN, 3000L));
        StudyResourceLinks.save(MEMORY, cache);
        Map<String, StudyResourceLinks.Result> back = StudyResourceLinks.load(MEMORY);
        assertEquals(1, back.size());
        assertEquals(StudyResourceLinks.Status.UNKNOWN, back.get("https://example.com/a").status);
        assertEquals(3000L, StudyResourceLinks.lastCheckedMs(back));
    }

    @Test public void formatCheckedDate() {
        assertEquals("", StudyResourceLinks.formatCheckedDate(0));
        assertEquals("", StudyResourceLinks.formatCheckedDate(-5));
        // Noon UTC 3 Dec 2026: the day reads 3 Dec 2026 in timezones near UTC, and the
        // shape is "d MMM yyyy" (Lane A format).
        String formatted = StudyResourceLinks.formatCheckedDate(1796299200000L);
        assertTrue(formatted.matches("\\d{1,2} [A-Z][a-z]{2} \\d{4}"));
        assertTrue(formatted.contains("2026"));
    }
}
