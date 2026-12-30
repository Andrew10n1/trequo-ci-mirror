package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Written for the profile lane. Not run: testing was paused when this was authored. Plain JVM. */
public class CoachContextBuilderTest {
    @Test
    public void weaknessLinesUseTitlesOnlyAndSayWhenNothingIsRecorded() {
        CoachContextBuilder.Inputs in = new CoachContextBuilder.Inputs();
        in.shareNotes = true;
        String none = CoachContextBuilder.build(in);
        assertTrue(none.contains("no quizzes finished yet"));
        in.shareNotes = false;
        in.quizzedLessons = 5;
        in.currentTrackName = "Track One";
        in.revisitLessons.add("Pressing as a System");
        String off = CoachContextBuilder.build(in);
        assertFalse(off.contains("Pressing as a System"));
        assertFalse(off.contains("Track One"));
        in.shareNotes = true;
        String ctx = CoachContextBuilder.build(in);
        assertTrue(ctx.contains("Pressing as a System"));
        assertTrue(ctx.contains("Track One"));
        assertTrue(ctx.contains("completion, not competency"));
        assertTrue(ctx.length() <= CoachContextBuilder.MAX_CHARS);
    }

    @Test
    public void clippedContextEndsWithAVisibleMarker() {
        CoachContextBuilder.Inputs in = new CoachContextBuilder.Inputs();
        in.shareNotes = true;
        StringBuilder long198 = new StringBuilder();
        for (int i = 0; i < 198; i++) long198.append('a');
        in.gameModelBuild = long198 + "bb";
        in.gameModelAttack = long198 + "bc";
        in.gameModelDefence = long198 + "bd";
        in.gameModelTransitions = long198 + "be";
        StringBuilder long298 = new StringBuilder();
        for (int i = 0; i < 298; i++) long298.append('c');
        in.lessonAnswer = long298 + "dd";
        in.sessionObjective = long298 + "de";
        String ctx = CoachContextBuilder.build(in);
        assertTrue("must be capped", ctx.length() <= CoachContextBuilder.MAX_CHARS);
        assertTrue("a cut context must say it was cut: ..." + ctx.substring(ctx.length() - 12),
                ctx.endsWith("…"));
    }
}
