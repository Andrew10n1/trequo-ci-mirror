package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Opponent profiles (Lane 2). Every profile must have a valid formation, a source of exactly
 * "statsbomb" or "authored", and a non-empty source note — and every number a StatsBomb profile
 * cites must match the bundled sample, re-counted here from the asset with the same rules as
 * js/statsbomb.js (a pass with no outcome counts complete; a goal is outcome "Goal" on a Shot;
 * progressive = endX - x >= 10). JVM only, via Robolectric for the assets.
 *
 * Written, not run here — no Android SDK / Gradle in this environment. Run with
 * ./gradlew :app:testDebugUnitTest before trusting it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchOpponentProfilesTest {

    @Test
    public void everyProfileHasValidFormationSourceAndNote() {
        assertFalse(MatchOpponentProfiles.ALL.isEmpty());
        Set<String> ids = new HashSet<>();
        for (OpponentProfile p : MatchOpponentProfiles.ALL) {
            assertTrue("duplicate id " + p.id, ids.add(p.id));
            assertTrue("bad formation for " + p.id,
                    GameLabEngine.indexOf(GameLabEngine.FORMATIONS, p.formation) >= 0);
            assertTrue("bad source for " + p.id,
                    "statsbomb".equals(p.source) || "authored".equals(p.source));
            assertNotNull("null sourceNote for " + p.id, p.sourceNote);
            assertFalse("empty sourceNote for " + p.id, p.sourceNote.trim().isEmpty());
            assertTrue("lineHeight out of range for " + p.id, p.lineHeight >= 0 && p.lineHeight <= 1);
            assertTrue("bad weakness for " + p.id,
                    GameLabEngine.indexOf(GameLabEngine.ACTIONS, p.weakness) >= 0);
            assertNotNull("null strengths for " + p.id, p.strengths);
            assertTrue("no strengths for " + p.id, p.strengths.length > 0);
        }
    }

    @Test
    public void authoredProfilesMatchGameLabArchetypes() {
        assertEquals(4, MatchOpponentProfiles.authored().size());
        // Profile id per OPP_KEYS index: highPress, lowBlock, counter, possession.
        String[] ids = {"high-press", "low-block", "counter", "possession"};
        for (int i = 0; i < GameLabEngine.OPP_KEYS.length; i++) {
            OpponentProfile p = MatchOpponentProfiles.byId(ids[i]);
            assertNotNull("missing authored profile for " + GameLabEngine.OPP_KEYS[i], p);
            assertEquals(GameLabEngine.OPP_LINE[i], p.lineHeight, 0.001);
            assertEquals(GameLabEngine.OPP_WEAKNESS[i], p.weakness);
            assertTrue(p.sourceNote.contains("Authored profile"));
        }
    }

    @Test
    public void byIdReturnsNullForUnknown() {
        assertNull(MatchOpponentProfiles.byId("no-such-opponent"));
        assertNull(MatchOpponentProfiles.byId(null));
    }

    @Test
    public void statsBombProfilesCiteTheBundledSample() throws Exception {
        SampleCounts c = countSample();
        // The numbers the task pins for the bundled sample (78 events, 23 shots, 5 shot-goals, xG 2.58).
        assertEquals(78, c.events);
        assertEquals(23, c.shots);
        assertEquals(5, c.goals);
        assertEquals(2.58, c.xg, 0.01);

        OpponentProfile france = MatchOpponentProfiles.byId("france-2018-final");
        OpponentProfile croatia = MatchOpponentProfiles.byId("croatia-2018-final");
        assertNotNull(france);
        assertNotNull(croatia);
        assertEquals("statsbomb", france.source);
        assertEquals("statsbomb", croatia.source);

        // France, re-counted from the sample: 8 shots, 3 goals, xG 1.10; 11 passes, 9 complete, 3 progressive.
        assertEquals(8, c.franceShots);
        assertEquals(3, c.franceGoals);
        assertEquals(1.10, c.franceXg, 0.01);
        assertEquals(11, c.francePasses);
        assertEquals(9, c.franceCompletePasses);
        assertEquals(3, c.franceProgressive);
        assertTrue(france.sourceNote.contains("match 8658"));
        assertTrue(france.sourceNote.contains("8 shots, 3 goals, xG 1.10"));
        assertTrue(france.sourceNote.contains("11 passes, 9 complete"));
        assertTrue(france.sourceNote.contains("first 30 passes"));

        // Croatia, re-counted from the sample: 15 shots, 2 goals, xG 1.48; 19 passes, 17 complete, 3 progressive.
        assertEquals(15, c.croatiaShots);
        assertEquals(2, c.croatiaGoals);
        assertEquals(1.48, c.croatiaXg, 0.01);
        assertEquals(19, c.croatiaPasses);
        assertEquals(17, c.croatiaCompletePasses);
        assertEquals(3, c.croatiaProgressive);
        assertTrue(croatia.sourceNote.contains("match 8658"));
        assertTrue(croatia.sourceNote.contains("15 shots, 2 goals, xG 1.48"));
        assertTrue(croatia.sourceNote.contains("19 passes, 17 complete"));
        assertTrue(croatia.sourceNote.contains("first 30 passes"));

        // Both notes name the match and the data, and say the sample is trimmed.
        assertTrue(france.sourceNote.contains("StatsBomb open data, France v Croatia 2018 World Cup Final"));
        assertTrue(croatia.sourceNote.contains("StatsBomb open data, France v Croatia 2018 World Cup Final"));
    }

    @Test
    public void statsBombStylesFollowTheArchetypes() {
        // Derived styles reuse the archetype line/weakness from OPP_LINE / OPP_WEAKNESS.
        OpponentProfile france = MatchOpponentProfiles.byId("france-2018-final");
        OpponentProfile croatia = MatchOpponentProfiles.byId("croatia-2018-final");
        assertEquals("Counter-attack", france.style);
        assertEquals(0.4, france.lineHeight, 0.001);
        assertEquals("restDefence", france.weakness);
        assertEquals("Possession", croatia.style);
        assertEquals(0.6, croatia.lineHeight, 0.001);
        assertEquals("directCounter", croatia.weakness);
    }

    private static final class SampleCounts {
        int events, shots, goals;
        double xg;
        int franceShots, franceGoals, francePasses, franceCompletePasses, franceProgressive;
        double franceXg;
        int croatiaShots, croatiaGoals, croatiaPasses, croatiaCompletePasses, croatiaProgressive;
        double croatiaXg;
    }

    /** Same counting rules as js/statsbomb.js, over the raw bundled sample. */
    private static SampleCounts countSample() throws Exception {
        InputStream in = RuntimeEnvironment.getApplication().getAssets()
                .open("statsbomb/sample-france-croatia-2018-final.json");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
        JSONObject file = new JSONObject(text);
        assertEquals(8658, file.getJSONObject("match").getInt("id"));
        JSONArray events = file.getJSONArray("events");
        SampleCounts c = new SampleCounts();
        c.events = events.length();
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.getJSONObject(i);
            String type = e.getJSONObject("type").getString("name");
            String team = e.getJSONObject("team").getString("name");
            boolean france = "France".equals(team);
            if ("Shot".equals(type)) {
                JSONObject shot = e.optJSONObject("shot");
                double xg = shot == null ? 0 : shot.optDouble("statsbomb_xg", 0);
                String outcome = shot == null || shot.isNull("outcome") ? ""
                        : shot.getJSONObject("outcome").getString("name");
                c.shots++;
                c.xg += xg;
                if ("Goal".equals(outcome)) c.goals++;
                if (france) { c.franceShots++; c.franceXg += xg; if ("Goal".equals(outcome)) c.franceGoals++; }
                else { c.croatiaShots++; c.croatiaXg += xg; if ("Goal".equals(outcome)) c.croatiaGoals++; }
            } else if ("Pass".equals(type)) {
                JSONObject pass = e.optJSONObject("pass");
                String outcome = pass == null || pass.isNull("outcome") ? ""
                        : pass.getJSONObject("outcome").getString("name");
                boolean complete = !"Incomplete".equals(outcome) && !"Out".equals(outcome)
                        && !"Pass Offside".equals(outcome) && !"Unknown".equals(outcome);
                boolean progressive = false;
                if (e.has("location") && pass != null && pass.has("end_location")) {
                    JSONArray loc = e.getJSONArray("location");
                    JSONArray end = pass.getJSONArray("end_location");
                    if (loc.length() >= 1 && end.length() >= 1) {
                        progressive = end.getDouble(0) - loc.getDouble(0) >= 10;
                    }
                }
                if (france) {
                    c.francePasses++;
                    if (complete) c.franceCompletePasses++;
                    if (progressive) c.franceProgressive++;
                } else {
                    c.croatiaPasses++;
                    if (complete) c.croatiaCompletePasses++;
                    if (progressive) c.croatiaProgressive++;
                }
            }
        }
        return c;
    }
}
