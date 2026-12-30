package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;

/** Lane E (3 Dec 2026). Plain JVM: CoachKContext is pure logic. Written, not run (no toolchain here). */
public class CoachKContextTest {
    @Test
    public void freeContextHasNoMomentAndFoldsTheQuestionUnchanged() {
        CoachKContext ctx = CoachKContext.free();
        assertEquals(CoachKContext.Kind.FREE, ctx.kind);
        assertEquals("", ctx.contextText());
        assertEquals("Why does the press break down?", ctx.questionWithContext("Why does the press break down?"));
    }

    @Test
    public void matchMomentContextIsBoundedAndCarriesItsLines() {
        CoachKContext ctx = CoachKContext.forMatchMoment("Latest assessed practice",
                Arrays.asList("Rubric: application 7 / 10", "Passed (AI estimate)"));
        assertEquals(CoachKContext.Kind.MATCH_MOMENT, ctx.kind);
        assertTrue(ctx.contextText().contains("Latest assessed practice"));
        assertTrue(ctx.contextText().contains("application 7"));
        assertTrue(ctx.contextText().length() <= CoachKContext.MAX_CONTEXT_CHARS);
        String folded = ctx.questionWithContext("What should I work on?");
        assertTrue(folded.contains("What should I work on?"));
        assertTrue(folded.contains("Latest assessed practice"));
    }

    @Test
    public void sessionContextNamesTheObjective() {
        CoachKContext ctx = CoachKContext.forSession("Pressing triggers against a back three");
        assertEquals(CoachKContext.Kind.SESSION, ctx.kind);
        assertTrue(ctx.contextText().contains("Pressing triggers"));
    }

    @Test
    public void longContextIsClippedWithAVisibleMarker() {
        StringBuilder longLine = new StringBuilder();
        for (int i = 0; i < 1400; i++) longLine.append('x');
        CoachKContext ctx = CoachKContext.forMatchMoment("A very long moment",
                Arrays.asList(longLine.toString()));
        String text = ctx.contextText();
        assertTrue(text.length() <= CoachKContext.MAX_CONTEXT_CHARS);
        assertTrue(text.endsWith("\u2026"));
    }
}
