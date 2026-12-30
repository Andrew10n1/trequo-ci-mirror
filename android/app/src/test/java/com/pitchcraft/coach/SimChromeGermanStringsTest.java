package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * German parity for the simulator learning chrome (27 Dec 2026): guided brief,
 * predicted-impact hints, stage labels and the half-time failing-principles
 * lines. The German twin must carry identical numbers to the English one with
 * genuinely different text; defaults stay English (owner decision).
 * Behaviour assertions only, no exact-string pins.
 */
public class SimChromeGermanStringsTest {

    private static List<String> numbers(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\\d+(?:\\.\\d+)?").matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    private static MatchState state(int goalsFor, int goalsAgainst) {
        GameLabEngine.Model model = new GameLabEngine.Model();
        OpponentProfile opponent = new OpponentProfile("counter", "Counter-attacking",
                "4-4-2", "counter", "authored", "training opponent", 0.4, "",
                new String[0]);
        return new MatchState(45, goalsFor, goalsAgainst, 0, 0, 0, 0, "4-3-3",
                model, opponent, 3, 42L);
    }

    @Test public void guidedBriefGermanTwinKeepsNumbers() {
        String en = SimLearningStages.guidedBrief(false);
        String de = SimLearningStages.guidedBrief(true);
        assertNotEquals(en, de);
        assertEquals(numbers(en), numbers(de));
        assertTrue(de.length() > 100);
        assertEquals(en, SimLearningStages.guidedBrief());
    }

    @Test public void predictedImpactGermanTwinKeepsNumbersForEveryOption() {
        String[] options = {
                MatchSimulatorEngine.OPTION_PRESS_HIGH,
                MatchSimulatorEngine.OPTION_COUNTER_PRESS,
                MatchSimulatorEngine.OPTION_KEEP_INTENSITY,
                MatchSimulatorEngine.OPTION_DROP_DEEP,
                MatchSimulatorEngine.OPTION_PROTECT_LEAD,
                MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL,
                MatchSimulatorEngine.OPTION_HOLD_POSSESSION,
                MatchSimulatorEngine.OPTION_SWITCH_PLAY,
                MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS,
                MatchSimulatorEngine.OPTION_GO_LONG,
                MatchSimulatorEngine.OPTION_PLAY_THROUGH,
                MatchSimulatorEngine.OPTION_PULL_BACK,
                MatchSimulatorEngine.OPTION_KEEP_SHAPE,
                "unknown-option",
        };
        MatchState[] states = {null, state(0, 0), state(0, 2), state(2, 0)};
        for (String option : options) {
            for (MatchState s : states) {
                String en = SimLearningStages.predictedImpact(option, s, false);
                String de = SimLearningStages.predictedImpact(option, s, true);
                assertNotEquals(option, en, de);
                assertEquals(option, numbers(en), numbers(de));
                assertTrue(option, de.length() > 30);
            }
            assertEquals(SimLearningStages.predictedImpact(option, null),
                    SimLearningStages.predictedImpact(option, null, false));
        }
    }

    @Test public void stageLabelGermanTwinKeepsCount() {
        SimLearningStages.Evidence evidence = new SimLearningStages.Evidence();
        evidence.count = 7;
        for (SimLearningStages.Stage stage : SimLearningStages.Stage.values()) {
            String en = SimLearningStages.stageLabel(stage, evidence, false);
            String de = SimLearningStages.stageLabel(stage, evidence, true);
            assertNotEquals(en, de);
            assertEquals(numbers(en), numbers(de));
            assertEquals(en, SimLearningStages.stageLabel(stage, evidence));
        }
    }

    @Test public void failingPrinciplesGermanTwinKeepsNumbers() {
        SimStretch exposed = new SimStretch(new ArrayList<>(), 0.0, 0.0, 1, 4, 3,
                0, "", state(0, 0), false);
        List<SimStretch> log = new ArrayList<>();
        log.add(exposed);
        List<String> en = MatchSimulatorScreen.failingPrinciples(null, log, false);
        List<String> de = MatchSimulatorScreen.failingPrinciples(null, log, true);
        assertEquals(en.size(), de.size());
        assertTrue(en.size() >= 2);
        for (int i = 0; i < en.size(); i++) {
            assertNotEquals(en.get(i), de.get(i));
            assertEquals(numbers(en.get(i)), numbers(de.get(i)));
        }
        assertEquals(en, MatchSimulatorScreen.failingPrinciples(null, log));
    }
}
