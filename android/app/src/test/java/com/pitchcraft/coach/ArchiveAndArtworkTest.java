package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Archive link-outs + TheSportsDB artwork tests. Artwork payloads are real
 * responses captured live from thesportsdb.com on 5 Dec 2026
 * (test-fixtures/thesportsdb-*.json); nothing here is invented.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ArchiveAndArtworkTest {

    private static String fixture(String name) throws IOException {
        // Classpath first (Gradle: android/app/src/test/resources/fixtures-video-artwork/),
        // then the staging layout (./test-fixtures) for the local harness.
        java.io.InputStream in = ArchiveAndArtworkTest.class.getClassLoader()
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

    // ---- Archive link-outs ----

    @Test
    public void worldCupLinksToFifaPlus() {
        ArchiveLinkOuts.LinkOut link = ArchiveLinkOuts.forCompetition(ArchiveLinkOuts.WORLD_CUP);
        assertNotNull(link);
        assertEquals(ArchiveLinkOuts.Archive.FIFA_PLUS, link.archive);
        assertEquals("https://www.fifa.com/fifaplus/", link.url);
        assertFalse(link.requiresRegistration);
    }

    @Test
    public void championsLeagueLinksToUefaTvWithRegistration() {
        ArchiveLinkOuts.LinkOut link = ArchiveLinkOuts.forCompetition(ArchiveLinkOuts.UCL);
        assertNotNull(link);
        assertEquals(ArchiveLinkOuts.Archive.UEFA_TV, link.archive);
        assertEquals("https://www.uefa.tv/", link.url);
        assertTrue(link.requiresRegistration);
        assertEquals(ArchiveLinkOuts.forCompetition(ArchiveLinkOuts.UEL).url, link.url);
    }

    @Test
    public void dfbPokalLinksToDfbPlayNoLogin() {
        ArchiveLinkOuts.LinkOut link = ArchiveLinkOuts.forCompetition(ArchiveLinkOuts.DFB_POKAL);
        assertNotNull(link);
        assertEquals(ArchiveLinkOuts.Archive.DFB_PLAY, link.archive);
        assertEquals("https://www.dfbplay.tv/", link.url);
        assertFalse(link.requiresRegistration);
    }

    @Test
    public void wslLinksToFaPlayerWithSignup() {
        ArchiveLinkOuts.LinkOut link = ArchiveLinkOuts.forCompetition(ArchiveLinkOuts.WSL);
        assertNotNull(link);
        assertEquals(ArchiveLinkOuts.Archive.FA_PLAYER, link.archive);
        assertEquals("https://www.thefa.com/", link.url);
        assertTrue(link.requiresRegistration);
    }

    @Test
    public void unknownCompetitionHasNoLinkOut() {
        assertNull(ArchiveLinkOuts.forCompetition("bundesliga"));
        assertNull(ArchiveLinkOuts.forCompetition("epl"));
        assertNull(ArchiveLinkOuts.forCompetition(null));
        assertNull(ArchiveLinkOuts.forCompetition(""));
    }

    @Test
    public void leagueShortcutMapping() {
        assertEquals(ArchiveLinkOuts.DFB_POKAL,
                ArchiveLinkOuts.competitionKeyForLeagueShortcut("dfb"));
        assertEquals(ArchiveLinkOuts.UCL,
                ArchiveLinkOuts.competitionKeyForLeagueShortcut("ucl"));
        assertEquals(ArchiveLinkOuts.UEL,
                ArchiveLinkOuts.competitionKeyForLeagueShortcut("uel"));
        // Bundesliga 1-3 have no archive link-out: full matches sit with pay-TV.
        assertNull(ArchiveLinkOuts.competitionKeyForLeagueShortcut("bl1"));
        assertNull(ArchiveLinkOuts.competitionKeyForLeagueShortcut("bl2"));
        assertNull(ArchiveLinkOuts.competitionKeyForLeagueShortcut("bl3"));
        assertNull(ArchiveLinkOuts.competitionKeyForLeagueShortcut(null));
    }

    @Test
    public void everyRegisteredKeyResolves() {
        for (String key : ArchiveLinkOuts.competitionKeys()) {
            ArchiveLinkOuts.LinkOut link = ArchiveLinkOuts.forCompetition(key);
            assertNotNull("no link-out for key " + key, link);
            assertTrue("link URL must be https for " + key, link.url.startsWith("https://"));
            assertFalse("label must not be blank for " + key, link.label.isEmpty());
        }
        assertEquals(16, ArchiveLinkOuts.competitionKeys().size());
    }

    // ---- TheSportsDB artwork ----

    @Test
    public void parsesRealArsenalTeamArtwork() throws IOException {
        SportsDbArtworkClient.TeamArtwork team = SportsDbArtworkClient.parseTeam(
                fixture("thesportsdb-arsenal-team.json"));
        assertNotNull(team);
        assertEquals("133604", team.teamId);
        assertEquals("Arsenal", team.teamName);
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/uyhbfe1612467038.png",
                team.badgeUrl);
        assertFalse(team.logoUrl.isEmpty());
        assertFalse(team.bannerUrl.isEmpty());
        assertEquals(4, team.fanartUrls.size());
        assertEquals("Emirates Stadium", team.stadiumName);
    }

    @Test
    public void parsesRealEventArtwork() throws IOException {
        SportsDbArtworkClient.EventArtwork event = SportsDbArtworkClient.parseEvent(
                fixture("thesportsdb-arsenal-chelsea-event.json"));
        assertNotNull(event);
        assertEquals("2070119", event.eventId);
        assertEquals("Arsenal vs Chelsea", event.eventName);
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/uyhbfe1612467038.png",
                event.homeBadgeUrl);
        assertFalse(event.awayBadgeUrl.isEmpty());
        assertFalse(event.leagueBadgeUrl.isEmpty());
        assertFalse(event.posterUrl.isEmpty());
        assertFalse(event.thumbUrl.isEmpty());
        // strVideo is present on the free key in the live check — unverified candidate only.
        assertEquals("https://www.youtube.com/watch?v=_D3B-_8Na40", event.videoUrl);
        assertTrue(HighlightVerification.isYoutubeUrl(event.videoUrl));
    }

    @Test
    public void noResultIsNullNotCrash() throws IOException {
        assertNull(SportsDbArtworkClient.parseEvent(
                fixture("thesportsdb-no-result.json")));
        assertNull(SportsDbArtworkClient.parseTeam("{\"teams\":null}"));
        assertNull(SportsDbArtworkClient.parseTeam("not json"));
        assertNull(SportsDbArtworkClient.parseEvent(null));
    }

    @Test
    public void urlBuildersUseFreeKey() {
        SportsDbArtworkClient client = new SportsDbArtworkClient(new HttpGet() {
            @Override
            public String get(String url) {
                return "{}";
            }
        });
        assertEquals("https://www.thesportsdb.com/api/v1/json/123/searchteams.php?t=Arsenal",
                client.urlSearchTeam("Arsenal"));
        assertEquals("https://www.thesportsdb.com/api/v1/json/123/lookupteam.php?id=133604",
                client.urlLookupTeam("133604"));
        assertEquals("https://www.thesportsdb.com/api/v1/json/123/searchevents.php?e=Arsenal_vs_Chelsea&s=2024-2025",
                client.urlSearchEvents("Arsenal_vs_Chelsea", "2024-2025"));
    }

    @Test
    public void throttleEnforcesThirtyPerMinute() {
        SportsDbArtworkClient.Throttle throttle = new SportsDbArtworkClient.Throttle();
        assertTrue(throttle.tryAcquire(1_000L));
        assertFalse(throttle.tryAcquire(1_000L + 1_999L));
        assertTrue(throttle.tryAcquire(1_000L + 2_000L));
        assertEquals(2_000L, SportsDbArtworkClient.MIN_INTERVAL_MS);
    }

    @Test
    public void fetchUsesInjectedHttp() throws IOException {
        final String[] seenUrl = new String[1];
        HttpGet fake = new HttpGet() {
            @Override
            public String get(String url) {
                seenUrl[0] = url;
                return "{\"teams\":null}";
            }
        };
        SportsDbArtworkClient client = new SportsDbArtworkClient(fake);
        assertNull(client.fetchTeam("Arsenal"));
        assertEquals("https://www.thesportsdb.com/api/v1/json/123/searchteams.php?t=Arsenal",
                seenUrl[0]);
    }

    @Test
    public void forFixtureMatchesOnCompetitionName() {
        FixtureSearch.Fixture dfb = new FixtureSearch.Fixture();
        dfb.competition = "DFB-Pokal";
        assertEquals(ArchiveLinkOuts.DFB_PLAY_URL,
                ArchiveLinkOuts.forFixture(dfb).url);
        FixtureSearch.Fixture ucl = new FixtureSearch.Fixture();
        ucl.competition = "UEFA Champions League";
        assertEquals(ArchiveLinkOuts.UEFA_TV_URL,
                ArchiveLinkOuts.forFixture(ucl).url);
        FixtureSearch.Fixture liga = new FixtureSearch.Fixture();
        liga.competition = "Bundesliga";
        assertNull(ArchiveLinkOuts.forFixture(liga));
        assertNull(ArchiveLinkOuts.forFixture(null));
        FixtureSearch.Fixture unknown = new FixtureSearch.Fixture();
        unknown.competition = "Premier League";
        assertNull(ArchiveLinkOuts.forFixture(unknown));
    }
}
