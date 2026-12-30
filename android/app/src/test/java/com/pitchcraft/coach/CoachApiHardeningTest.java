package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Coach K slice A hardening (25 Dec 2026): read timeout vs the proxy's
 * 30 s budget, total streamed-wire cap, SSE error events never pre-empting
 * the typed error status (401 re-mint), minted-token shape validation, and
 * safe network-failure text. All pure over readers/values, no network.
 * Robolectric for org.json, as CoachApiTest.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachApiHardeningTest {

    private static final String INSTALL_ID = "123e4567-e89b-12d3-a456-426614174000";

    private static BufferedReader reader(String body) {
        return new BufferedReader(new StringReader(body));
    }

    private static String mintedToken(String installId, long expSeconds) {
        StringBuilder hmac = new StringBuilder();
        for (int i = 0; i < 64; i++) hmac.append('a');
        return "k1." + installId + "." + expSeconds + "." + hmac;
    }

    @Test
    public void readTimeoutExceedsTheProxyBudget() {
        // api/tutor.js: 4 attempts x 6 s idle under vercel.json maxDuration
        // 30 s. A shorter client read timeout abandons answers the proxy
        // is still legitimately producing, after quota was spent.
        assertTrue(CoachApi.READ_TIMEOUT_MS > 30_000);
        assertTrue(CoachApi.CONNECT_TIMEOUT_MS > 0);
        assertTrue(CoachApi.MINT_READ_TIMEOUT_MS < CoachApi.READ_TIMEOUT_MS);
    }

    @Test
    public void sseErrorEventOnAnErrorStatusDoesNotPreemptTheTypedStatus() throws Exception {
        // A 401 body shaped as an event stream: readStreamBody must drain
        // it without throwing the generic SSE error, so the caller raises
        // HttpStatusException(401) and the re-mint retry can run.
        List<String> deltas = new ArrayList<>();
        CoachApi.StreamBody body = CoachApi.readStreamBody(
                reader("data: {\"delta\": \"partial\"}\n\ndata: {\"error\": \"unauthorized\"}\n\n"),
                true, 401, deltas::add);
        assertFalse(body.sawDone);
        assertTrue("error-status deltas are never shown live", deltas.isEmpty());
    }

    @Test
    public void sseErrorEventOnSuccessStillThrows() throws Exception {
        try {
            CoachApi.readStreamBody(
                    reader("data: {\"error\": \"incomplete_response\"}\n\n"), true, 200, null);
            fail("an SSE error event on 200 must throw");
        } catch (IllegalStateException e) {
            assertEquals(CoachApi.messageForStatus(502), e.getMessage());
        }
    }

    @Test
    public void commentFloodIsCappedByTotalWireChars() throws Exception {
        StringBuilder flood = new StringBuilder();
        while (flood.length() <= CoachApi.MAX_STREAM_CHARS) flood.append(": keep-alive\n");
        try {
            CoachApi.readStreamBody(reader(flood.toString()), true, 200, null);
            fail("unbounded comment lines must hit the stream cap");
        } catch (IllegalStateException e) {
            assertEquals("Coach K response was too large.", e.getMessage());
        }
    }

    @Test
    public void postDoneDeltasAreIgnoredAndNonSseCapStaysOneMillion() throws Exception {
        CoachApi.StreamBody body = CoachApi.readStreamBody(reader(
                "data: {\"delta\": \"Keep \"}\n\n"
                        + "data: {\"done\": true, \"reply\": \"Keep the distances.\"}\n\n"
                        + "data: {\"delta\": \"corruption\"}\n\n"),
                true, 200, null);
        assertTrue(body.sawDone);
        assertEquals("Keep the distances.", body.streamed);

        StringBuilder big = new StringBuilder();
        String chunk = new String(new char[1000]).replace('\0', 'x');
        // Lines join without newlines in the body, so overshoot by a chunk.
        while (big.length() <= CoachApi.MAX_RESPONSE_CHARS + chunk.length()) big.append(chunk).append('\n');
        try {
            CoachApi.readStreamBody(reader(big.toString()), false, 200, null);
            fail("a whole-JSON body over the cap must throw");
        } catch (IllegalStateException e) {
            assertEquals("Coach K response was too large.", e.getMessage());
        }
    }

    @Test
    public void mintedTokenMustMatchTheK1ContractForThisInstall() {
        long future = System.currentTimeMillis() / 1000 + 90L * 24 * 3600;
        String good = mintedToken(INSTALL_ID, future);
        assertEquals(good, CoachApi.mintedTokenFromResponse(
                "{\"token\":\"  " + good + "  \"}", 200, INSTALL_ID));

        // Minted for a different install: quota/revoke would bind elsewhere.
        assertMalformedMint("{\"token\":\""
                + mintedToken("123e4567-e89b-12d3-a456-426614174001", future) + "\"}");
        // Already expired: accepting it only buys a guaranteed 401 + retry.
        assertMalformedMint("{\"token\":\"" + mintedToken(INSTALL_ID, 1_000_000_000L) + "\"}");
        // Header poison / arbitrary strings are never stored.
        assertMalformedMint("{\"token\":\"not-a-token\"}");
        assertMalformedMint("{\"token\":123}");
        assertMalformedMint("{}");
        assertMalformedMint("not json");
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 100_000; i++) huge.append('x');
        assertMalformedMint("{\"token\":\"" + huge + "\"}");

        try {
            CoachApi.mintedTokenFromResponse("{\"error\":\"mint_rate_limited\"}", 429, INSTALL_ID);
            fail("a non-2xx mint must throw");
        } catch (IllegalStateException e) {
            assertEquals(Boolean.TRUE, e.getMessage().contains("HTTP 429"));
        }
    }

    private static void assertMalformedMint(String body) {
        try {
            CoachApi.mintedTokenFromResponse(body, 200, INSTALL_ID);
            fail("malformed mint response must throw: " + body.substring(0, Math.min(40, body.length())));
        } catch (IllegalStateException e) {
            assertEquals(Boolean.TRUE, e.getMessage().contains("malformed response"));
        }
    }

    @Test
    public void networkFailuresCarrySafeTextAndKeepTheirState() {
        Exception dns = CoachApi.safeNetworkFailure(
                new java.net.UnknownHostException("trequo-coach.vercel.app"));
        assertTrue(dns instanceof java.io.IOException);
        assertEquals(Boolean.FALSE, dns.getMessage().contains("trequo-coach"));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classifyMessage(dns.getMessage()));

        Exception timeout = CoachApi.safeNetworkFailure(
                new java.net.SocketTimeoutException("Read timed out"));
        assertTrue(timeout instanceof java.net.SocketTimeoutException);
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classifyMessage(timeout.getMessage()));

        Exception badUrl = CoachApi.safeNetworkFailure(
                new java.net.MalformedURLException("no protocol: example"));
        assertTrue(badUrl instanceof IllegalArgumentException);
        assertEquals(Boolean.FALSE, badUrl.getMessage().contains("no protocol"));
    }
}
