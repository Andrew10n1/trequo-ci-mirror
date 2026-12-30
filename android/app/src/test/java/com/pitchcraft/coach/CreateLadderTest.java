package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CreateLadderTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.getOrDefault(key, fallback); }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static CreateLadder.Chapter strong() {
        CreateLadder.Chapter c = new CreateLadder.Chapter();
        c.type = "tactical";
        c.name = "Playing through the press";
        c.minutes = 18;
        c.organisation = "8v6 players, half pitch, two zones";
        c.constraint = "Score only by finding a target player through the zone";
        c.progression = "Then pressing team jumps on back pass; if it breaks down, widen the area";
        c.success = "See scanning before receiving, support angles and depth in attack";
        c.drillReason = "Because it forces third-man combinations under pressure";
        return c;
    }

    @Test public void stageFadesPerTypeOnEvidence() {
        assertEquals(CreateLadder.GUIDED, CreateLadder.stageFor(0, 0));
        assertEquals(CreateLadder.CONSTRAINED, CreateLadder.stageFor(1, 1.0));
        assertEquals(CreateLadder.CONSTRAINED, CreateLadder.stageFor(2, 1.0));
        assertEquals(CreateLadder.FREE, CreateLadder.stageFor(3, 0.6));
        assertEquals(CreateLadder.CONSTRAINED, CreateLadder.stageFor(5, 0.4));
    }

    @Test public void workedExampleLabelledAndWadeExact() {
        String joined = String.join("\n", CreateLadder.workedExample("tactical"));
        assertTrue(joined.contains("hypothetical"));
        assertTrue(joined.contains("Depth in attack"));
        assertTrue(joined.contains("Control and restraint"));
        for (String type : CreateLadder.TYPES) {
            assertTrue(String.join("\n", CreateLadder.workedExample(type)).contains("hypothetical"));
        }
    }

    @Test public void predictRevealNamesMisconceptionOnMiss() {
        assertTrue(CreateLadder.predictReveal("tactical", 0).contains("You predicted it"));
        String miss = CreateLadder.predictReveal("tactical", 1);
        assertTrue(miss.contains("misconception"));
        assertEquals(3, CreateLadder.predictOptions("game").size());
    }

    @Test public void strongChapterScoresHighWeakScoresLow() {
        List<CreateLadder.RubricLine> strong = CreateLadder.rubric(strong());
        assertEquals(12, CreateLadder.rubricMax(strong));
        assertTrue(CreateLadder.rubricTotal(strong) >= 10);
        CreateLadder.Chapter weak = new CreateLadder.Chapter();
        weak.name = "x";
        List<CreateLadder.RubricLine> weakLines = CreateLadder.rubric(weak);
        assertTrue(CreateLadder.rubricTotal(weakLines) <= 2);
        assertTrue(CreateLadder.weakestNextStep(weakLines).contains(":"));
    }

    @Test public void evidenceRoundTripAndPerTypeFade() {
        MapStore store = new MapStore();
        CreateLadder.Chapter c = strong();
        for (int i = 0; i < 3; i++) {
            assertTrue(CreateLadder.record(store, c, CreateLadder.rubric(c), 1000L + i));
        }
        assertEquals(3, CreateLadder.committedOfType(store, "tactical"));
        assertEquals(0, CreateLadder.committedOfType(store, "warmup"));
        assertEquals(CreateLadder.FREE, CreateLadder.stageForType(store, "tactical"));
        assertEquals(CreateLadder.GUIDED, CreateLadder.stageForType(store, "warmup"));
    }

    @Test public void jsonNullGuarded() {
        MapStore store = new MapStore();
        store.put(CreateLadder.KEY, "[{\"type\":null,\"score\":1,\"max\":2},{\"type\":\"game\",\"score\":2,\"max\":2}]");
        assertEquals(1, CreateLadder.committedOfType(store, "game"));
        assertEquals(0, CreateLadder.committedOfType(store, "null"));
    }

    @Test public void focusTextFeedsPlanReviewAndCoachKLabelled() {
        CreateLadder.Chapter c = strong();
        String focus = CreateLadder.focusText(c);
        assertTrue(focus.contains("Organisation:"));
        assertTrue(focus.contains("Constraint:"));
        assertTrue(focus.contains("Progression:"));
        String prompt = CreateLadder.coachKPrompt(c, CreateLadder.rubric(c));
        assertTrue(prompt.contains("AI mentor"));
        assertTrue(prompt.contains("not a human observer"));
        assertTrue(CreateLadder.HONESTY.contains("deterministic"));
    }

    @Test public void promptsFadeInFreeStage() {
        assertTrue(CreateLadder.prompts(CreateLadder.GUIDED).size() >= 4);
        assertTrue(CreateLadder.prompts(CreateLadder.FREE).isEmpty());
        assertEquals(3, CreateLadder.constraintChoices("finishing").size());
    }
}
