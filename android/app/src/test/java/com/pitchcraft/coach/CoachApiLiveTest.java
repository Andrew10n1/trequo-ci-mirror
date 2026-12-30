package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.robolectric.RobolectricTestRunner;
import org.junit.runner.RunWith;

/** Runs the real CoachApi client code (JVM, not a device) against the deployed endpoint. Skips when offline. */
@RunWith(RobolectricTestRunner.class)
public class CoachApiLiveTest {
    // @Before, not @BeforeClass: RobolectricTestRunner does not honour a class-level assumption failure,
    // so the opt-out (COACH_LIVE_TESTS unset or 0) ran the live calls anyway. A per-test assumption skips cleanly.
    @Before
    public void requireExplicitLiveTestOptIn() {
        Assume.assumeTrue("Set COACH_LIVE_TESTS=1 to call the deployed Coach K endpoint.",
                "1".equals(System.getenv("COACH_LIVE_TESTS")));
    }

    private static final String URL = "https://trequo-coach.vercel.app/api/tutor";

    private String attempt(String token) {
        try {
            CoachApi.ask(URL, token, "challenger", "", "Say ok");
            return "OK";
        } catch (java.net.UnknownHostException | java.net.ConnectException e) {
            Assume.assumeNoException(e);
            return null;
        } catch (Exception e) {
            return String.valueOf(e.getMessage());
        }
    }

    @Test
    public void noTokenIsRejectedWithClearMessage() {
        String m = attempt(null); assertTrue(m, m.contains("HTTP 401"));
    }

    @Test
    public void wrongTokenIsRejected() {
        String m = attempt("not-the-token"); assertTrue(m, m.contains("rejected the access token"));
    }

    @Test
    public void httpEndpointIsRefused() {
        try { CoachApi.ask("http://x.example/a", "t", "m", "", "q"); fail(); }
        catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("HTTPS")); }
        catch (Exception e) { fail(String.valueOf(e)); }
    }

    /** Only runs when COACH_TEST_TOKEN_FILE points at a file holding the real token. Never prints it. */
    @Test
    public void realTokenGetsAReply() throws Exception {
        String f = System.getenv("COACH_TEST_TOKEN_FILE");
        Assume.assumeTrue(f != null && !f.isEmpty());
        String token = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(f)), "UTF-8").trim();
        String reply = CoachApi.ask(URL, token, "challenger", "", "Reply with the single word ok.");
        assertFalse(reply.trim().isEmpty());
    }
}
