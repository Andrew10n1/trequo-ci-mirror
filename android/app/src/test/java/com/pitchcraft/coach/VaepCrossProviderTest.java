package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Cross-provider VAEP lane (29 Dec 2026): the Wyscout adapter must not
 * drop penalty / free-kick-shot / own-goal events (the only record of
 * those goals in the raw and mirror files), shootout kicks stay out,
 * and the measured Wyscout reading carries its denominators EN+DE.
 * Measured numbers: docs/vaep-cross-provider-2026-12-29.md (WC 2018
 * 64 matches / 103,497 actions, Euro 2016 51 / 80,237; goals recovered
 * 157+12 own goals = 169 and 105+3 = 108, the tournament totals;
 * big-5 leagues 2017/18 all 1,826 matches / 3,003,622 actions, 5/5
 * groups readable, worst skill 0.107).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VaepCrossProviderTest {

    private static JSONObject raw(int eventId, int subEventId, String period,
            int... tags) throws Exception {
        StringBuilder tagJson = new StringBuilder();
        for (int t : tags) {
            if (tagJson.length() > 0) tagJson.append(',');
            tagJson.append("{\"id\":").append(t).append('}');
        }
        return new JSONObject("{\"id\":1,\"eventId\":" + eventId
                + ",\"subEventId\":" + subEventId
                + ",\"matchPeriod\":\"" + period + "\",\"eventSec\":600"
                + ",\"teamId\":7,\"playerId\":9,\"tags\":[" + tagJson + "]"
                + ",\"positions\":[{\"x\":90,\"y\":50},{\"x\":100,\"y\":50}]}");
    }

    private static List<StatsBombStore.Event> convert(JSONObject e) {
        Map<String, String> teams = new HashMap<>();
        teams.put("7", "Team Seven");
        return WyscoutAdapter.convertEvent(e, null, 0, teams,
                new HashMap<>());
    }

    @Test
    public void penaltyGoalBecomesShotGoal() throws Exception {
        List<StatsBombStore.Event> out = convert(
                raw(WyscoutAdapter.FREE_KICK, WyscoutAdapter.FK_PENALTY,
                        "2H", WyscoutAdapter.TAG_GOAL, 1207));
        assertEquals(1, out.size());
        assertEquals("Shot", out.get(0).type);
        assertEquals("Goal", out.get(0).outcome);
        assertTrue(StatsBombStore.isGoal(out.get(0)));
    }

    @Test
    public void freeKickShotAndShootoutHandling() throws Exception {
        List<StatsBombStore.Event> fk = convert(
                raw(WyscoutAdapter.FREE_KICK,
                        WyscoutAdapter.FK_FREE_KICK_SHOT, "1H",
                        WyscoutAdapter.TAG_GOAL, 1203));
        assertEquals(1, fk.size());
        assertEquals("Shot", fk.get(0).type);
        assertEquals("From Free Kick", fk.get(0).playPattern);
        // Shootout kicks are not match play: never a goal or a label.
        assertEquals(0, convert(raw(WyscoutAdapter.FREE_KICK,
                WyscoutAdapter.FK_PENALTY, "P",
                WyscoutAdapter.TAG_GOAL, 1207)).size());
    }

    @Test
    public void ownGoalTagSurvivesOnClearance() throws Exception {
        List<StatsBombStore.Event> out = convert(
                raw(WyscoutAdapter.OTHERS_ON_BALL,
                        WyscoutAdapter.OTHERS_CLEARANCE, "2H",
                        WyscoutAdapter.TAG_OWN_GOAL));
        assertEquals(1, out.size());
        assertEquals("Own Goal", out.get(0).outcome);
    }

    private static java.util.Set<Double> numbersIn(String text) {
        java.util.Set<Double> out = new java.util.HashSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("[0-9][0-9,]*(?:\\.[0-9]+)?").matcher(text);
        while (m.find()) {
            out.add(Double.parseDouble(m.group().replace(",", "")));
        }
        return out;
    }

    @Test
    public void crossProviderReadingCarriesDenominators() {
        String en = VaepValidationScreen.crossProviderReading(false);
        String de = VaepValidationScreen.crossProviderReading(true);
        // Behaviour: the measured denominators/AUCs are present as
        // numbers in both languages (parsed, not exact-string pinned).
        java.util.Set<Double> enNums = numbersIn(en);
        java.util.Set<Double> deNums = numbersIn(de);
        for (double expected : new double[] {64, 103497, 51, 80237,
                0.795, 0.783, 1826, 3003622, 0.107, 0.793, 0.822}) {
            assertTrue("EN missing " + expected, enNums.contains(expected));
        }
        for (double expected : new double[] {64, 103497, 51, 80237,
                1826, 3003622}) {
            assertTrue("DE missing " + expected, deNums.contains(expected));
        }
        assertTrue(!en.equals(de));
        assertEquals(115, VaepValidationScreen.XP_WC_MATCHES
                + VaepValidationScreen.XP_EURO_MATCHES);
        assertEquals(183734, VaepValidationScreen.XP_WC_ACTIONS
                + VaepValidationScreen.XP_EURO_ACTIONS);
        assertEquals(5, VaepValidationScreen.XP_LEAGUE_GROUPS);
        assertEquals(1826, VaepValidationScreen.XP_LEAGUE_MATCHES);
        assertEquals(3003622, VaepValidationScreen.XP_LEAGUE_ACTIONS);
        assertTrue(VaepValidationScreen.XP_LEAGUE_WORST_SKILL > 0);
        assertTrue(VaepValidationScreen.XP_LEAGUE_SCORE_AUC_MIN
                < VaepValidationScreen.XP_LEAGUE_SCORE_AUC_MAX);
        assertTrue(VaepValidationScreen.XP_LEAGUE_CONCEDE_AUC_MIN
                < VaepValidationScreen.XP_LEAGUE_CONCEDE_AUC_MAX);
    }
}
