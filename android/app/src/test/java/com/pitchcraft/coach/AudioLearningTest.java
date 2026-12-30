package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class AudioLearningTest {

    @Test
    public void drillScriptReadsExistingTextWithRecallCue() {
        DJugendDrillLibrary.Drill d = DJugendCoTrainerTest.drill(
                "a", "Technik", 10, true, 0, "kognitiv");
        List<String> script = AudioLearning.scriptForDrill(d, 12);
        String all = String.join(" ", script);
        assertTrue(all.contains("Drill a"));
        assertTrue(all.contains("Ziel"));
        assertTrue(all.contains("Punkt eins"));
        assertTrue(all.contains("Pause. Sag laut"));
        for (String chunk : script) assertTrue(chunk.length() <= AudioLearning.MAX_CHUNK + 40);
    }

    @Test
    public void sessionScriptKeepsSafetyCheckAudible() {
        DJugendSessionEngine.Session s = DJugendCoTrainerTest.session(
                DJugendCoTrainerTest.drill("a", "Technik", 10, true, 0));
        String all = String.join(" ", AudioLearning.scriptForSession(s));
        assertTrue(all.contains("Vor Ort Sicherheit und Alter prüfen"));
        assertFalse(all.contains("Entwurf"));
        assertTrue(all.contains("Material"));
        assertTrue(all.contains("Reflexion"));
        assertTrue(AudioLearning.estimateMinutes(AudioLearning.scriptForSession(s)) >= 1);
    }

    @Test
    public void lessonScriptStripsMarkupAndChunksLongText() {
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 40; i++) longText.append("Ein Satz über Pressing und Abstände. ");
        List<String> script = AudioLearning.scriptForLesson(
                "**Pressing** <b>Grundlagen</b>", Arrays.asList(longText.toString()));
        String all = String.join(" ", script);
        assertFalse(all.contains("**"));
        assertFalse(all.contains("<b>"));
        assertTrue(all.contains("Fasse die Lektion in einem Satz zusammen"));
        for (String chunk : script) assertTrue(chunk.length() <= AudioLearning.MAX_CHUNK);
        assertEquals(0, AudioLearning.scriptForLesson("", Collections.emptyList()).size());
    }
}
