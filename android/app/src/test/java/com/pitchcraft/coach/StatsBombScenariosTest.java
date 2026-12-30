package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 2 (decision scenarios from real events), video + data study,
 * 2026-12-03. Plain JVM, no Android classes. Written, not run: no compile / test /
 * device / CI is possible in this environment.
 *
 * Numbers mirror tests/statsbomb-analysis.test.js on the same fixture
 * ({@link StatsBombAnalysisTest#FIXTURE}); the JS run confirmed them (16/16), and
 * the 7 scenarios from the real bundled sample were validated through the JS
 * DecisionEngine.review (strong + risky paths).
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombScenariosTest {

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    private static List<StatsBombScenarios.Scenario> scenarios() {
        return StatsBombScenarios.scenarios(events(), "France", "Croatia",
                "France v Croatia 2018", "test fixture");
    }

    private static StatsBombScenarios.Scenario find(List<StatsBombScenarios.Scenario> list, String id) {
        for (StatsBombScenarios.Scenario s : list) {
            if (id.equals(s.id)) return s;
        }
        fail("no scenario " + id);
        return null;
    }

    @Test
    public void scenariosAreDataBackedDecisionsInDecisionEngineShape() throws Exception {
        List<StatsBombScenarios.Scenario> list = scenarios();
        // 3 from deepening 2 (shot, line, carry) + tempo and pressing from deepening 3
        // + progressive-pass leader and pass direction from deepening 4 (Pogba leads
        // 2-1, 5 of 8 passes go forward); the lane stays below its 60% threshold on
        // this fixture (4 of 8 through the centre), and France scored what it created
        // (0.55 xG, 1 goal), so no finishing scenario.
        assertEquals(7, list.size());
        for (StatsBombScenarios.Scenario s : list) {
            assertTrue(s.id.startsWith("sb:france-v-croatia-2018:"));
            assertEquals(3, s.options.size());
            int strong = 0;
            for (StatsBombScenarios.Option o : s.options) {
                if ("strong".equals(o.verdict)) strong++;
            }
            assertEquals(1, strong);
            assertEquals("strong", s.options.get(0).verdict);
            assertNotNull(s.strongOption());
            assertEquals(3, s.cues.size());
            assertEquals(1, s.sources.size());
            assertFalse(s.judgment.isEmpty());
            assertFalse(s.check.isEmpty());
            assertFalse(s.setup.isEmpty());
            assertFalse(s.question.isEmpty());
            // DecisionEngine JSON round-trips: id, theme, title, setup, question, sources,
            // judgment, cues, options, and the extra "check" the engine ignores.
            JSONObject json = s.toJson();
            assertEquals(s.id, json.optString("id"));
            assertEquals(3, json.optJSONArray("options").length());
            assertEquals(3, json.optJSONArray("cues").length());
            assertEquals("strong", json.optJSONArray("options").optJSONObject(0).optString("v"));
        }
    }

    @Test
    public void shotScenarioReadsTheBestChanceXg() {
        StatsBombScenarios.Scenario shot =
                find(scenarios(), "sb:france-v-croatia-2018:shot-france-20");
        assertTrue(shot.strongOption().text.contains("once in 4 tries"));
        assertTrue(shot.strongOption().why.contains("0.25 xG"));
        assertTrue(shot.check.contains("0.25 xG"));
    }

    @Test
    public void lineScenarioNamesTheTrueBandAndTwoDifferentDistractors() {
        StatsBombScenarios.Scenario line =
                find(scenarios(), "sb:france-v-croatia-2018:line-france-60");
        assertTrue(line.strongOption().text.contains("In the middle third — 50 yards out on average"));
        assertNotEquals(line.options.get(1).text, line.options.get(2).text);
        assertTrue(line.options.get(1).text.contains("Deep"));
        assertTrue(line.options.get(2).text.contains("High"));
        // Fixture line rests on 5 located actions (< 15): the band must be
        // labelled provisional in the trim cue, not presented as settled.
        boolean provisional = false;
        for (StatsBombScenarios.Cue cue : line.cues) {
            if (cue.why.contains("Only 5 located defensive actions")
                    && cue.why.contains("provisional")) provisional = true;
        }
        assertTrue("thin line band labelled provisional", provisional);
    }

    @Test
    public void carryScenarioNamesTheProgressiveCarry() {
        StatsBombScenarios.Scenario carry =
                find(scenarios(), "sb:france-v-croatia-2018:carry-18");
        assertTrue(carry.strongOption().text.contains("Progressive"));
        assertTrue(carry.setup.contains("15.8"));
    }

    @Test
    public void scenariosSaySoWhenNoCarryWasProgressive() {
        List<StatsBombStore.Event> noCarry = new ArrayList<>();
        for (StatsBombStore.Event e : events()) {
            if (!"Carry".equals(e.type)) noCarry.add(e);
        }
        List<StatsBombScenarios.Scenario> list = StatsBombScenarios.scenarios(
                noCarry, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario carry = null;
        for (StatsBombScenarios.Scenario s : list) {
            if (s.id.startsWith("sb:france-v-croatia-2018:carry-none")) carry = s;
        }
        assertNotNull(carry);
        assertTrue(carry.strongOption().text.contains("Nobody progressed the ball by carrying"));
    }

    @Test
    public void setPieceScenarioAppearsOnceAPatternHasTwoShots() throws Exception {
        List<StatsBombStore.Event> withTwo = new ArrayList<>(events());
        String extra = "{\"id\":\"sp5\",\"index\":29,\"period\":1,\"minute\":36,\"second\":0,\"type\":\"Shot\","
                + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":110,\"y\":35,\"endX\":120,\"endY\":40,"
                + "\"outcome\":\"Off T\",\"xg\":0.05,\"bodyPart\":\"Right Foot\",\"playPattern\":\"From Corner\"}";
        withTwo.add(StatsBombStore.parseEvent(new JSONObject(extra)));
        List<StatsBombScenarios.Scenario> list = StatsBombScenarios.scenarios(
                withTwo, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario setPiece =
                find(list, "sb:france-v-croatia-2018:setpiece-france-from-corner-35");
        assertTrue(setPiece.strongOption().text.contains("2 shots, 0 goals, 0.17 xG"));
        assertTrue(setPiece.check.contains("35', 36'"));
        assertTrue(setPiece.setup.contains("Shot minutes: 35', 36'"));
    }

    // ---- Deepening 3 (2026-12-03): tempo, lanes and pressing become scenarios too. ----

    @Test
    public void tempoScenarioFiresOnARealSwing() {
        StatsBombScenarios.Scenario tempo =
                find(scenarios(), "sb:france-v-croatia-2018:tempo-france-0");
        assertTrue(tempo.strongOption().text.contains("Busiest in 0–15 (9 events), quietest in 30–45 (2)"));
        assertTrue(tempo.check.contains("busiest 0–15 (9 events), quietest 30–45 (2 events)"));
        // Croatia has no swing (2 events in its busiest band) — no tempo scenario for them.
        for (StatsBombScenarios.Scenario s : scenarios()) {
            assertFalse(s.id.contains(":tempo-croatia"));
        }
    }

    @Test
    public void laneScenarioFiresAtSixtyPercentOfEightPlusPasses() throws Exception {
        List<StatsBombStore.Event> laneEvents = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            laneEvents.add(StatsBombStore.parseEvent(new JSONObject(
                    "{\"id\":\"lc" + i + "\",\"index\":" + (i + 1) + ",\"period\":1,\"minute\":" + (i + 1)
                    + ",\"second\":0,\"type\":\"Pass\",\"team\":\"France\",\"player\":\"Paul Pogba\","
                    + "\"x\":60,\"y\":40,\"endX\":80,\"endY\":42,\"outcome\":\"\"}")));
        }
        laneEvents.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"ll1\",\"index\":8,\"period\":1,\"minute\":8,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":30,\"y\":10,\"endX\":50,\"endY\":12,\"outcome\":\"\"}")));
        laneEvents.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"ll2\",\"index\":9,\"period\":1,\"minute\":9,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":30,\"y\":12,\"endX\":50,\"endY\":14,\"outcome\":\"\"}")));
        laneEvents.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"lr1\",\"index\":10,\"period\":1,\"minute\":10,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":60,\"y\":70,\"endX\":80,\"endY\":68,\"outcome\":\"\"}")));
        List<StatsBombScenarios.Scenario> list = StatsBombScenarios.scenarios(
                laneEvents, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario lane =
                find(list, "sb:france-v-croatia-2018:lanes-france-centre");
        assertTrue(lane.strongOption().text.contains("70% through the centre — 7 of 10 passes"));
        assertTrue(lane.options.get(1).text.contains("Most through the left"));
        // And the shared fixture stays below the threshold: 4 of 8 through the centre is 50%.
        for (StatsBombScenarios.Scenario s : scenarios()) {
            assertFalse(s.id.contains(":lanes-"));
        }
    }

    @Test
    public void pressScenarioReadsTheFirstPressThatMetTheBall() {
        StatsBombScenarios.Scenario press =
                find(scenarios(), "sb:france-v-croatia-2018:press-france-30");
        assertTrue(press.strongOption().text.contains("Forced an error"));
        assertTrue(press.setup.contains("pressed 2 times in this file; 2 presses met the ball, 1 forced an error"));
        assertTrue(press.check.contains("Kanté on Luka Modric, 30'"));
        // No Pressure events for Croatia — no press scenario for them.
        for (StatsBombScenarios.Scenario s : scenarios()) {
            assertFalse(s.id.contains(":press-croatia"));
        }
    }

    @Test
    public void emptyAndNullInputsStaySafe() {
        // No events at all: only the carry-none scenario can be built, and it says so.
        List<StatsBombScenarios.Scenario> none = StatsBombScenarios.scenarios(null,
                "France", "Croatia", "France v Croatia 2018", "");
        assertEquals(1, none.size());
        assertEquals("sb:france-v-croatia-2018:carry-none-0", none.get(0).id);
        assertTrue(none.get(0).strongOption().text.contains("Nobody progressed the ball by carrying"));
        assertEquals(1, StatsBombScenarios.scenarios(new ArrayList<StatsBombStore.Event>(),
                "France", "Croatia", "France v Croatia 2018", "").size());
    }

    // ---- Deepening 4 (2026-12-04): plural fix, three new scenario kinds, length cues. ----

    @Test
    public void progressivePassLeaderScenarioNeedsAClearLeader() throws Exception {
        StatsBombScenarios.Scenario prog =
                find(scenarios(), "sb:france-v-croatia-2018:progpass-france-paul-pogba");
        assertTrue(prog.strongOption().text.contains("Paul Pogba — 2 progressive passes"));
        assertTrue(prog.options.get(1).text.contains("Antoine Griezmann — 1 progressive pass"));
        assertTrue(prog.check.contains("Pogba, 2 of 3 progressive passes"));
        // A tie at the top names no leader: one progressive pass each.
        List<StatsBombStore.Event> tie = new ArrayList<>();
        tie.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"a1\",\"index\":1,\"period\":1,\"minute\":1,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":60,\"y\":40,\"endX\":80,\"endY\":42,\"outcome\":\"\"}")));
        tie.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"a2\",\"index\":2,\"period\":1,\"minute\":2,\"second\":0,\"type\":\"Pass\","
                + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":70,\"y\":30,\"endX\":90,\"endY\":35,\"outcome\":\"\"}")));
        List<StatsBombScenarios.Scenario> list = StatsBombScenarios.scenarios(
                tie, "France", "Croatia", "France v Croatia 2018", "test fixture");
        for (StatsBombScenarios.Scenario sc : list) {
            assertFalse(sc.id.contains(":progpass-"));
        }
    }

    @Test
    public void finishingScenarioFiresOnARealGapBetweenChancesAndGoals() throws Exception {
        // Overperformance: 0.50 xG (one goal's worth), 3 goals.
        List<StatsBombStore.Event> over = new ArrayList<>();
        double[] overXg = {0.25, 0.25, 0.0, 0.0, 0.0};
        for (int i = 0; i < 5; i++) {
            over.add(StatsBombStore.parseEvent(new JSONObject(
                    "{\"id\":\"o" + i + "\",\"index\":" + (i + 1) + ",\"period\":1,\"minute\":" + ((i + 1) * 10)
                    + ",\"second\":0,\"type\":\"Shot\",\"team\":\"France\",\"player\":\"Antoine Griezmann\","
                    + "\"x\":105,\"y\":40,\"endX\":120,\"endY\":40,\"outcome\":\"" + (i < 3 ? "Goal" : "Saved")
                    + "\",\"xg\":" + overXg[i] + ",\"bodyPart\":\"Head\"}")));
        }
        List<StatsBombScenarios.Scenario> overList = StatsBombScenarios.scenarios(
                over, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario finish =
                find(overList, "sb:france-v-croatia-2018:xggoals-france");
        assertTrue(finish.strongOption().text.contains("About one goal's worth of chances — and scored 3"));
        assertTrue(finish.options.get(1).text.contains("About 3 goals' worth of chances — and scored 3"));
        assertTrue(finish.check.contains("0.50 xG from 5 shots, 3 goals"));
        // Underperformance reads the other way: 2.00 xG, 0 goals.
        List<StatsBombStore.Event> under = new ArrayList<>();
        double[] underXg = {0.5, 0.5, 0.5, 0.25, 0.25};
        for (int i = 0; i < 5; i++) {
            under.add(StatsBombStore.parseEvent(new JSONObject(
                    "{\"id\":\"u" + i + "\",\"index\":" + (i + 1) + ",\"period\":1,\"minute\":" + ((i + 1) * 10)
                    + ",\"second\":0,\"type\":\"Shot\",\"team\":\"France\",\"player\":\"Antoine Griezmann\","
                    + "\"x\":105,\"y\":40,\"endX\":120,\"endY\":40,\"outcome\":\"Saved\",\"xg\":" + underXg[i]
                    + ",\"bodyPart\":\"Head\"}")));
        }
        List<StatsBombScenarios.Scenario> underList = StatsBombScenarios.scenarios(
                under, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario below =
                find(underList, "sb:france-v-croatia-2018:xggoals-france");
        assertTrue(below.strongOption().text.contains("About 2 goals' worth of chances — and scored 0"));
        assertTrue(below.options.get(2).text.contains("Above their chances"));
        // The shared fixture scored what it created (0.55 xG, 1 goal) — no scenario.
        for (StatsBombScenarios.Scenario sc : scenarios()) {
            assertFalse(sc.id.contains(":xggoals-"));
        }
    }

    @Test
    public void passDirectionScenarioFiresOnARealMajority() {
        StatsBombScenarios.Scenario dir =
                find(scenarios(), "sb:france-v-croatia-2018:direction-france-forward");
        assertTrue(dir.strongOption().text.contains("Mostly forwards — 5 of 8 passes"));
        assertTrue(dir.check.contains("2 backwards, 5 forwards, 1 sideways"));
        // Croatia has one located pass on the fixture — below the 8-pass floor.
        for (StatsBombScenarios.Scenario s : scenarios()) {
            assertFalse(s.id.contains(":direction-croatia"));
        }
    }

    @Test
    public void noScenarioGivesTheAnswerAwayByOptionLength() {
        // The decision-quality rule (tests/decision-quality.test.js): the strong option
        // is at most 1.6x the longest other, and the shortest other is at least 40%
        // of the strong one. Baseline was 4 violations of 8 (3 set-piece, 1 tempo).
        for (StatsBombScenarios.Scenario s : scenarios()) {
            int strong = -1;
            int longestOther = 0;
            int shortestOther = Integer.MAX_VALUE;
            for (StatsBombScenarios.Option o : s.options) {
                if ("strong".equals(o.verdict)) strong = o.text.length();
                else {
                    longestOther = Math.max(longestOther, o.text.length());
                    shortestOther = Math.min(shortestOther, o.text.length());
                }
            }
            assertTrue(s.id + ": strong " + strong + " vs longest other " + longestOther,
                    strong <= 1.6 * longestOther);
            assertTrue(s.id + ": shortest other " + shortestOther + " vs strong " + strong,
                    shortestOther >= 0.4 * strong);
        }
    }

    @Test
    public void noScenarioTextCarriesASingularPluralWart() {
        // Decimal-aware: "7.1 yards" is correct English, "1 yards" is not.
        for (StatsBombScenarios.Scenario s : scenarios()) {
            StringBuilder text = new StringBuilder();
            text.append(s.setup).append("\n").append(s.question).append("\n").append(s.check).append("\n")
                    .append(s.judgment).append("\n");
            for (StatsBombScenarios.Cue c : s.cues) text.append(c.text).append("\n").append(c.why).append("\n");
            for (StatsBombScenarios.Option o : s.options) {
                text.append(o.text).append("\n").append(o.why).append("\n").append(o.cost).append("\n");
            }
            String t = text.toString();
            assertFalse(s.id + " has '1 events'", t.contains("1 events"));
            assertFalse(s.id + " has '1 passes'", t.contains("1 passes"));
            assertFalse(s.id + " has '0 forced an error'", t.contains("0 forced an error"));
            assertFalse(s.id + " has '1 yards'", t.matches("(?s).*[^\\d.]1 yards.*"));
        }
    }

    private static StatsBombStore.Event shot(int minute, Double xg, String outcome,
                                             String playPattern) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = "t" + minute;
        e.index = minute;
        e.minute = minute;
        e.type = "Shot";
        e.team = "France";
        e.player = "Tester";
        e.x = 105.0;
        e.y = 40.0;
        e.outcome = outcome;
        e.xg = xg;
        e.bodyPart = "Right Foot";
        e.playPattern = playPattern;
        return e;
    }

    @Test
    public void invalidProviderXgNeverBecomesAChanceOrATotal() {
        // Best chance: 1.5/NaN imports are not probabilities; the valid
        // 0.25 shot is the best chance, and its context reading refuses
        // the invalid ones in EN+DE instead of formatting "NaN xG".
        List<StatsBombStore.Event> best = new ArrayList<>();
        best.add(shot(10, 1.5, "Saved", "Regular Play"));
        best.add(shot(20, 0.25, "Saved", "Regular Play"));
        best.add(shot(30, Double.NaN, "Saved", "Regular Play"));
        List<StatsBombScenarios.Scenario> list = StatsBombScenarios.scenarios(
                best, "France", "Croatia", "France v Croatia 2018", "test fixture");
        StatsBombScenarios.Scenario chance =
                find(list, "sb:france-v-croatia-2018:shot-france-20");
        assertTrue(chance.title.contains("0.25 xG"));
        List<StatsBombAnalysis.ShotContext> ctx =
                StatsBombAnalysis.xgContext(best, "France");
        assertEquals(3, ctx.size());
        assertFalse(ctx.get(0).hasXg);
        assertTrue(ctx.get(1).hasXg);
        assertFalse(ctx.get(2).hasXg);
        assertTrue(ctx.get(0).reading().contains("No xG recorded for this shot"));
        assertTrue(ctx.get(0).reading(true).contains("Kein xG für diesen Schuss"));
        assertFalse(ctx.get(2).reading().contains("NaN"));
        for (StatsBombStore.MapPoint point : StatsBombStore.shotMap(best, "France")) {
            assertTrue(Double.isFinite(point.xg) && point.xg >= 0.0 && point.xg <= 1.0);
        }
        // Set piece: all-unknown xG reads "xG unknown" with coverage,
        // never a fake 0.00 total.
        List<StatsBombStore.Event> corners = new ArrayList<>();
        corners.add(shot(35, null, "Saved", "From Corner"));
        corners.add(shot(36, 2.0, "Off T", "From Corner"));
        StatsBombScenarios.Scenario setPiece = find(
                StatsBombScenarios.scenarios(corners, "France", "Croatia",
                        "France v Croatia 2018", "test fixture"),
                "sb:france-v-croatia-2018:setpiece-france-from-corner-35");
        assertTrue(setPiece.setup, setPiece.setup.contains("xG unknown"));
        assertTrue(setPiece.setup, setPiece.setup.contains("xG covers 0 of 2 shots"));
        assertTrue(setPiece.strongOption().text.contains("xG unknown"));
        assertFalse(setPiece.setup.contains("0.00 xG"));
        // Finishing: unknown-xG shots (incl. a goal) sit outside both
        // counts, stated; the gap is read on usable shots only.
        List<StatsBombStore.Event> finish = new ArrayList<>();
        double[] usable = {0.5, 0.5, 0.5, 0.25, 0.25};
        for (int i = 0; i < usable.length; i++) {
            finish.add(shot((i + 1) * 10, usable[i], "Saved", "Regular Play"));
        }
        finish.add(shot(60, null, "Goal", "Regular Play"));
        finish.add(shot(70, 9.0, "Saved", "Regular Play"));
        StatsBombScenarios.Scenario gap = find(
                StatsBombScenarios.scenarios(finish, "France", "Croatia",
                        "France v Croatia 2018", "test fixture"),
                "sb:france-v-croatia-2018:xggoals-france");
        assertTrue(gap.check, gap.check.contains("2.00 xG from 5 shots, 0 goals"));
        assertTrue(gap.setup, gap.setup.contains("2 shot(s) without usable provider xG"));
    }
}
