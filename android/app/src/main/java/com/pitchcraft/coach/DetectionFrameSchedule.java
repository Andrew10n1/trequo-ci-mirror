package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Which frames of an imported clip to analyse: one sample every 1/fps seconds, in microseconds (the unit
 * MediaMetadataRetriever uses). Pure logic, no Android. Progress is the fraction of samples already done.
 */
final class DetectionFrameSchedule {
    private DetectionFrameSchedule() { }

    /** Sample times in microseconds from 0 up to, but not including, durationUs. Empty for a non-positive duration. */
    static List<Long> sampleTimesUs(long durationUs, double fps) {
        List<Long> out = new ArrayList<>();
        if (durationUs <= 0 || !(fps > 0)) return out;
        long step = Math.round(1_000_000.0 / fps);
        if (step <= 0) step = 1;
        for (long t = 0; t < durationUs; t += step) out.add(t);
        return out;
    }

    /** Fraction done in 0..1 after `done` of `total` samples. */
    static double progress(int done, int total) {
        if (total <= 0) return 1.0;
        return Math.min(1.0, Math.max(0.0, done / (double) total));
    }
}
