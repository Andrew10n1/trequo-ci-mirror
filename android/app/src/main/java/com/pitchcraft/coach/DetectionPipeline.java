package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Detector output for one frame -> pitch mask -> Kalman tracker. Pure logic, no Android. The detector and frame
 * decoding are the caller's job; this class only applies the mask and the tracker, one frame at a time.
 */
final class DetectionPipeline {
    /** Persisted tracker state for one clip. Create one per clip, feed frames in time order. */
    static final class State {
        final List<TrackerBoxKalman.Track> tracks = new ArrayList<>();
        final int[] nextId = {1};
    }

    private DetectionPipeline() { }

    /**
     * Keeps persons whose foot point lies on the calibrated pitch, then advances the tracker.
     * Returns the visible tracks for this frame as (id, box in frame pixels) pairs.
     */
    static List<Object[]> processFrame(State state, List<DetectorPrePost.Det> frameDets,
                                       PitchCornerCalibration pitch, int frameW, int frameH) {
        List<double[]> boxes = new ArrayList<>();
        for (DetectorPrePost.Det d : frameDets) {
            double[] b = d.box;
            double fx = ((b[0] + b[2]) / 2.0) / frameW;
            double fy = b[3] / frameH;
            if (pitch == null || pitch.containsFramePoint(fx, fy)) boxes.add(b);
        }
        return TrackerBoxKalman.step(state.tracks, boxes, 0.3, 30, state.nextId);
    }
}
