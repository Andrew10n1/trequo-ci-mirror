package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * German parity for the opponent-brief / scaffolding-summary / set-piece text
 * (german-engine3, 27 Dec 2026): OpponentLearning stage/ladder/brief/impact/
 * rubric text, the tier declaration, ScaffoldingPolicy.Summary.line() and
 * SetPieceRoutine design-check/record text each have a German twin carrying
 * identical numbers and identical scores, with genuinely different text; the
 * no-language defaults stay English. Behaviour assertions only, no
 * exact-string pins. Identity content has German twins since german-engine4b;
 * other engine content renders as authored in both.
 */
public class OpponentGermanStringsTest {

    private static List<String> numbers(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\\d+(?:\\.\\d+)?").matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    private static void assertTwin(Function<Boolean, String> text) {
        String en = text.apply(false);
        String de = text.apply(true);
        assertNotEquals(en, de);
        assertEquals(numbers(en), numbers(de));
        assertTrue(de.length() > 2);
    }

    private static Map<String, OpponentLearning.Evidence> evidence(int meetings, int scored,
                                                                  double avg, String... keys) {
        Map<String, OpponentLearning.Evidence> map = new HashMap<>();
        for (String key : keys) {
            OpponentLearning.Evidence e = new OpponentLearning.Evidence(key);
            e.meetings = meetings;
            e.scoredDecisions = scored;
            e.rubricMilliSum = (int) Math.round(avg * 1000.0) * meetings;
            map.put(key, e);
        }
        return map;
    }

    @Test public void stageAndLadderTwinsKeepNumbers() {
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            for (OpponentLearning.Stage stage : OpponentLearning.Stage.values()) {
                assertTwin(g -> OpponentLearning.stageLine(stage, identity, g));
                assertEquals(OpponentLearning.stageLine(stage, identity),
                        OpponentLearning.stageLine(stage, identity, false));
            }
        }
        Map<String, OpponentLearning.Evidence> fresh = new HashMap<>();
        Map<String, OpponentLearning.Evidence> top = evidence(5, 12, 0.9,
                "highPress", "deepBlock", "possession", "directCounter");
        assertTwin(g -> OpponentLearning.ladderLine(fresh, "highPress", g));
        assertTwin(g -> OpponentLearning.ladderLine(top, "highPress", g));
        assertEquals(OpponentLearning.ladderLine(top, "highPress"),
                OpponentLearning.ladderLine(top, "highPress", false));
        for (int tier = 1; tier <= 5; tier++) {
            final int t = tier;
            assertTwin(g -> OpponentAdaptationEngine.tierDeclaration(t, g));
            assertEquals(OpponentAdaptationEngine.tierDeclaration(t),
                    OpponentAdaptationEngine.tierDeclaration(t, false));
        }
    }

    @Test public void briefLinesTwinsKeepAuthoredContentAndNumbers() {
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            List<String> en = OpponentLearning.briefLines(identity, null, false);
            List<String> de = OpponentLearning.briefLines(identity, null, true);
            assertEquals(en.size(), de.size());
            for (int i = 0; i < en.size(); i++) {
                assertNotEquals(en.get(i), de.get(i));
                assertEquals(numbers(en.get(i)), numbers(de.get(i)));
            }
            assertEquals(en, OpponentLearning.briefLines(identity, null));
        }
    }

    @Test public void predictedImpactTwinsKeepNumbers() {
        GameLabEngine.Model empty = new GameLabEngine.Model();
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            assertTwin(g -> OpponentLearning.predictedImpactForModel(identity, empty, g));
            assertEquals(OpponentLearning.predictedImpactForModel(identity, empty),
                    OpponentLearning.predictedImpactForModel(identity, empty, false));
        }
        // A model that answers every weakness action flips to the other branch.
        GameLabEngine.Model full = new GameLabEngine.Model();
        for (String action : GameLabEngine.ACTIONS) full.add("attack", "ballWon", action);
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            assertTwin(g -> OpponentLearning.predictedImpactForModel(identity, full, g));
        }
        assertEquals("", OpponentLearning.predictedImpactForModel(null, full, true));
        assertEquals("", OpponentLearning.predictedImpactForModel(
                OpponentIdentity.all().get(0), null, true));
    }

    @Test public void rubricTwinsKeepScoresAndNumbers() {
        OpponentIdentity counter = OpponentIdentity.byKey(OpponentIdentity.KEY_COUNTER);
        List<OpponentAdaptationEngine.Adaptation> adaptations = Arrays.asList(
                new OpponentAdaptationEngine.Adaptation("rule-a", 30, "changed", "why",
                        "opens", new String[]{"protect-lead"}),
                new OpponentAdaptationEngine.Adaptation("rule-b", 60, "changed", "why",
                        "opens", new String[]{"never-picked"}));
        List<List<SimDecision>> decisionSets = Arrays.asList(
                Arrays.asList(new SimDecision("a", "hold-possession", ""),
                        new SimDecision("b", "protect-lead", "")),
                Arrays.asList(new SimDecision("a", "press-high", ""),
                        new SimDecision("b", "push-for-goal", "")),
                Collections.emptyList());
        int[][] scorelines = {{1, 0}, {0, 1}, {0, 0}};
        for (List<SimDecision> decisions : decisionSets) {
            for (int[] score : scorelines) {
                for (boolean defended : new boolean[]{true, false}) {
                    OpponentLearning.Rubric en = OpponentLearning.score(counter, decisions,
                            adaptations, score[0], score[1], defended, false);
                    OpponentLearning.Rubric de = OpponentLearning.score(counter, decisions,
                            adaptations, score[0], score[1], defended, true);
                    assertEquals(en.identification, de.identification, 0.0001);
                    assertEquals(en.adaptationResponse, de.adaptationResponse, 0.0001);
                    assertEquals(en.gameState, de.gameState, 0.0001);
                    assertEquals(en.overall, de.overall, 0.0001);
                    assertEquals(en.scoredDecisions, de.scoredDecisions);
                    assertEquals(en.lines.size(), de.lines.size());
                    for (int i = 0; i < en.lines.size(); i++) {
                        assertNotEquals(en.lines.get(i), de.lines.get(i));
                        assertEquals(numbers(en.lines.get(i)), numbers(de.lines.get(i)));
                    }
                    assertNotEquals(en.coachKChallenge, de.coachKChallenge);
                    assertEquals(numbers(en.coachKChallenge), numbers(de.coachKChallenge));
                    assertNotEquals(en.portfolioEntry, de.portfolioEntry);
                    assertEquals(numbers(en.portfolioEntry), numbers(de.portfolioEntry));
                }
            }
        }
        // No adaptations branch + English default unchanged.
        List<SimDecision> one = Arrays.asList(new SimDecision("a", "go-long", ""));
        OpponentLearning.Rubric en = OpponentLearning.score(counter, one,
                Collections.emptyList(), 0, 0, false);
        OpponentLearning.Rubric de = OpponentLearning.score(counter, one,
                Collections.emptyList(), 0, 0, false, true);
        assertNotEquals(en.lines.get(1), de.lines.get(1));
        assertEquals(en.lines, OpponentLearning.score(counter, one,
                Collections.emptyList(), 0, 0, false, false).lines);
    }

    @Test public void identityContentTwinsKeepNumbersAndShape() {
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            assertTwin(identity::name);
            assertTwin(identity::problemToSolve);
            assertTwin(identity::shapeWithBall);
            assertTwin(identity::shapeWithoutBall);
            assertTwin(identity::chanceCreation);
            assertTwin(identity::setPieceNote);
            assertTwin(identity::whenLeading);
            assertTwin(identity::whenLevel);
            assertTwin(identity::whenTrailing);
            assertTwin(identity::workedExample);
            // English accessors are the authored fields, byte-identical.
            assertEquals(identity.name, identity.name(false));
            assertEquals(identity.problemToSolve, identity.problemToSolve(false));
            assertEquals(identity.workedExample, identity.workedExample(false));
            String[][] enArrays = {identity.pressingTriggers, identity.buildUpRoutes,
                    identity.assistantPrompts};
            String[][] deArrays = {identity.pressingTriggers(true),
                    identity.buildUpRoutes(true), identity.assistantPrompts(true)};
            for (int a = 0; a < enArrays.length; a++) {
                assertEquals(enArrays[a].length, deArrays[a].length);
                for (int i = 0; i < enArrays[a].length; i++) {
                    assertNotEquals(enArrays[a][i], deArrays[a][i]);
                    assertEquals(numbers(enArrays[a][i]), numbers(deArrays[a][i]));
                }
            }
            // Same prompt rotation in both languages; default stays English.
            for (int minute : new int[]{0, 14, 15, 44, 60, 89}) {
                assertEquals(identity.promptForMinute(minute),
                        identity.promptForMinute(minute, false));
                assertNotEquals(identity.promptForMinute(minute, false),
                        identity.promptForMinute(minute, true));
                assertEquals(numbers(identity.promptForMinute(minute, false)),
                        numbers(identity.promptForMinute(minute, true)));
            }
        }
    }

    @Test public void identityPredictedImpactTwinsKeepNumbers() {
        String[] options = {"press-high", "counter-press", "drop-deep", "protect-lead",
                "switch-play", "go-long", "play-through", "hold-possession",
                "add-rest-defence", "push-for-goal", "unknown-option"};
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            for (String option : options) {
                assertTwin(g -> identity.predictedImpact(option, g));
                assertEquals(identity.predictedImpact(option),
                        identity.predictedImpact(option, false));
            }
            assertEquals("", identity.predictedImpact(null, true));
            assertEquals("", identity.predictedImpact(null));
        }
    }

    @Test public void summaryLineTwinsKeepNumbers() {
        String[] types = {ScaffoldingPolicy.TYPE_HALF_TIME_TALK,
                ScaffoldingPolicy.TYPE_SUBSTITUTION, ScaffoldingPolicy.TYPE_TACTICAL_SWITCH,
                ScaffoldingPolicy.TYPE_SET_PIECE, ScaffoldingPolicy.TYPE_CRISIS,
                ScaffoldingPolicy.TYPE_GAME_STATE, ScaffoldingPolicy.TYPE_KICK_OFF};
        for (String type : types) {
            for (int scored : new int[]{0, 1, 2, 12}) {
                List<ScaffoldingPolicy.Record> records = new ArrayList<>();
                for (int i = 0; i < scored; i++) {
                    records.add(new ScaffoldingPolicy.Record(type, "", 7.5, i, true));
                }
                ScaffoldingPolicy.Summary summary =
                        ScaffoldingPolicy.summarise(type, "", records);
                assertTwin(summary::line);
                assertEquals(summary.line(), summary.line(false));
            }
        }
    }

    @Test public void setPieceTwinsKeepNumbersAndIds() {
        assertTwin(g -> SetPieceRoutine.designCheck("long", "Target", "Why", g));
        assertTwin(g -> SetPieceRoutine.designCheck("near-post", "  ", "Why", g));
        assertTwin(g -> SetPieceRoutine.designCheck("near-post", "Target", " ", g));
        assertEquals("", SetPieceRoutine.designCheck("near-post", "Target", "Why", true));
        assertEquals(SetPieceRoutine.designCheck("long", "T", "W"),
                SetPieceRoutine.designCheck("long", "T", "W", false));
        for (String verdict : new String[]{SetPieceRoutine.VERDICT_KEEP,
                SetPieceRoutine.VERDICT_CHANGE, SetPieceRoutine.VERDICT_DROP}) {
            assertTwin(g -> SetPieceRoutine.verdictLabel(verdict, g));
            assertTrue(SetPieceRoutine.validVerdict(verdict));
        }
        assertEquals("", SetPieceRoutine.verdictLabel("maybe", true));
        for (String delivery : SetPieceRoutine.DELIVERIES) {
            assertTwin(g -> SetPieceRoutine.recordTitle(delivery, g));
        }
        assertTwin(g -> SetPieceRoutine.recordTitle("", g));
        assertEquals(SetPieceRoutine.recordTitle("near-post"),
                SetPieceRoutine.recordTitle("near-post", false));
        MatchClipStore.Clip featured = new MatchClipStore.Clip();
        featured.eventId = SetPieceRoutine.FEATURED_EVENT;
        assertTwin(g -> SetPieceRoutine.outcomeFor(featured, g));
        assertEquals(SetPieceRoutine.outcomeFor(featured),
                SetPieceRoutine.outcomeFor(featured, false));
        assertEquals("", SetPieceRoutine.outcomeFor(new MatchClipStore.Clip(), true));
        assertTwin(g -> SetPieceRoutine.recordDetail(SetPieceRoutine.VERDICT_KEEP,
                "reason", SetPieceRoutine.outcomeFor(featured, g), g));
        assertTwin(g -> SetPieceRoutine.recordDetail("", "", "", g));
        assertEquals(SetPieceRoutine.recordDetail("keep", "r", "o"),
                SetPieceRoutine.recordDetail("keep", "r", "o", false));
    }

    @Test public void actionTextTwinsCoverAllActions() {
        assertEquals(13, GameLabEngine.ACTIONS.length);
        assertEquals(GameLabEngine.ACTIONS.length, GameLabEngine.ACTION_TEXT.length);
        assertEquals(GameLabEngine.ACTIONS.length, GameLabEngine.ACTION_TEXT_DE.length);
        for (int i = 0; i < GameLabEngine.ACTIONS.length; i++) {
            String action = GameLabEngine.ACTIONS[i];
            assertEquals(GameLabEngine.ACTION_TEXT[i], GameLabEngine.actionText(i, false));
            assertEquals(GameLabEngine.ACTION_TEXT[i], GameLabEngine.actionText(action, false));
            assertNotEquals(GameLabEngine.ACTION_TEXT[i], GameLabEngine.actionText(i, true));
            // Same wording as the established GameLabCopy action table.
            assertEquals(GameLabCopy.actionText(action, true),
                    GameLabEngine.actionText(action, true));
            assertEquals(GameLabEngine.actionText(action, false),
                    GameModelAdapter.actionText(action));
            assertEquals(GameLabEngine.actionText(action, true),
                    GameModelAdapter.actionText(action, true));
        }
        assertEquals("unknownAction", GameLabEngine.actionText("unknownAction", false));
        assertEquals("unknownAction", GameLabEngine.actionText("unknownAction", true));
        assertEquals("unknownAction", GameModelAdapter.actionText("unknownAction", true));
    }

    @Test public void actionTextCallersShowGermanInGermanMode() {
        GameLabEngine.Model empty = new GameLabEngine.Model();
        GameLabEngine.Model full = new GameLabEngine.Model();
        for (String action : GameLabEngine.ACTIONS) full.add("attack", "ballWon", action);
        for (OpponentIdentity identity : OpponentIdentity.all()) {
            String deAction = GameLabEngine.actionText(identity.weaknessAction, true);
            String enAction = GameLabEngine.actionText(identity.weaknessAction, false);
            assertTrue(OpponentLearning.predictedImpactForModel(identity, empty, true)
                    .contains(deAction));
            assertTrue(OpponentLearning.predictedImpactForModel(identity, full, true)
                    .contains(deAction));
            assertTrue(OpponentLearning.predictedImpactForModel(identity, empty, false)
                    .contains(enAction));
            assertTrue(!OpponentLearning.predictedImpactForModel(identity, empty, true)
                    .contains(enAction));
        }
        for (int i = 0; i < GameLabEngine.ACTIONS.length; i++) {
            SimPhilosophyLab.PrincipleValue value = new SimPhilosophyLab.PrincipleValue(
                    "attack", "ballWon", GameLabEngine.ACTIONS[i], 1.0, 0.1);
            assertTrue(value.principleLabel(true)
                    .startsWith(GameLabEngine.actionText(i, true)));
            assertTrue(value.principleLabel(false)
                    .startsWith(GameLabEngine.actionText(i, false)));
        }
    }
}
