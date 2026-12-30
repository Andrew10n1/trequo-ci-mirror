package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Coach K viva (Wave 3, lane W5.1, 12 Dec 2026): decision-source reading,
 * deterministic rubric + weakest-element challenge, state machine, scaffold
 * fading per type, transcript handling, evidence/follow-up filing, honesty
 * labels. Pure logic over a map store. Robolectric runner required: org.json
 * is the Android-framework copy here (plain JUnit hits android.jar stubs —
 * PR #6/#10 root cause).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachKVivaTest {

    private static KeyValueStore mapStore() {
        final Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String value = map.get(key);
                return value == null ? fallback : value;
            }
            @Override public void put(String key, String value) { map.put(key, value); }
        };
    }

    private static final String STRONG =
            "My call is to drop into a compact block and protect the box when they go direct. "
            + "I counted six attacks through the channels and we won only 2 of 9 second balls. "
            + "The alternative was pressing higher, but it would have exposed the space behind "
            + "the full-backs and cost us the lead. If they find the free man between the lines, "
            + "I will switch to a back five and bring on the fresh holding midfielder.";

    private static CoachKViva.Candidate canonical() {
        return CoachKViva.canonicalCandidates().get(0);
    }

    private static CoachKViva.Session completeViva(KeyValueStore kv, CoachKViva.Candidate c,
                                                   String answer, long now) {
        CoachKViva.Session s = CoachKViva.start(kv, c, now);
        for (int i = 0; i < CoachKViva.MAX_TURNS; i++) {
            assertNotNull(CoachKViva.commit(kv, s, answer, "", now + i + 1));
        }
        assertEquals(CoachKViva.Phase.COMPLETE, s.phase);
        return s;
    }

    @Test
    public void canonicalScenariosAreLabelledHypothetical() {
        for (CoachKViva.Candidate c : CoachKViva.canonicalCandidates()) {
            assertTrue(c.hypothetical);
            assertTrue(c.title.toLowerCase().contains("hypothetical"));
            assertTrue(c.provenance.contains("Hypothetical"));
        }
    }

    @Test
    public void ownDecisionsReadFromExistingStores() {
        KeyValueStore kv = mapStore();
        kv.put("decision.v1", "{\"attempts\":[{\"scenarioId\":\"press-1\",\"reasoning\":"
                + "\"I press because their keeper is weak on his left foot.\","
                + "\"verdict\":\"defensible\",\"at\":1765000000000}]}");
        kv.put("gamelab.results.v1", "[{\"kind\":\"stress\",\"title\":\"High press\","
                + "\"status\":\"exposed\",\"open\":[\"Who screens the pivot?\"],\"at\":1765000000000}]");
        kv.put("match.analysis.v1", "{\"sets\":[{\"at\":1765000000000,\"areas\":"
                + "{\"pressing\":\"Their left side is where the space is.\"}}]}");
        kv.put("session.title", "Cutback week");
        kv.put("session.objective", "Stop cutbacks after losing it in midfield.");
        kv.put("session.blocks", "[{},{}]");
        List<CoachKViva.Candidate> all = CoachKViva.candidates(kv);
        assertTrue(CoachKViva.hasOwnDecision(all));
        boolean decision = false, simulator = false, analysis = false, plan = false;
        for (CoachKViva.Candidate c : all) {
            if (c.type == CoachKViva.DecisionType.DECISION) {
                decision = true;
                assertTrue(c.sourceText.contains("weak on his left foot"));
                assertFalse(c.hypothetical);
            }
            if (c.type == CoachKViva.DecisionType.SIMULATOR) {
                simulator = true;
                assertTrue(c.sourceText.contains("Who screens the pivot?"));
            }
            if (c.type == CoachKViva.DecisionType.MATCH_ANALYSIS) analysis = true;
            if (c.type == CoachKViva.DecisionType.SESSION_PLAN) {
                plan = true;
                assertTrue(c.sourceText.contains("2 timed blocks"));
            }
        }
        assertTrue(decision && simulator && analysis && plan);
    }

    @Test
    public void corruptAndJsonNullStoresYieldNoInventedDecisions() {
        KeyValueStore kv = mapStore();
        kv.put("decision.v1", "not json");
        kv.put("gamelab.results.v1", "[{\"kind\":\"stress\",\"title\":null,\"status\":null}]");
        kv.put("match.analysis.v1", "{\"sets\":[{\"areas\":{\"pressing\":null}}]}");
        List<CoachKViva.Candidate> all = CoachKViva.candidates(kv);
        assertFalse(CoachKViva.hasOwnDecision(all));
        for (CoachKViva.Candidate c : all) {
            assertFalse(c.sourceText.contains("null"));
            assertTrue(c.hypothetical);
        }
    }

    @Test
    public void strongDefenceScoresAllFourElementsWithCitations() {
        CoachKViva.Rubric r = CoachKViva.score(STRONG);
        for (CoachKViva.ElementScore e : r.elements) {
            assertTrue(e.element.id + " scored " + e.score, e.score >= 1);
            assertFalse(e.citation.isEmpty());
            assertTrue(STRONG.contains(e.citation));
        }
        assertTrue(r.percent() >= 75);
    }

    @Test
    public void weakestElementIsChallengedNext() {
        String noEvidence = "My call is to press higher and squeeze the pitch. "
                + "The alternative was sitting off, but that gives them time and costs us territory. "
                + "If they play through us twice, I will switch to a compact block instead.";
        CoachKViva.Rubric r = CoachKViva.score(noEvidence);
        assertEquals(CoachKViva.Element.EVIDENCE, r.weakest());
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = CoachKViva.start(kv, canonical(), 1000);
        CoachKViva.Turn turn = CoachKViva.commit(kv, s, noEvidence, "", 2000);
        assertNotNull(turn);
        assertEquals("rules", s.pendingSource);
        assertTrue(s.pendingQuestion.contains("evidence"));
    }

    @Test
    public void fragmentCannotBeCommitted() {
        assertFalse(CoachKViva.commitProblem("I press.").isEmpty());
        assertFalse(CoachKViva.commitProblem("").isEmpty());
        assertTrue(CoachKViva.commitProblem(STRONG).isEmpty());
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = CoachKViva.start(kv, canonical(), 1000);
        assertNull(CoachKViva.commit(kv, s, "I press.", "", 2000));
        assertEquals(0, s.turns.size());
    }

    @Test
    public void stateMachineClosesAfterMaxTurnsAndFilesEvidence() {
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = completeViva(kv, canonical(), STRONG, 1000);
        assertEquals(CoachKViva.MAX_TURNS, s.turns.size());
        assertNull(CoachKViva.commit(kv, s, STRONG, "", 9999));
        List<CoachKViva.Evidence> evidence = CoachKViva.evidence(kv);
        assertEquals(1, evidence.size());
        assertEquals("canonical", evidence.get(0).type);
        assertTrue(evidence.get(0).hypothetical);
        assertTrue(CoachKViva.competencyLine(kv, CoachKViva.DecisionType.CANONICAL)
                .contains("n=1"));
    }

    @Test
    public void followUpSetThenClosedWhenTestedNextTime() {
        KeyValueStore kv = mapStore();
        completeViva(kv, canonical(), STRONG, 1000);
        assertTrue(CoachKViva.openFollowUp(kv).contains("Tested next time"));
        completeViva(kv, canonical(), STRONG, 100000);
        // The second viva tested the first follow-up and set a fresh one.
        assertTrue(CoachKViva.openFollowUp(kv).contains("Tested next time"));
        assertEquals(2, CoachKViva.evidence(kv).size());
    }

    @Test
    public void scaffoldFadesPerTypeOnEvidenceOnly() {
        KeyValueStore kv = mapStore();
        assertEquals(CoachKViva.Scaffold.GUIDED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.CANONICAL));
        completeViva(kv, canonical(), STRONG, 1000);
        assertEquals(CoachKViva.Scaffold.GUIDED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.CANONICAL));
        completeViva(kv, canonical(), STRONG, 100000);
        assertEquals(CoachKViva.Scaffold.PROMPTED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.CANONICAL));
        // A different type still starts guided: fading is per decision type.
        assertEquals(CoachKViva.Scaffold.GUIDED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.SESSION_PLAN));
        completeViva(kv, canonical(), STRONG, 200000);
        completeViva(kv, canonical(), STRONG, 300000);
        completeViva(kv, canonical(), STRONG, 400000);
        assertEquals(CoachKViva.Scaffold.UNAIDED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.CANONICAL));
    }

    @Test
    public void weakVolumeNeverGraduates() {
        KeyValueStore kv = mapStore();
        String weak = "I think we just keep doing what we are doing and hope it works out "
                + "because the lads are trying hard and the game will turn for us soon enough.";
        for (int i = 0; i < 5; i++) completeViva(kv, canonical(), weak, 1000 + i * 100000L);
        assertEquals(CoachKViva.Scaffold.PROMPTED,
                CoachKViva.scaffoldFor(kv, CoachKViva.DecisionType.CANONICAL));
    }

    @Test
    public void transcriptAppendsWithoutOverwritingEdits() {
        assertEquals("First part. second part",
                CoachKViva.appendSegment("First part", "  second   part "));
        assertEquals("Kept. Added", CoachKViva.appendSegment("Kept.", "Added"));
        assertEquals("Only", CoachKViva.appendSegment("", " Only "));
        assertEquals("Draft", CoachKViva.appendSegment("Draft", "  "));
        assertEquals("a b", CoachKViva.normalizeTranscript(" a\n b "));
    }

    @Test
    public void gradingUsesCommittedWordsAndRecordsEditing() {
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = CoachKViva.start(kv, canonical(), 1000);
        String raw = "my call is to drop off and protect the box because they keep going long";
        CoachKViva.Turn turn = CoachKViva.commit(kv, s, STRONG, raw, 2000);
        assertNotNull(turn);
        assertTrue(turn.voiceUsed);
        assertTrue(turn.edited);
        assertEquals(STRONG, turn.committed);
        for (CoachKViva.ElementScore e : turn.rubric.elements) {
            if (!e.citation.isEmpty()) assertTrue(STRONG.contains(e.citation));
        }
        CoachKViva.Turn typed = CoachKViva.commit(kv, s, STRONG, "", 3000);
        assertNotNull(typed);
        assertFalse(typed.voiceUsed);
        assertFalse(typed.edited);
    }

    @Test
    public void sessionSurvivesReloadWithTrueQuestionSource() {
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = CoachKViva.start(kv, canonical(), 1000);
        CoachKViva.commit(kv, s, STRONG, "", 2000);
        CoachKViva.acceptAiQuestion(kv, s, "Coach K asks: what breaks first?");
        CoachKViva.Session loaded = CoachKViva.load(kv);
        assertNotNull(loaded);
        assertEquals(1, loaded.turns.size());
        assertEquals("coachk", loaded.pendingSource);
        assertEquals("rules", loaded.turns.get(0).questionSource);
        assertEquals(STRONG, loaded.turns.get(0).committed);
        assertNotNull(loaded.turns.get(0).rubric);
        CoachKViva.abandon(kv);
        assertNull(CoachKViva.load(kv));
    }

    @Test
    public void aiPromptsGroundInCommittedWordsAndForbidInvention() {
        KeyValueStore kv = mapStore();
        CoachKViva.Session s = CoachKViva.start(kv, canonical(), 1000);
        CoachKViva.commit(kv, s, STRONG, "", 2000);
        String prompt = CoachKViva.examinerPrompt(s);
        assertTrue(prompt.contains(STRONG));
        assertTrue(prompt.contains("hypothetical"));
        assertTrue(prompt.contains("do not invent"));
        assertTrue(prompt.contains("exactly ONE"));
        String judgement = CoachKViva.judgementPrompt(s);
        assertTrue(judgement.contains("Strength / Gap / Next test"));
        assertTrue(CoachKViva.hasJudgementSections("Strength: x\nGap: y\nNext test: z"));
        assertFalse(CoachKViva.hasJudgementSections("Nice work overall."));
    }

    @Test
    public void honestyLabelsSeparateRulesAiAndLicence() {
        assertTrue(CoachKViva.HONESTY.contains("not a licence viva"));
        assertTrue(CoachKViva.RUBRIC_LABEL.contains("not an AI grade"));
        assertTrue(CoachKViva.AI_LABEL.contains("AI-generated"));
        assertTrue(CoachKViva.OFFLINE_LABEL.contains("Nothing here is a Coach K reply"));
        assertTrue(CoachKViva.VOICE_DISCLOSURE.contains("graded on the words you commit"));
        assertTrue(CoachKViva.workedExample().contains("hypothetical"));
        assertEquals(4, CoachKViva.starters().length);
    }
}
