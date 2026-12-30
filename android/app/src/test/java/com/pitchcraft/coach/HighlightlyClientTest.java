package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Highlightly client + verification-gate tests.
 *
 * The parse test runs against the provider's own docs example response
 * (test-fixtures/highlightly-docs-example.json, transcribed verbatim from
 * https://highlightly.net/football-api/documentation/highlights/ — it is the
 * docs' example, not a live capture, and is labelled as such). The gate tests
 * are the safety core of this lane: an unverified clip must never embed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HighlightlyClientTest {

    private static String fixture(String name) throws IOException {
        // Classpath first (Gradle: android/app/src/test/resources/fixtures-video-artwork/),
        // then the staging layout (./test-fixtures) for the local harness.
        java.io.InputStream in = HighlightlyClientTest.class.getClassLoader()
                .getResourceAsStream("fixtures-video-artwork/" + name);
        if (in != null) {
            try {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                in.close();
            }
        }
        return new String(Files.readAllBytes(Paths.get("test-fixtures", name)), StandardCharsets.UTF_8);
    }

    private static HighlightlyClient.Highlight highlight(String type, String source,
                                                         String embedUrl) {
        return new HighlightlyClient.Highlight(
                1, type, "Title", "", "https://example.com/highlight/1",
                embedUrl, "", source, "Channel", "match-highlights",
                489389, "2023-05-20T15:30:00.000Z", "Ligue 1",
                "Home", "Away", "3 - 1");
    }

    @Test
    public void parsesDocsExampleResponse() throws IOException {
        HighlightlyClient.HighlightsPage page = HighlightlyClient.parseHighlights(
                fixture("highlightly-docs-example.json"));
        assertEquals(1, page.highlights.size());
        assertEquals(490, page.totalCount);
        assertEquals(20, page.offset);
        assertEquals(100, page.limit);
        assertEquals("BASIC", page.planTier);
        HighlightlyClient.Highlight h = page.highlights.get(0);
        assertEquals(1, h.id);
        assertEquals("VERIFIED", h.type);
        assertTrue(h.isVerified());
        assertEquals("Ligue 1: Lyon vs Reims", h.title);
        assertEquals("Game recap of the match.", h.description);
        assertEquals("https://example.com/highlight/29g9urg92387", h.url);
        assertEquals("https://example.com/embed/213123safas132e", h.embedUrl);
        assertEquals("youtube", h.source);
        assertTrue(h.isYoutube());
        assertEquals("Ligue 1 Uber Eats", h.channel);
        assertEquals("match-highlights", h.category);
        assertEquals(489389, h.matchId);
        assertEquals("Ligue 1", h.leagueName);
        assertEquals("3 - 1", h.scoreCurrent);
    }

    @Test
    public void freePlanLeagueListMatchesDocs() {
        assertTrue(HighlightlyClient.isFreePlanLeague("Eredivisie"));
        assertTrue(HighlightlyClient.isFreePlanLeague("Major League Soccer"));
        assertTrue(HighlightlyClient.isFreePlanLeague("Championship"));
        assertTrue(HighlightlyClient.isFreePlanLeague("Süper Lig"));
        // No Bundesliga, La Liga, Serie A, Ligue 1 or Champions League on free.
        assertFalse(HighlightlyClient.isFreePlanLeague("Bundesliga"));
        assertFalse(HighlightlyClient.isFreePlanLeague("La Liga"));
        assertFalse(HighlightlyClient.isFreePlanLeague("Serie A"));
        assertFalse(HighlightlyClient.isFreePlanLeague("Ligue 1"));
        assertFalse(HighlightlyClient.isFreePlanLeague("UEFA Champions League"));
        assertFalse(HighlightlyClient.isFreePlanLeague(null));
        // Bare "Premier League" IS in the docs' free list twice (Kazakhstan and
        // Singapore) — the bare-name check is ambiguous by construction, which is
        // why callers should use the country+league check below.
        assertTrue(HighlightlyClient.isFreePlanLeague("Premier League"));
        assertTrue(HighlightlyClient.isFreePlanLeague("Kazahstan", "Premier League"));
        assertTrue(HighlightlyClient.isFreePlanLeague("Singapore", "Premier League"));
        assertFalse(HighlightlyClient.isFreePlanLeague("England", "Premier League"));
        assertFalse(HighlightlyClient.isFreePlanLeague("Netherlands", "Bundesliga"));
    }

    @Test
    public void urlBuildersUseSoccerHost() {
        HighlightlyClient client = new HighlightlyClient(new HttpGet() {
            @Override
            public String get(String url) {
                return "{}";
            }
        }, "fake-key-for-test-only");
        assertEquals("https://soccer.highlightly.net/highlights?matchId=914490490",
                client.urlHighlightsByMatch(914490490));
        assertEquals("https://soccer.highlightly.net/highlights?date=2023-08-11",
                client.urlHighlightsByDate("2023-08-11"));
        assertEquals("https://soccer.highlightly.net/highlights?leagueName=S%C3%BCper+Lig",
                client.urlHighlightsByLeague("Süper Lig"));
        assertEquals("https://soccer.highlightly.net/highlights/geo-restrictions/1",
                client.urlGeoRestrictions(1));
    }

    @Test
    public void pageSizeClampedToForty() {
        assertEquals(40, HighlightlyClient.clampPageSize(0));
        assertEquals(40, HighlightlyClient.clampPageSize(100));
        assertEquals(10, HighlightlyClient.clampPageSize(10));
    }

    @Test(expected = IllegalArgumentException.class)
    public void clientRefusesBlankApiKey() {
        new HighlightlyClient(new HttpGet() {
            @Override
            public String get(String url) {
                return "{}";
            }
        }, "  ");
    }

    @Test
    public void corruptPayloadIsEmptyPageNotCrash() {
        HighlightlyClient.HighlightsPage page = HighlightlyClient.parseHighlights("not json");
        assertTrue(page.highlights.isEmpty());
        assertEquals("", page.planTier);
        assertNull(HighlightlyClient.parseGeoRestrictions("not json"));
        assertNull(HighlightlyClient.parseGeoRestrictions(null));
    }

    // ---- The verification gate: the safety core ----

    @Test
    public void verifiedYoutubeWithOembedEmbeds() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", "https://example.com/embed/1"), true);
        assertEquals(HighlightVerification.Verdict.EMBED_OK, d.verdict);
    }

    @Test
    public void verifiedYoutubeWithoutOembedIsLinkOnly() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", "https://example.com/embed/1"), false);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
    }

    @Test
    public void verifiedYoutubeWithoutEmbedUrlIsLinkOnly() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", ""), true);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
    }

    @Test
    public void verifiedNonYoutubeIsLinkOnlyNeverEmbed() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "twitter", "https://example.com/embed/1"), true);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
    }

    @Test
    public void unverifiedRedditClipIsRejectedEntirely() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("UNVERIFIED", "reddit", "https://example.com/embed/1"), true);
        assertEquals(HighlightVerification.Verdict.REJECT, d.verdict);
    }

    @Test
    public void unverifiedTwitterClipIsRejectedEntirely() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("UNVERIFIED", "twitter", "https://example.com/embed/1"), true);
        assertEquals(HighlightVerification.Verdict.REJECT, d.verdict);
    }

    @Test
    public void unverifiedYoutubeWithOembedIsLinkOnlyNeverEmbed() {
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("UNVERIFIED", "youtube", "https://example.com/embed/1"), true);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
    }

    @Test
    public void nullHighlightIsRejected() {
        assertEquals(HighlightVerification.Verdict.REJECT,
                HighlightVerification.decide(null, true).verdict);
    }

    @Test
    public void geoBlockedCountryIsLinkOnly() {
        HighlightlyClient.GeoRestrictions geo = new HighlightlyClient.GeoRestrictions(
                HighlightlyClient.GeoRestrictions.BLOCKED_LIST,
                java.util.Collections.<String>emptyList(),
                Arrays.asList("DE"), true);
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", "https://example.com/embed/1"), true, geo, "DE");
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
        HighlightVerification.Decision ok = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", "https://example.com/embed/1"), true, geo, "FR");
        assertEquals(HighlightVerification.Verdict.EMBED_OK, ok.verdict);
    }

    @Test
    public void allowedOnlyGeoBlocksOtherCountries() {
        HighlightlyClient.GeoRestrictions geo = new HighlightlyClient.GeoRestrictions(
                HighlightlyClient.GeoRestrictions.ALLOWED_ONLY,
                Arrays.asList("IT"), java.util.Collections.<String>emptyList(), true);
        assertTrue(geo.blocks("DE"));
        assertFalse(geo.blocks("IT"));
        HighlightlyClient.GeoRestrictions none = new HighlightlyClient.GeoRestrictions(
                HighlightlyClient.GeoRestrictions.NO_RESTRICTIONS,
                java.util.Collections.<String>emptyList(),
                java.util.Collections.<String>emptyList(), true);
        assertFalse(none.blocks("DE"));
    }

    @Test
    public void hostForbiddingEmbedIsLinkOnly() {
        HighlightlyClient.GeoRestrictions geo = new HighlightlyClient.GeoRestrictions(
                HighlightlyClient.GeoRestrictions.NO_RESTRICTIONS,
                java.util.Collections.<String>emptyList(),
                java.util.Collections.<String>emptyList(), false);
        HighlightVerification.Decision d = HighlightVerification.decide(
                highlight("VERIFIED", "youtube", "https://example.com/embed/1"), true, geo, "DE");
        assertEquals(HighlightVerification.Verdict.LINK_ONLY, d.verdict);
    }

    @Test
    public void geoRestrictionsParse() {
        HighlightlyClient.GeoRestrictions geo = HighlightlyClient.parseGeoRestrictions(
                "{\"state\":\"Blocked countries restriction\","
                        + "\"allowedCountries\":[],\"blockedCountries\":[\"DE\",\"FR\"],"
                        + "\"embeddable\":true}");
        assertNotNull(geo);
        assertTrue(geo.blocks("DE"));
        assertFalse(geo.blocks("IT"));
        assertEquals(Boolean.TRUE, geo.embeddable);
    }

    @Test
    public void youtubeUrlDetection() {
        assertTrue(HighlightVerification.isYoutubeUrl("https://www.youtube.com/watch?v=_D3B-_8Na40"));
        assertTrue(HighlightVerification.isYoutubeUrl("https://youtu.be/_D3B-_8Na40"));
        assertFalse(HighlightVerification.isYoutubeUrl("https://twitter.com/x/status/1"));
        assertFalse(HighlightVerification.isYoutubeUrl(null));
    }

    @Test
    public void bareUrlDecision() {
        assertEquals(HighlightVerification.Verdict.EMBED_OK,
                HighlightVerification.decideUrl("https://www.youtube.com/watch?v=_D3B-_8Na40", true).verdict);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY,
                HighlightVerification.decideUrl("https://www.youtube.com/watch?v=_D3B-_8Na40", false).verdict);
        assertEquals(HighlightVerification.Verdict.LINK_ONLY,
                HighlightVerification.decideUrl("https://vimeo.com/123", true).verdict);
        assertEquals(HighlightVerification.Verdict.REJECT,
                HighlightVerification.decideUrl("https://vimeo.com/123", false).verdict);
        assertEquals(HighlightVerification.Verdict.REJECT,
                HighlightVerification.decideUrl("", true).verdict);
    }

    @Test
    public void toCandidateIsLinkOutUntilVerified() {
        HighlightlyClient.Highlight h = new HighlightlyClient.Highlight(
                7, "VERIFIED", "Bayern highlights", "",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://www.youtube.com/embed/dQw4w9WgXcQ",
                "", "youtube", "Channel", "match-highlights",
                1, "2025-08-22", "Bundesliga", "Bayern", "Leipzig", "6 - 0");
        YouTubeVideoSearch.VideoCandidate c = HighlightlyClient.toCandidate(h, 1000L);
        assertEquals("dQw4w9WgXcQ", c.youtubeId);
        assertEquals("Bayern highlights", c.title);
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", c.linkOutUrl);
        // Link-out set => NOT embeddable until HighlightVerification.decide says EMBED_OK.
        assertFalse(c.embeddable());
        assertEquals(1000L, c.fetchedAtMs);
    }

    @Test
    public void toCandidateKeepsNonYoutubeIdEmpty() {
        HighlightlyClient.Highlight h = new HighlightlyClient.Highlight(
                8, "UNVERIFIED", "Clip", "", "https://twitter.com/x/status/1", "",
                "", "twitter", "Channel", "goal-clip",
                1, "2025-08-22", "Bundesliga", "Bayern", "Leipzig", "");
        YouTubeVideoSearch.VideoCandidate c = HighlightlyClient.toCandidate(h, 0L);
        assertEquals("", c.youtubeId);
        assertFalse(c.embeddable());
        assertTrue(c.isLinkOut());
    }
}
