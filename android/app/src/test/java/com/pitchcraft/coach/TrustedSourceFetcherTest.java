package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Allowlist, quote verification, redirect rules, size and type limits, and the stored record. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrustedSourceFetcherTest {

    private static final String LIST = "{\"sources\":["
            + "{\"domain\":\"fifa.com\",\"name\":\"FIFA\"},"
            + "{\"domain\":\"dfb.de\",\"name\":\"DFB\"},"
            + "{\"domain\":\"BAD DOMAIN\",\"name\":\"x\"}]}";
    private static final String TODAY = "2026-12-16";
    private static final String QUOTE = "Players need clear roles in the build-up phase.";
    private static final String PAGE = "<html><head><script>var x=1;</script></head><body>"
            + "<h1>Youth coaching</h1><p>Players need   clear roles in the build-up phase.</p></body></html>";

    /** Fake transport: answers from a map and counts requests. */
    private static final class Fake implements TrustedSourceFetcher.Transport {
        final java.util.Map<String, TrustedSourceFetcher.Fetched> answers = new java.util.HashMap<>();
        final List<String> requested = new ArrayList<>();

        @Override
        public TrustedSourceFetcher.Fetched get(String url) throws IOException {
            requested.add(url);
            TrustedSourceFetcher.Fetched f = answers.get(url);
            if (f == null) throw new IOException("no fixture for " + url);
            return f;
        }
    }

    private static TrustedSources list() {
        return TrustedSources.parse(LIST);
    }

    private static TrustedSourceFetcher.Fetched ok(String body) {
        return new TrustedSourceFetcher.Fetched(200, "", "text/html; charset=utf-8", body);
    }

    @Test public void allowlistMatchesHostsAndSubdomainsOnlyOverHttps() {
        TrustedSources s = list();
        assertTrue(s.allows("https://www.fifa.com/coaching/article"));
        assertTrue(s.allows("https://dfb.de/trainer"));
        assertFalse(s.allows("http://fifa.com/"));
        assertFalse(s.allows("https://fifa.com.evil.example/"));
        assertFalse(s.allows("https://evilfifa.com/"));
        assertFalse(s.allows("https://user@fifa.com/"));
        assertFalse(s.allows("https://fifa.com:8443/"));
        assertFalse(s.allows("https://127.0.0.1/"));
        assertFalse(s.allows("https://localhost/"));
        assertEquals(1, list().sources().size() - 1); // the malformed domain entry is dropped
    }

    @Test public void unlistedDomainIsRejectedWithoutAnyRequest() {
        Fake t = new Fake();
        TrustedSourceFetcher.Record r = TrustedSourceFetcher.fetch(list(), t,
                "https://example.com/x", QUOTE, TODAY);
        assertEquals(TrustedSourceFetcher.REJECTED, r.status);
        assertTrue(t.requested.isEmpty());
    }

    @Test public void quoteFoundVerbatimMakesSourceVerified() {
        Fake t = new Fake();
        t.answers.put("https://www.fifa.com/a", ok(PAGE));
        TrustedSourceFetcher.Record r = TrustedSourceFetcher.fetch(list(), t,
                "https://www.fifa.com/a", QUOTE, TODAY);
        assertEquals(TrustedSourceFetcher.VERIFIED, r.status);
        assertEquals("fifa.com", r.domain);
        assertEquals(TODAY, r.date);
        assertEquals(64, r.sha256.length());
    }

    @Test public void quoteMissingLeavesOnlyACandidate() {
        Fake t = new Fake();
        t.answers.put("https://www.fifa.com/a", ok("<p>Something else entirely.</p>"));
        TrustedSourceFetcher.Record r = TrustedSourceFetcher.fetch(list(), t,
                "https://www.fifa.com/a", QUOTE, TODAY);
        assertEquals(TrustedSourceFetcher.CANDIDATE, r.status);
    }

    @Test public void redirectInsideAllowlistIsFollowedAndOutsideIsRefused() {
        Fake t = new Fake();
        t.answers.put("https://www.fifa.com/a", new TrustedSourceFetcher.Fetched(301, "/b", "", ""));
        t.answers.put("https://www.fifa.com/b", ok(PAGE));
        assertEquals(TrustedSourceFetcher.VERIFIED,
                TrustedSourceFetcher.fetch(list(), t, "https://www.fifa.com/a", QUOTE, TODAY).status);

        Fake leaving = new Fake();
        leaving.answers.put("https://www.fifa.com/a",
                new TrustedSourceFetcher.Fetched(302, "https://evil.example/x", "", ""));
        TrustedSourceFetcher.Record r = TrustedSourceFetcher.fetch(list(), leaving,
                "https://www.fifa.com/a", QUOTE, TODAY);
        assertEquals(TrustedSourceFetcher.REJECTED, r.status);
        assertEquals(1, leaving.requested.size());
    }

    @Test public void nonHtmlAndErrorStatusesAreRejected() {
        Fake t = new Fake();
        t.answers.put("https://www.fifa.com/pdf",
                new TrustedSourceFetcher.Fetched(200, "", "application/pdf", "%PDF"));
        t.answers.put("https://www.fifa.com/gone", new TrustedSourceFetcher.Fetched(404, "", "text/html", ""));
        assertEquals(TrustedSourceFetcher.REJECTED,
                TrustedSourceFetcher.fetch(list(), t, "https://www.fifa.com/pdf", QUOTE, TODAY).status);
        assertEquals(TrustedSourceFetcher.REJECTED,
                TrustedSourceFetcher.fetch(list(), t, "https://www.fifa.com/gone", QUOTE, TODAY).status);
    }

    @Test public void shortQuoteNeverVerifies() {
        Fake t = new Fake();
        t.answers.put("https://www.fifa.com/a", ok(PAGE));
        assertEquals(TrustedSourceFetcher.CANDIDATE,
                TrustedSourceFetcher.fetch(list(), t, "https://www.fifa.com/a", "Players", TODAY).status);
    }

    @Test public void htmlIsReducedToVisibleTextOnly() {
        String text = SourceText.fromHtml(PAGE);
        assertFalse(text.contains("var x"));
        assertTrue(text.contains("Players need clear roles in the build-up phase."));
    }

    @Test public void storeReplacesSameUrlAndQuoteAndRoundTrips() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        TrustedSourceFetcher.Record first = new TrustedSourceFetcher.Record(
                "https://www.fifa.com/a", "fifa.com", TODAY, "abc", QUOTE, TrustedSourceFetcher.CANDIDATE, "x");
        TrustedSourceFetcher.save(s, first);
        TrustedSourceFetcher.Record second = new TrustedSourceFetcher.Record(
                "https://www.fifa.com/a", "fifa.com", TODAY, "abc", QUOTE, TrustedSourceFetcher.VERIFIED, "");
        TrustedSourceFetcher.save(s, second);
        List<TrustedSourceFetcher.Record> got = TrustedSourceFetcher.load(s);
        assertEquals(1, got.size());
        assertEquals(TrustedSourceFetcher.VERIFIED, got.get(0).status);
    }
    @Test public void decodeHonoursHeaderThenMetaThenUtf8() throws Exception {
        byte[] latin = "<p>Mär</p>".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        assertEquals("<p>Mär</p>", TrustedSourceFetcher.UrlTransport.decode(latin, "text/html; charset=ISO-8859-1"));
        byte[] metaLatin = ("<meta charset=\"iso-8859-1\"><p>Mär</p>").getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(TrustedSourceFetcher.UrlTransport.decode(metaLatin, "text/html").contains("Mär"));
        byte[] utf8 = "<p>März</p>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(TrustedSourceFetcher.UrlTransport.decode(utf8, "text/html").contains("März"));
        assertTrue(TrustedSourceFetcher.UrlTransport.decode(utf8, "text/html; charset=no-such-charset").contains("März"));
    }

    @Test public void citationAppearsOnlyForAVerifiedRecordWithTheSameClaim() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        TrustedSourceFetcher.save(s, new TrustedSourceFetcher.Record("https://www.dfb.de/a", "dfb.de", TODAY,
                "abc", QUOTE, TrustedSourceFetcher.VERIFIED, "", "Players need clear roles."));
        TrustedSourceFetcher.save(s, new TrustedSourceFetcher.Record("https://www.fifa.com/b", "fifa.com", TODAY,
                "def", QUOTE, TrustedSourceFetcher.CANDIDATE, "x", "Only a candidate."));
        assertEquals("Verified on dfb.de, retrieved 2026-12-16, quote found on the page.",
                TrustedSourceFetcher.citationLine(s, "Players need clear roles."));
        assertEquals("", TrustedSourceFetcher.citationLine(s, "Only a candidate."));
        assertEquals("", TrustedSourceFetcher.citationLine(s, "Players need clear roles"));
        assertEquals("", TrustedSourceFetcher.citationLine(s, ""));
    }
}
