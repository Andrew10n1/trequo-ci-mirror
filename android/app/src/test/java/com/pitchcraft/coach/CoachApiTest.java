package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 5 (2026-12-04): the Coach K fail-graceful path at the HTTP layer.
 * {@link CoachApi#replyFromResponse} is pure, so every failure mode is pinned without
 * a network: a proxy 503, a timeout-shaped failure, a malformed body, and a missing
 * or non-string reply field must all throw — never deliver text as Coach K's reply.
 * Runs under Robolectric (org.json is the Android-framework copy here). Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachApiTest {

    @Test
    public void validReplyPassesThrough() {
        assertEquals("What if the press explains it?",
                CoachApi.replyFromResponse("{\"reply\":\"What if the press explains it?\"}", 200));
    }

    @Test
    public void proxy503ThrowsTheSafeUnavailableText() {
        try {
            CoachApi.replyFromResponse("{\"error\":\"not_configured\"}", 503);
            fail("a 503 must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K is temporarily unavailable. Try again in a moment.",
                    e.getMessage());
        }
    }

    @Test
    public void proxy503WithAnErrorBodyReplyStillThrows() {
        // The error body's reply string is the exception message (which the loop
        // discards in favour of the plain unavailable reason) — it is never content.
        try {
            CoachApi.replyFromResponse("{\"reply\":\"proxy says down\"}", 503);
            fail("a 503 must throw");
        } catch (IllegalStateException e) {
            assertEquals("proxy says down", e.getMessage());
        }
    }

    @Test
    public void timeoutAndRateLimitStatusesThrowSafeTexts() {
        try {
            CoachApi.replyFromResponse("{\"error\":\"slow_down\"}", 429);
            fail("a 429 must throw");
        } catch (IllegalStateException e) {
            assertEquals("Too many Coach K requests. Wait a minute and try again.",
                    e.getMessage());
        }
        try {
            CoachApi.replyFromResponse("not json at all", 200);
            fail("a malformed body must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K request failed (HTTP 200).", e.getMessage());
        }
    }

    @Test
    public void missingReplyFieldIsMalformedNeverEmpty() {
        try {
            CoachApi.replyFromResponse("{\"something_else\":1}", 200);
            fail("a missing reply field must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
        try {
            CoachApi.replyFromResponse("{}", 200);
            fail("an empty object must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
    }

    @Test
    public void blankReplyIsMalformed() {
        try {
            CoachApi.replyFromResponse("{\"reply\":\"   \"}", 200);
            fail("a blank reply must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
    }

    @Test
    public void nonStringReplyIsMalformedNeverDelivered() {
        // A number or an object in the reply field is not a reply: org.json's
        // optString would have returned "123" / the object's text as a challenge.
        try {
            CoachApi.replyFromResponse("{\"reply\":123}", 200);
            fail("a numeric reply must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
        try {
            CoachApi.replyFromResponse("{\"reply\":{\"text\":\"fake\"}}", 200);
            fail("an object reply must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
        try {
            CoachApi.replyFromResponse("{\"reply\":null}", 200);
            fail("a null reply must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K returned a malformed response.", e.getMessage());
        }
    }

    @Test
    public void unauthorisedThrowsTheTokenMessageWhateverTheBody() {
        try {
            CoachApi.replyFromResponse("not json", 401);
            fail("a 401 must throw");
        } catch (IllegalStateException e) {
            assertTrue(e.getMessage().contains("HTTP 401"));
        }
    }
}
