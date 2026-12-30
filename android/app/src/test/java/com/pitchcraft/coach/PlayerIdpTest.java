package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player IDP: goal cap and validation, check-ins, due/next-step logic,
 * existing-player reuse, persistence and corrupt-blob protection.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerIdpTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    private static PlayerIdp.Plan plan() {
        PlayerIdp.Plan p = new PlayerIdp.Plan();
        p.playerId = "p1";
        p.alias = "Player 7";
        return p;
    }

    @Test
    public void addGoalEnforcesCapMeasureAndRealDate() {
        PlayerIdp.Plan p = plan();
        assertNull(PlayerIdp.addGoal(p, "technical", "Scan before receiving",
                "Looks over shoulder in 8 of 10 receptions in a rondo",
                "2027-01-19", false));
        assertEquals(1, p.openGoals());
        // Success measure is mandatory: a goal without one cannot come due.
        assertNotNull(PlayerIdp.addGoal(p, "tactical", "Goal", "  ",
                "2027-01-19", false));
        // Not a real calendar day, and not the required shape.
        assertNotNull(PlayerIdp.addGoal(p, "tactical", "Goal", "Measure",
                "2027-02-30", false));
        assertNotNull(PlayerIdp.addGoal(p, "tactical", "Goal", "Measure",
                "19.01.2027", false));
        // Health/contact text is refused by the shared player-notes filter.
        assertNotNull(PlayerIdp.addGoal(p, "physical", "Goal",
                "Ask about asthma medication", "2027-01-19", false));
        assertNull(PlayerIdp.addGoal(p, "tactical", "Second", "Measure",
                "2027-01-19", false));
        assertNull(PlayerIdp.addGoal(p, "psychosocial", "Third", "Measure",
                "2027-01-19", false));
        assertNotNull(PlayerIdp.addGoal(p, "technical", "Fourth", "Measure",
                "2027-01-19", false));
        assertEquals(3, p.openGoals());
        // Unknown area falls back instead of storing a free-form value.
        p.goals.get(0).done = true;
        assertNull(PlayerIdp.addGoal(p, "nonsense", "Fourth", "Measure",
                "2027-01-19", false));
        assertEquals("technical", p.goals.get(3).area);
    }

    @Test
    public void checkInsValidateRatingAndDriveTrend() {
        PlayerIdp.Plan p = plan();
        PlayerIdp.addGoal(p, "technical", "First touch away from pressure",
                "Touch out of feet in small-sided games", "2027-01-19", false);
        PlayerIdp.Goal g = p.goals.get(0);
        assertNotNull(PlayerIdp.addCheckIn(g, 0, "note", "2026-12-22", false));
        assertNotNull(PlayerIdp.addCheckIn(g, 6, "note", "2026-12-22", false));
        assertNull(PlayerIdp.addCheckIn(g, 2, "Still closed body shape",
                "2026-12-22", false));
        assertNull(PlayerIdp.addCheckIn(g, 3, "", "2026-12-29", false));
        assertNull(PlayerIdp.addCheckIn(g, 4, "Scanning earlier", "2027-01-05", false));
        assertEquals(4, g.latestRating());
        assertEquals(2, g.trend());
        assertEquals(3, p.checkInCount());
    }

    @Test
    public void nextStepFollowsDueAndCheckInStateInBothLanguages() {
        PlayerIdp.Plan p = plan();
        assertTrue(p.nextStep("2026-12-22", false).contains("first goal"));
        assertTrue(p.nextStep("2026-12-22", true).contains("Nächster Schritt"));
        PlayerIdp.addGoal(p, "technical", "Scan before receiving", "Measure",
                "2026-12-20", false);
        // Overdue review outranks the missing check-in.
        assertTrue(p.nextStep("2026-12-22", false).contains("overdue"));
        assertEquals(1, p.reviewsDue("2026-12-22"));
        p.goals.get(0).reviewDate = "2027-01-19";
        assertEquals(0, p.reviewsDue("2026-12-22"));
        assertTrue(p.nextStep("2026-12-22", false).contains("first check-in"));
        PlayerIdp.addCheckIn(p.goals.get(0), 2, "note", "2026-12-22", false);
        assertTrue(p.nextStep("2026-12-22", false).contains("rated low"));
        PlayerIdp.addCheckIn(p.goals.get(0), 4, "note", "2026-12-29", false);
        assertTrue(p.nextStep("2026-12-29", false).contains("2027-01-19"));
        p.goals.get(0).done = true;
        assertTrue(p.nextStep("2026-12-29", false).contains("next cycle"));
    }

    @Test
    public void existingPlayersAreReusedReadOnlyAndNeverInvented() {
        String blob = "{\"players\":["
                + "{\"id\":\"pabc\",\"alias\":\"Player 7\",\"ageBand\":\"u14\"},"
                + "{\"alias\":\"Player 9\"},"
                + "{\"id\":\"px\",\"alias\":\"\"},"
                + "\"not-a-player\"]}";
        List<PlayerIdp.PlayerRef> refs = PlayerIdp.parseExistingPlayers(blob);
        assertEquals(2, refs.size());
        assertEquals("pabc", refs.get(0).id);
        assertEquals("u14", refs.get(0).ageBand);
        assertEquals("alias:player 9", refs.get(1).id);
        assertTrue(PlayerIdp.parseExistingPlayers("").isEmpty());
        assertTrue(PlayerIdp.parseExistingPlayers("{corrupt").isEmpty());
        assertTrue(PlayerIdp.parseExistingPlayers(null).isEmpty());
    }

    @Test
    public void saveRoundTripsAndCorruptBlobIsNeverOverwritten() {
        MapStore store = new MapStore();
        PlayerIdp idp = new PlayerIdp(store);
        PlayerIdp.Plan p = plan();
        PlayerIdp.addGoal(p, "tactical", "Show for the ball between lines",
                "Receives on half-turn in build-up", "2027-01-19", false);
        PlayerIdp.addCheckIn(p.goals.get(0), 3, "Better angles", "2026-12-22", false);
        assertNotNull(idp.save(p));
        PlayerIdp.Plan back = idp.planFor("p1");
        assertNotNull(back);
        assertEquals("Player 7", back.alias);
        assertEquals(1, back.openGoals());
        assertEquals("Receives on half-turn in build-up",
                back.goals.get(0).successMeasure);
        assertEquals(3, back.goals.get(0).latestRating());

        store.put(PlayerIdp.KEY, "{corrupt");
        assertNull(idp.save(plan()));
        assertEquals("{corrupt", store.get(PlayerIdp.KEY, ""));
    }

    @Test
    public void fullNameAliasIsRefusedAtSave() {
        PlayerIdp.Plan p = plan();
        p.alias = "Max Mustermann";
        assertNull(new PlayerIdp(new MapStore()).save(p));
    }

    @Test
    public void dateMathHandlesLeapYears() {
        assertTrue(PlayerIdp.isValidDate("2028-02-29"));
        assertEquals(1, PlayerIdp.epochDay("2028-03-01")
                - PlayerIdp.epochDay("2028-02-29"));
        assertEquals(28, PlayerIdp.epochDay("2027-01-19")
                - PlayerIdp.epochDay("2026-12-22"));
    }

    @Test
    public void deleteAndDeleteAllRemovePlans() {
        MapStore store = new MapStore();
        PlayerIdp idp = new PlayerIdp(store);
        assertNotNull(idp.save(plan()));
        PlayerIdp.Plan other = plan();
        other.playerId = "p2";
        assertNotNull(idp.save(other));
        assertEquals(2, idp.all().size());
        // Delete-player path: only that player's plan goes (audit F-03).
        idp.delete("p1");
        assertEquals(1, idp.all().size());
        assertNull(idp.planFor("p1"));
        assertNotNull(idp.planFor("p2"));
        // Clear-everything path: no plan survives.
        idp.deleteAll();
        assertTrue(idp.all().isEmpty());
    }

    @Test
    public void playerExportIncludesIdpPlans() throws Exception {
        JSONObject data = new JSONObject()
                .put("players", new org.json.JSONArray()
                        .put(new JSONObject().put("id", "p1").put("alias", "Player 7")))
                .put("safeguarding", new JSONObject());
        String idpRaw = "[{\"playerId\":\"p1\",\"alias\":\"Player 7\",\"goals\":[]}]";
        JSONObject out = new JSONObject(PlayerDevelopmentView.exportJson(data, idpRaw));
        assertEquals(1, out.getJSONArray("players").length());
        assertEquals(1, out.getJSONArray("idp").length());
        assertEquals("p1", out.getJSONArray("idp").getJSONObject(0).getString("playerId"));
        // Corrupt IDP blob is exported raw, never silently dropped.
        JSONObject corrupt = new JSONObject(
                PlayerDevelopmentView.exportJson(data, "{not json"));
        assertEquals("{not json", corrupt.getString("idpRaw"));
        // No IDP yet: explicit empty array.
        JSONObject empty = new JSONObject(PlayerDevelopmentView.exportJson(data, ""));
        assertEquals(0, empty.getJSONArray("idp").length());
    }
}
