package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Pure-JVM checks of the scene label wrapping (one char = 1 unit wide). */
public class AnimatedLabelWrapTest {
    @Test public void shortTextStaysOnOneLine() {
        assertArrayEquals(new String[]{"side zone"}, AnimatedSceneView.wrapLabelWords("side zone", String::length, 20));
    }

    @Test public void longTextWrapsToTwoLinesAtWordBoundary() {
        String[] r = AnimatedSceneView.wrapLabelWords("N = neutral winger, positions illustrative", String::length, 24);
        assertEquals(2, r.length);
        assertEquals("N = neutral winger,", r[0]);
        assertEquals("positions illustrative", r[1]);
    }

    @Test public void overlongSecondLineIsCutWithEllipsis() {
        String[] r = AnimatedSceneView.wrapLabelWords("alpha beta gamma delta epsilon zeta eta theta iota", String::length, 12);
        assertEquals(2, r.length);
        assertTrue(r[1].length() <= 12);
        assertTrue(r[1].endsWith("\u2026"));
    }

    @Test public void singleLongWordIsNotSplit() {
        assertArrayEquals(new String[]{"Superlongwordwithoutspaces"}, AnimatedSceneView.wrapLabelWords("Superlongwordwithoutspaces", String::length, 5));
    }
}
