package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

/** JVM tests for the detector pre- and post-processing. Reference values were produced with torch (rfdetr convention). */
public class DetectorPrePostTest {

    /** The 6x4 synthetic image used for the torch reference: r = 40x, g = 60y, b = 25(x+y), all mod 256. */
    private static int[] syntheticImage() {
        int w = 6, h = 4;
        int[] rgb = new int[w * h * 3];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = (y * w + x) * 3;
            rgb[i] = (x * 40) % 256;
            rgb[i + 1] = (y * 60) % 256;
            rgb[i + 2] = ((x + y) * 25) % 256;
        }
        return rgb;
    }

    @Test public void preprocessMatchesTorchReferenceChannel0Row0() {
        float[] t = DetectorPrePost.preprocess(syntheticImage(), 6, 4, 8);
        float[] expect = {-2.117904f, -1.689785f, -1.176042f, -0.6623f, -0.148557f, 0.365185f, 0.878928f, 1.307047f};
        for (int x = 0; x < 8; x++) assertEquals(expect[x], t[x], 1e-4);
    }

    @Test public void preprocessMatchesTorchReferenceChannel1Row3() {
        float[] t = DetectorPrePost.preprocess(syntheticImage(), 6, 4, 8);
        int base = 1 * 8 * 8 + 3 * 8;
        for (int x = 0; x < 8; x++) assertEquals(-0.722689f, t[base + x], 1e-4);
    }

    @Test public void preprocessMatchesTorchReferenceChannel2Row7() {
        float[] t = DetectorPrePost.preprocess(syntheticImage(), 6, 4, 8);
        float[] expect = {-0.497255f, -0.224924f, 0.101874f, 0.428671f, 0.755469f, 1.082266f, 1.409063f, 1.681394f};
        int base = 2 * 8 * 8 + 7 * 8;
        for (int x = 0; x < 8; x++) assertEquals(expect[x], t[base + x], 1e-4);
    }

    @Test public void sigmoidKnownValues() {
        assertEquals(0.5, DetectorPrePost.sigmoid(0), 1e-12);
        assertEquals(0.7310585786, DetectorPrePost.sigmoid(1), 1e-9);
    }

    @Test public void decodeKeepsPersonsAboveThresholdAndMapsToPixels() {
        // Two queries. Query 0 is a person (class 1) with sigmoid 0.9 at centre (0.5, 0.5), size 0.2 x 0.4 of a 1000x500 crop.
        float[][] boxes = {{0.5f, 0.5f, 0.2f, 0.4f}, {0.1f, 0.1f, 0.1f, 0.1f}};
        float[][] logits = new float[2][91];
        logits[0][1] = (float) Math.log(0.9 / 0.1);
        logits[1][1] = (float) Math.log(0.1 / 0.9);
        List<DetectorPrePost.Det> dets = DetectorPrePost.decodePersons(boxes, logits, 1000, 500, 0.35);
        assertEquals(1, dets.size());
        double[] b = dets.get(0).box;
        assertEquals(400, b[0], 1e-3); // (0.5 - 0.1) * 1000
        assertEquals(150, b[1], 1e-3); // (0.5 - 0.2) * 500
        assertEquals(600, b[2], 1e-3);
        assertEquals(350, b[3], 1e-3);
        assertEquals(0.9, dets.get(0).score, 1e-6);
    }

    @Test public void decodeIgnoresOtherClasses() {
        float[][] boxes = {{0.5f, 0.5f, 0.2f, 0.4f}};
        float[][] logits = new float[1][91];
        logits[0][1] = -10f; // no person
        logits[0][37] = 10f; // sports ball, not a person
        assertTrue(DetectorPrePost.decodePersons(boxes, logits, 100, 100, 0.35).isEmpty());
    }
}
