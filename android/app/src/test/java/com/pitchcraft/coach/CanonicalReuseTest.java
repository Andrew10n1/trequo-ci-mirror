package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 — Data Depth (FEAT-16): the canonical 12, reused deep — the same
 * matches across S4/S7/S8/S16, Decision Trainer, Match Lab and the simulator
 * opponent profiles, with the one-page brief per match.
 *
 * <p>The 12 ids were re-verified live against the StatsBomb open data on
 * 11 Dec 2026 (hudl/open-data matches index). The briefs asset is generated
 * from the library file itself, so this test pins that the two agree: same
 * 12 ids, same brief/teaches text, same anchored moments.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CanonicalReuseTest {

    /** The 12 canonical ids, in library order (verified live 11 Dec 2026). */
    static final long[] CANONICAL_IDS = {
        8658L, 7545L, 7582L, 8650L, 7554L, 7541L, 7584L, 7563L,
        3857300L, 3869685L, 3794686L, 16196L
    };

    /** Loads the library from the app's own assets, or fails loudly. Robolectric serves the
     * merged debug assets because the build sets {@code unitTests.includeAndroidResources}. */
    static Context loadedContext() throws Exception {
        CanonicalLibrary.resetForTests();
        Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        CanonicalLibrary.ensureLoaded(ctx);
        assertEquals(CanonicalLibrary.State.READY, CanonicalLibrary.state());
        return ctx;
    }

    @Test
    public void libraryHoldsExactlyTheTwelveVerifiedMatches() throws Exception {
        loadedContext();
        List<CanonicalLibrary.Match> all = CanonicalLibrary.all();
        assertEquals(12, all.size());
        assertEquals(CanonicalLibrary.EXPECTED_MATCHES, 12);
        List<Long> ids = new ArrayList<>();
        for (CanonicalLibrary.Match m : all) ids.add(m.matchId);
        List<Long> expected = new ArrayList<>();
        for (long id : CANONICAL_IDS) expected.add(id);
        assertEquals(expected, ids);
        // Spots, as verified live: the final, the shock, the clasico.
        CanonicalLibrary.Match finalMatch = CanonicalLibrary.byId(8658L);
        assertEquals("France", finalMatch.home);
        assertEquals("Croatia", finalMatch.away);
        assertEquals(4, finalMatch.homeScore);
        assertEquals(2, finalMatch.awayScore);
        assertEquals("2018-07-15", finalMatch.date);
        assertEquals("Final", finalMatch.stage);
        CanonicalLibrary.Match shock = CanonicalLibrary.byId(3857300L);
        assertEquals("Argentina", shock.home);
        assertEquals("Saudi Arabia", shock.away);
        assertEquals(1, shock.homeScore);
        assertEquals(2, shock.awayScore);
        CanonicalLibrary.Match clasico = CanonicalLibrary.byId(16196L);
        assertEquals("Real Madrid", clasico.home);
        assertEquals("Barcelona", clasico.away);
        assertEquals(0, clasico.homeScore);
        assertEquals(1, clasico.awayScore);
        assertNull(CanonicalLibrary.byId(999999L));
        assertTrue(CanonicalLibrary.isCanonical(8658L));
        assertFalse(CanonicalLibrary.isCanonical(999999L));
        assertTrue(CanonicalReuse.isCanonical(8658L));
        assertFalse(CanonicalReuse.isCanonical(999999L));
    }

    @Test
    public void everyCanonicalMatchIsReusedAcrossTheSkills() throws Exception {
        loadedContext();
        for (long id : CANONICAL_IDS) {
            List<CanonicalReuse.Site> sites = CanonicalReuse.sitesFor(id);
            // Every canonical match is used by all four Learn skills + Match Lab.
            assertTrue("S4 missing for " + id, sites.contains(CanonicalReuse.Site.S4));
            assertTrue("S7 missing for " + id, sites.contains(CanonicalReuse.Site.S7));
            assertTrue("S8 missing for " + id, sites.contains(CanonicalReuse.Site.S8));
            assertTrue("S16 missing for " + id, sites.contains(CanonicalReuse.Site.S16));
            assertTrue("MATCH_LAB missing for " + id, sites.contains(CanonicalReuse.Site.MATCH_LAB));
        }
        // The Decision Trainer freezes 6 of the 12; the simulator profiles 8.
        assertEquals(6, CanonicalReuse.DECISION_TRAINER_MATCHES.size());
        assertEquals(8, CanonicalReuse.SIMULATOR_MATCHES.size());
        assertTrue(CanonicalReuse.DECISION_TRAINER_MATCHES.contains(8658L));
        assertTrue(CanonicalReuse.DECISION_TRAINER_MATCHES.contains(3857300L));
        assertFalse(CanonicalReuse.DECISION_TRAINER_MATCHES.contains(16196L));
        assertTrue(CanonicalReuse.SIMULATOR_MATCHES.contains(16196L));
        assertFalse(CanonicalReuse.SIMULATOR_MATCHES.contains(7582L));
        // matchesFor: all 12 at S16, 6 at the Decision Trainer, 8 at the simulator.
        assertEquals(12, CanonicalReuse.matchesFor(CanonicalReuse.Site.S16).size());
        assertEquals(12, CanonicalReuse.matchesFor(CanonicalReuse.Site.MATCH_LAB).size());
        assertEquals(6, CanonicalReuse.matchesFor(CanonicalReuse.Site.DECISION_TRAINER).size());
        assertEquals(8, CanonicalReuse.matchesFor(CanonicalReuse.Site.SIMULATOR).size());
        assertTrue(CanonicalReuse.matchesFor(null).isEmpty());
    }

    @Test
    public void rolesAskEachSiteItsOwnQuestion() throws Exception {
        loadedContext();
        CanonicalLibrary.Match m = CanonicalLibrary.byId(8658L);
        assertNotNull(m);
        CanonicalReuse.Role s4 = CanonicalReuse.role(8658L, CanonicalReuse.Site.S4, m.teaches);
        assertTrue(s4.question.contains("What happened"));
        assertTrue(s4.question.contains(m.teaches));
        CanonicalReuse.Role s16 = CanonicalReuse.role(8658L, CanonicalReuse.Site.S16, m.teaches);
        assertTrue(s16.question.contains("numbers"));
        assertTrue(s16.question.contains("can they not say"));
        CanonicalReuse.Role sim = CanonicalReuse.role(8658L, CanonicalReuse.Site.SIMULATOR, m.teaches);
        assertTrue(sim.question.contains("Play the losing side"));
        assertNull(CanonicalReuse.role(8658L, null, m.teaches));
    }

    @Test
    public void briefsMirrorTheLibraryExactly() throws Exception {
        Context ctx = loadedContext();
        List<CanonicalReuse.Brief> briefs = CanonicalReuse.briefs(ctx);
        assertEquals(12, briefs.size());
        for (int i = 0; i < CANONICAL_IDS.length; i++) {
            CanonicalReuse.Brief b = briefs.get(i);
            assertEquals(CANONICAL_IDS[i], b.matchId);
            CanonicalLibrary.Match m = CanonicalLibrary.byId(b.matchId);
            assertNotNull(m);
            assertEquals(m.home + " v " + m.away, b.title);
            // The brief text is the library's own text, copied verbatim.
            assertEquals(m.brief, b.brief);
            assertEquals(m.teaches, b.teaches);
            // The moments are the library's anchored moments: 3–5 each, same event ids.
            assertTrue(b.moments.size() >= 3 && b.moments.size() <= 5);
            assertEquals(m.moments.size(), b.moments.size());
            for (int j = 0; j < m.moments.size(); j++) {
                assertEquals(m.moments.get(j).eventId, b.moments.get(j).eventId);
                assertEquals(m.moments.get(j).minute, b.moments.get(j).minute);
                assertEquals(m.moments.get(j).description, b.moments.get(j).label);
            }
        }
        // briefFor + the map agree with the list.
        CanonicalReuse.Brief finalBrief = CanonicalReuse.briefFor(ctx, 8658L);
        assertNotNull(finalBrief);
        assertEquals("France v Croatia", finalBrief.title);
        assertTrue(finalBrief.teaches.contains("set-piece"));
        assertNull(CanonicalReuse.briefFor(ctx, 999999L));
        Map<Long, CanonicalReuse.Brief> byId = CanonicalReuse.briefsByMatchId(ctx);
        assertEquals(12, byId.size());
        assertEquals(finalBrief.matchId, byId.get(8658L).matchId);
        // A null context degrades to no briefs, never a crash.
        assertTrue(CanonicalReuse.briefs(null).isEmpty());
        assertNull(CanonicalReuse.briefFor(null, 8658L));
    }

    @Test
    public void opponentProfilesPlayTheLosingSide() throws Exception {
        Context ctx = loadedContext();
        // France–Croatia final: play as Croatia, against France.
        CanonicalLibrary.Match finalMatch = CanonicalLibrary.byId(8658L);
        CanonicalReuse.OpponentProfile france = CanonicalReuse.opponentProfile(ctx, 8658L, finalMatch);
        assertNotNull(france);
        assertEquals("Croatia", france.playAs);
        assertEquals("France", france.opponent);
        assertEquals(finalMatch.teaches, france.lesson);
        assertEquals(5, france.moments.size());
        // Argentina–Saudi Arabia: play as Argentina, against Saudi Arabia.
        CanonicalLibrary.Match shock = CanonicalLibrary.byId(3857300L);
        CanonicalReuse.OpponentProfile arg = CanonicalReuse.opponentProfile(ctx, 3857300L, shock);
        assertEquals("Argentina", arg.playAs);
        assertEquals("Saudi Arabia", arg.opponent);
        // The clasico: Real Madrid lost 0–1, so play as Real Madrid.
        CanonicalLibrary.Match clasico = CanonicalLibrary.byId(16196L);
        assertEquals("Real Madrid", CanonicalReuse.losingSide(clasico));
        CanonicalReuse.OpponentProfile clasicoProfile = CanonicalReuse.opponentProfile(ctx, 16196L, clasico);
        assertEquals("Real Madrid", clasicoProfile.playAs);
        assertEquals("Barcelona", clasicoProfile.opponent);
        // A draw has no losing side: the away team plays as (the chaser).
        CanonicalLibrary.Match draw = CanonicalLibrary.byId(7563L); // Denmark 0–0 France
        assertEquals(0, draw.homeScore);
        assertEquals(0, draw.awayScore);
        assertEquals("France", CanonicalReuse.losingSide(draw));
        // A match the simulator does not profile gives no profile.
        assertNull(CanonicalReuse.opponentProfile(ctx, 7582L, CanonicalLibrary.byId(7582L)));
        assertNull(CanonicalReuse.opponentProfile(ctx, 8658L, null));
        assertEquals("", CanonicalReuse.losingSide(null));
    }

    @Test
    public void briefsAssetIsValidJsonWithTwelveEntries() throws Exception {
        JSONObject parsed;
        try (java.io.InputStream in = org.robolectric.RuntimeEnvironment.getApplication()
                .getAssets().open("statsbomb/canonical_briefs.json")) {
            parsed = new JSONObject(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
        assertEquals(1, parsed.optInt("schemaVersion", 0));
        assertEquals(12, parsed.optJSONArray("briefs").length());
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < parsed.optJSONArray("briefs").length(); i++) {
            ids.add(parsed.optJSONArray("briefs").optJSONObject(i).optLong("matchId", 0));
        }
        Set<Long> expected = new HashSet<>();
        for (long id : CANONICAL_IDS) expected.add(id);
        assertEquals(expected, ids);
    }
}
