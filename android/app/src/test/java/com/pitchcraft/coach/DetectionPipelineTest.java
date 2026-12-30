package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class DetectionPipelineTest {

    private static PitchCornerCalibration pitch() {
        // Same normalised corners as the prototype's venue-B check: TL, TR, BR, BL.
        return PitchCornerCalibration.fromCorners(new double[]{
                370 / 1280.0, 130 / 635.0, 950 / 1280.0, 100 / 635.0,
                1225 / 1280.0, 325 / 635.0, 40 / 1280.0, 355 / 635.0});
    }

    @Test public void oneSamplePerSecondAtTwentyFiveFps() {
        assertEquals(3, DetectionFrameSchedule.sampleTimesUs(3_000_000L, 1.0).size());
        assertEquals(0L, (long) DetectionFrameSchedule.sampleTimesUs(3_000_000L, 1.0).get(0));
        assertEquals(1_000_000L, (long) DetectionFrameSchedule.sampleTimesUs(3_000_000L, 1.0).get(1));
    }

    @Test public void emptyForBadInputs() {
        assertTrue(DetectionFrameSchedule.sampleTimesUs(0, 1.0).isEmpty());
        assertTrue(DetectionFrameSchedule.sampleTimesUs(5_000_000L, 0).isEmpty());
    }

    @Test public void progressIsClamped() {
        assertEquals(0.5, DetectionFrameSchedule.progress(5, 10), 1e-12);
        assertEquals(1.0, DetectionFrameSchedule.progress(12, 10), 1e-12);
        assertEquals(1.0, DetectionFrameSchedule.progress(0, 0), 1e-12);
    }

    @Test public void playerOnPitchKeepsOneIdOffPitchIsDropped() {
        PitchCornerCalibration p = pitch();
        DetectionPipeline.State st = new DetectionPipeline.State();
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (int t = 0; t < 10; t++) {
            List<DetectorPrePost.Det> dets = new ArrayList<>();
            // On the pitch: centre of frame, foot inside the playing area.
            double x = 1800 + 4 * t;
            dets.add(new DetectorPrePost.Det(new double[]{x, 440, x + 30, 540}, 0.9));
            // Off the pitch: far above the far touchline (the stands).
            dets.add(new DetectorPrePost.Det(new double[]{1800, 5, 1830, 60}, 0.9));
            for (Object[] v : DetectionPipeline.processFrame(st, dets, p, 3840, 1906)) ids.add((Integer) v[0]);
        }
        assertEquals(1, ids.size());
    }

    @Test public void nullMaskKeepsEverything() {
        DetectionPipeline.State st = new DetectionPipeline.State();
        List<DetectorPrePost.Det> dets = new ArrayList<>();
        dets.add(new DetectorPrePost.Det(new double[]{1800, 5, 1830, 60}, 0.9));
        assertEquals(1, DetectionPipeline.processFrame(st, dets, null, 3840, 1906).size());
    }
}
