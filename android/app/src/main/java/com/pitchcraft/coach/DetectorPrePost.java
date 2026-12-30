package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Pre- and post-processing for the RF-DETR detector exported to ONNX (Small, input 512x512, see the tracker
 * notes). Pure logic, no Android: the caller supplies pixels and raw output arrays. Matches rfdetr's
 * torchvision convention: bilinear resize with half-pixel centres and antialias off, then ImageNet normalisation.
 */
final class DetectorPrePost {
    private DetectorPrePost() { }

    static final float[] MEAN = {0.485f, 0.456f, 0.406f};
    static final float[] STD = {0.229f, 0.224f, 0.225f};
    /** COCO category ids in the 91-slot layout: person = 1. */
    static final int CLASS_PERSON = 1;

    /** One detection: box x1, y1, x2, y2 in pixels of the crop it came from, and a confidence in 0..1. */
    static final class Det {
        final double[] box;
        final double score;
        Det(double[] box, double score) { this.box = box; this.score = score; }
    }

    /**
     * Resizes an RGB image (row-major, 3 bytes per pixel, rgb order) to size x size and returns a CHW float tensor,
     * normalised. Half-pixel bilinear sampling, the same mapping as torch.nn.functional.interpolate(align_corners=False).
     */
    static float[] preprocess(int[] rgb, int srcW, int srcH, int size) {
        float[] out = new float[3 * size * size];
        double sx = (double) srcW / size, sy = (double) srcH / size;
        for (int y = 0; y < size; y++) {
            double fy = Math.max(0, (y + 0.5) * sy - 0.5);
            int y0 = (int) Math.floor(fy), y1 = Math.min(y0 + 1, srcH - 1);
            double wy = fy - y0;
            if (y0 > srcH - 1) { y0 = srcH - 1; wy = 0; }
            for (int x = 0; x < size; x++) {
                double fx = Math.max(0, (x + 0.5) * sx - 0.5);
                int x0 = (int) Math.floor(fx), x1 = Math.min(x0 + 1, srcW - 1);
                double wx = fx - x0;
                if (x0 > srcW - 1) { x0 = srcW - 1; wx = 0; }
                for (int c = 0; c < 3; c++) {
                    double v00 = channel(rgb, srcW, x0, y0, c), v01 = channel(rgb, srcW, x1, y0, c);
                    double v10 = channel(rgb, srcW, x0, y1, c), v11 = channel(rgb, srcW, x1, y1, c);
                    double top = v00 + (v01 - v00) * wx;
                    double bot = v10 + (v11 - v10) * wx;
                    double v = (top + (bot - top) * wy) / 255.0;
                    out[c * size * size + y * size + x] = (float) ((v - MEAN[c]) / STD[c]);
                }
            }
        }
        return out;
    }

    private static double channel(int[] rgb, int w, int x, int y, int c) {
        return rgb[(y * w + x) * 3 + c];
    }

    /**
     * Decodes raw outputs: boxes is [queries][4] in normalised centre-x, centre-y, width, height (0..1 of the input),
     * logits is [queries][classes]. Keeps person detections whose sigmoid score is above threshold, and maps the
     * boxes to pixels of a cropW x cropH crop.
     */
    static List<Det> decodePersons(float[][] boxes, float[][] logits, int cropW, int cropH, double threshold) {
        List<Det> out = new ArrayList<>();
        for (int q = 0; q < boxes.length; q++) {
            double score = sigmoid(logits[q][CLASS_PERSON]);
            if (score <= threshold) continue;
            double cx = boxes[q][0], cy = boxes[q][1], w = boxes[q][2], h = boxes[q][3];
            double[] px = {(cx - w / 2) * cropW, (cy - h / 2) * cropH, (cx + w / 2) * cropW, (cy + h / 2) * cropH};
            out.add(new Det(px, score));
        }
        return out;
    }

    static double sigmoid(double x) {
        return 1.0 / (1.0 + Math.exp(-x));
    }
}
