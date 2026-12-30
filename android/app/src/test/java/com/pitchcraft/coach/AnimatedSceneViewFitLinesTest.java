package com.pitchcraft.coach;

/* K20 (2026-12-04): a week day without tag/day labels yields "" from drawWeek, and
   wrapWordsNoCut returns an empty (non-null) list for "". fitLines() used to keep
   that empty list, so onDraw's lines.get(0) threw IndexOutOfBoundsException. An
   empty wrap must fall back to one line holding the (empty) text.
   Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class AnimatedSceneViewFitLinesTest {
    @SuppressWarnings("unchecked")
    private static List<String> fitLines(AnimatedSceneView v, String text) throws Exception {
        Method m = AnimatedSceneView.class.getDeclaredMethod("fitLines",
                String.class, float.class, float.class, float.class, int.class, boolean.class);
        m.setAccessible(true);
        Object fit = m.invoke(v, text, 20f, 10f, 200f, 1, true);
        java.lang.reflect.Field lines = fit.getClass().getDeclaredField("lines");
        lines.setAccessible(true);
        return (List<String>) lines.get(fit);
    }

    @Test public void emptyTextFitsToOneEmptyLine() throws Exception {
        AnimatedSceneView v = new AnimatedSceneView(RuntimeEnvironment.getApplication());
        List<String> lines = fitLines(v, "");
        assertEquals(1, lines.size());
        assertEquals("", lines.get(0));
    }

    @Test public void missingLabelNeverLeavesAnEmptyLineList() throws Exception {
        AnimatedSceneView v = new AnimatedSceneView(RuntimeEnvironment.getApplication());
        // Every label drawWeek can pass is either real text or "".
        for (String label : new String[]{"", "Mon", "High load"}) {
            List<String> lines = fitLines(v, label);
            assertFalse("fitLines(\"" + label + "\") must never return an empty list",
                    lines.isEmpty());
            assertEquals(label, lines.get(0));
        }
    }
}
