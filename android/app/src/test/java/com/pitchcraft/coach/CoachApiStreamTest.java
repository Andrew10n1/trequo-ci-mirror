package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Coach K streaming protocol (audit item 4, 10 Dec 2026): the SSE event
 * parser and the token-endpoint derivation are pure, so they are pinned
 * without a network. Runs under Robolectric: the code under test stores
 * state as org.json, and the project has no org.json:json dependency, so
 * on plain JUnit every org.json call throws RuntimeException("Stub!")
 * against android.jar (same root cause as PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachApiStreamTest {

    @Test
    public void deltaEventsParseAndNonEventsAreIgnored() {
        CoachApi.SseEvent delta = CoachApi.parseSseEvent("data: {\"delta\": \"Keep the \"}");
        assertNotNull(delta);
        assertTrue(delta.isDelta());
        assertEquals("Keep the ", delta.delta);

        assertNull(CoachApi.parseSseEvent(""));
        assertNull(CoachApi.parseSseEvent(": a comment"));
        assertNull(CoachApi.parseSseEvent("event: message"));
        assertNull(CoachApi.parseSseEvent("data: [DONE]"));
        assertNull(CoachApi.parseSseEvent("data: not json"));
        assertNull(CoachApi.parseSseEvent("data: {\"something_else\": 1}"));
        assertNull(CoachApi.parseSseEvent(null));
    }

    @Test
    public void doneAndErrorEventsParse() {
        CoachApi.SseEvent done = CoachApi.parseSseEvent("data: {\"done\": true, \"reply\": \"Keep the distances connected.\"}");
        assertNotNull(done);
        assertTrue(done.isDone());
        assertEquals("Keep the distances connected.", done.doneReply);

        CoachApi.SseEvent error = CoachApi.parseSseEvent("data: {\"error\": \"incomplete_response\"}");
        assertNotNull(error);
        assertTrue(error.isError());
        assertEquals("incomplete_response", error.error);
    }

    @Test
    public void nonStringDeltaOrReplyIsNotAnEvent() {
        // A number or an object in the delta field is not a delta: optString
        // would have returned "123" / the object's text as Coach K's words.
        assertNull(CoachApi.parseSseEvent("data: {\"delta\": 123}"));
        assertNull(CoachApi.parseSseEvent("data: {\"delta\": null}"));
        assertNull(CoachApi.parseSseEvent("data: {\"delta\": \"\"}"));
        assertNull(CoachApi.parseSseEvent("data: {\"done\": true, \"reply\": 123}"));
        assertNull(CoachApi.parseSseEvent("data: {\"done\": true, \"reply\": \"   \"}"));
        assertNull(CoachApi.parseSseEvent("data: {\"done\": false, \"reply\": \"no\"}"));
    }

    @Test
    public void tokenUrlDerivation() {
        assertEquals("https://trequo-coach.vercel.app/api/token",
                CoachApi.deriveTokenUrl("https://trequo-coach.vercel.app/api/tutor"));
        assertEquals("https://example.com/api/token",
                CoachApi.deriveTokenUrl("https://example.com/api/tutor/"));
        try {
            CoachApi.deriveTokenUrl("https://example.com/other");
            fail("a non-tutor endpoint must not derive a token URL");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("/api/tutor"));
        }
        try {
            CoachApi.deriveTokenUrl(null);
            fail("a null endpoint must not derive a token URL");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("endpoint"));
        }
    }
}
