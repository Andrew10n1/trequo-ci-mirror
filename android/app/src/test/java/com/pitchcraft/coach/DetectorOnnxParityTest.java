package com.pitchcraft.coach;

import static org.junit.Assert.*;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import java.io.File;
import java.nio.FloatBuffer;
import java.util.Collections;
import org.junit.Assume;
import org.junit.Test;

/**
 * Runs the quantised RF-DETR Small ONNX model on the JVM and compares it with the Python onnxruntime
 * reference (same input tensor). Skipped unless RFDETR_MODEL_PATH points at the model file.
 * Reference: Python onnxruntime on rfdetr-small-int8.onnx, input built with the formula below.
 */
public class DetectorOnnxParityTest {

    private static final int S = 512;
    private static final double TOL = 1e-3;

    /** Same synthetic tensor as the Python reference: three channels of a Gaussian blob (NCHW, float32). */
    private static float[] blobInput() {
        float[] x = new float[3 * S * S];
        double[] amp = {1.0, 0.5, 0.2};
        for (int c = 0; c < 3; c++) for (int y = 0; y < S; y++) for (int xi = 0; xi < S; xi++) {
            double dx = (xi - 128.0) / 60.0;
            double dy = (y - 300.0) / 120.0;
            double blob = Math.exp(-(dx * dx + dy * dy));
            x[c * S * S + y * S + xi] = (float) (blob * amp[c]);
        }
        return x;
    }

    @Test
    public void onnxSessionMatchesPythonReference() throws Exception {
        String path = System.getenv("RFDETR_MODEL_PATH");
        Assume.assumeTrue("RFDETR_MODEL_PATH not set", path != null && new File(path).isFile());

        OrtEnvironment env = OrtEnvironment.getEnvironment();
        try (OrtSession session = env.createSession(path, new OrtSession.SessionOptions());
             OnnxTensor input = OnnxTensor.createTensor(env, FloatBuffer.wrap(blobInput()), new long[] {1, 3, S, S});
             OrtSession.Result out = session.run(Collections.singletonMap("input", input))) {

            float[][][] dets = (float[][][]) out.get(0).getValue();   // [1][300][4] normalised cxcywh
            float[][][] labels = (float[][][]) out.get(1).getValue(); // [1][300][91] logits

            int best = -1;
            double bestP = -1;
            for (int q = 0; q < 300; q++) {
                double p = sigmoid(labels[0][q][1]);
                if (p > bestP) { bestP = p; best = q; }
            }

            assertEquals("argmax query", 10, best);
            assertEquals("person probability", 0.01850697, bestP, TOL);
            assertEquals(0.99696541, dets[0][best][0], TOL);
            assertEquals(0.50628477, dets[0][best][1], TOL);
            assertEquals(0.00688189, dets[0][best][2], TOL);
            assertEquals(0.97900230, dets[0][best][3], TOL);
            float[] expectedLabels = {-6.89264297f, -3.97092748f, -5.54060793f, -5.25234318f, -5.77496719f};
            for (int k = 0; k < 5; k++) {
                assertEquals("label logit " + k, expectedLabels[k], labels[0][best][k], TOL);
            }

            int personsOverThreshold = 0;
            for (int q = 0; q < 300; q++) if (sigmoid(labels[0][q][1]) > 0.35) personsOverThreshold++;
            assertEquals(0, personsOverThreshold);
        }
    }

    private static double sigmoid(double v) {
        return 1.0 / (1.0 + Math.exp(-v));
    }
}
