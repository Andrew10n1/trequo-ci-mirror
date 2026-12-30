package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/** A11: one fixed challenge question per session. Plain JVM, no Android classes. */
public class CoachKSessionQuestionTest {
    @Test
    public void sameSessionAlwaysGetsTheSameQuestion() {
        assertEquals(CoachKSessionQuestion.forSession("session-42"), CoachKSessionQuestion.forSession("session-42"));
    }

    @Test
    public void everyQuestionComesFromTheFixedList() {
        for (String key : new String[] {"a", "b", "2026-12-16", "", null, "  spaced  "}) {
            Set<String> fixed = new HashSet<>();
            for (String q : CoachKSessionQuestion.QUESTIONS) fixed.add(q);
            assertTrue(fixed.contains(CoachKSessionQuestion.forSession(key)));
            int i = CoachKSessionQuestion.indexFor(key);
            assertTrue(i >= 0 && i < CoachKSessionQuestion.QUESTIONS.length);
        }
    }

    @Test
    public void differentSessionsSpreadAcrossTheList() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 60; i++) seen.add(CoachKSessionQuestion.forSession("session-" + i));
        assertTrue("expected more than one question across sessions", seen.size() > 1);
    }

    @Test
    public void questionsAskForReasoningNotScores() {
        for (String q : CoachKSessionQuestion.QUESTIONS) {
            assertFalse(q.toLowerCase().contains("score"));
            assertTrue(q.endsWith("?"));
        }
    }
}
