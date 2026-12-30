package com.pitchcraft.coach;

import static org.junit.Assert.*;

import com.pitchcraft.coach.learning.CoachingDecisionFeedback;
import com.pitchcraft.coach.learning.RetrievalQueue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Fail-first tests for the structured learning models: honest feedback, deterministic retrieval. */
public class CoachingLearningModelTest {
    @Test public void emptyDecisionDoesNotPretendToScore() {
        CoachingDecisionFeedback.Result r = CoachingDecisionFeedback.build("", "2v2 on two goals", new String[]{"cover the far post"});
        assertEquals("empty", r.state);
        assertTrue(r.diagnosis.contains("No diagnosis"));
        assertTrue(r.action.contains("Write your decision"));
        assertFalse(r.followUp.isEmpty());
    }

    @Test public void reasonedAnswerIsRecognisedWithoutInventingCorrectness() {
        CoachingDecisionFeedback.Result r = CoachingDecisionFeedback.build(
                "I saw the winger stay high so I decided to shift the back line and cover the far post because the space behind was open.",
                "", new String[]{"cover the far post"});
        assertEquals("reasoned", r.state);
        assertTrue(r.evidence.contains("You gave a reason"));
        assertTrue(r.action.contains("You named an action"));
        assertFalse(r.diagnosis.isEmpty());
        // The model never claims the answer was right and never produces a numeric score.
        assertFalse(r.diagnosis.toLowerCase().contains("correct"));
        assertFalse(r.diagnosis.toLowerCase().contains("score"));
    }

    @Test public void missingEvidenceAndActionAreNamed() {
        CoachingDecisionFeedback.Result r = CoachingDecisionFeedback.build("Pass to the winger.", "", null);
        assertEquals("needs-thinking", r.state);
        assertTrue(r.evidence.contains("does not yet say what you observed"));
        assertTrue(r.action.contains("You named an action"));
    }

    @Test public void oversizedInputIsBounded() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 300; i++) sb.append("press and cover ");
        CoachingDecisionFeedback.Result r = CoachingDecisionFeedback.build(sb.toString(), "", null);
        assertEquals("reasoned", r.state);
        assertTrue(r.diagnosis.length() <= 140);
    }

    @Test public void retrievalQueueIsDeterministicAndHonest() {
        List<String> ids = Arrays.asList("a", "b", "c", "d");
        List<RetrievalQueue.Attempt> attempts = Arrays.asList(
                new RetrievalQueue.Attempt("a", 0.8f, 100),
                new RetrievalQueue.Attempt("b", 0.2f, 200),
                new RetrievalQueue.Attempt("c", -1f, 300));
        List<RetrievalQueue.Item> q = RetrievalQueue.build(ids, attempts, 4);
        assertEquals(4, q.size());
        assertEquals("d", q.get(0).conceptId);
        assertEquals("not attempted yet", q.get(0).reason);
        assertEquals("c", q.get(1).conceptId);
        assertEquals("b", q.get(2).conceptId);
        assertEquals("a", q.get(3).conceptId);
        List<RetrievalQueue.Item> again = RetrievalQueue.build(ids, attempts, 4);
        for (int i = 0; i < q.size(); i++) {
            assertEquals(q.get(i).conceptId, again.get(i).conceptId);
            assertEquals(q.get(i).reason, again.get(i).reason);
        }
    }

    @Test public void emptyInputsProduceEmptyQueue() {
        assertTrue(RetrievalQueue.build(Collections.<String>emptyList(), null, 5).isEmpty());
        assertTrue(RetrievalQueue.build(Arrays.asList("x"), null, 0).isEmpty() == false);
    }
}
