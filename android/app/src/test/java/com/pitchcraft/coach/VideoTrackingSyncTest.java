package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Video time to tracking frame and event links, with hand-worked answers at 25 fps. */
public class VideoTrackingSyncTest {

    // Tracking frame 0 starts at 60 s of video; 25 fps; 100 frames (4 s).
    private static final VideoTrackingSync.Calibration CAL = VideoTrackingSync.Calibration.of(60_000, 25, 100);

    @Test
    public void frameAtMatchesTheFrameOnScreen() {
        assertEquals(0, VideoTrackingSync.frameAt(CAL, 60_000));
        assertEquals(25, VideoTrackingSync.frameAt(CAL, 61_000));
        assertEquals(13, VideoTrackingSync.frameAt(CAL, 60_500)); // 12.5 rounds half up to 13
    }

    @Test
    public void outsideTheTrackingIsMinusOne() {
        assertEquals(-1, VideoTrackingSync.frameAt(CAL, 59_999));
        assertEquals(-1, VideoTrackingSync.frameAt(CAL, 64_000)); // frame 100 is past the end
        assertEquals(99, VideoTrackingSync.frameAt(CAL, 63_960));
    }

    @Test
    public void frameToVideoTimeRoundTrips() {
        assertEquals(60_000, VideoTrackingSync.videoMsOfFrame(CAL, 0));
        assertEquals(61_000, VideoTrackingSync.videoMsOfFrame(CAL, 25));
        assertEquals(-1, VideoTrackingSync.videoMsOfFrame(CAL, 100));
        assertEquals(25, VideoTrackingSync.frameAt(CAL, VideoTrackingSync.videoMsOfFrame(CAL, 25)));
    }

    @Test
    public void eventTimesMapToFramesOrMinusOne() {
        long[] events = {59_000, 60_000, 62_400, 70_000};
        assertArrayEquals(new int[]{-1, 0, 60, -1}, VideoTrackingSync.linkEvents(CAL, events));
    }

    @Test
    public void nearestEventRespectsTolerance() {
        long[] events = {10_000, 20_000, 30_000};
        assertEquals(1, VideoTrackingSync.nearestEvent(events, 19_000, 2_000));
        assertEquals(0, VideoTrackingSync.nearestEvent(events, 11_000, 2_000));
        assertEquals(-1, VideoTrackingSync.nearestEvent(events, 25_000, 2_000));
        assertEquals(-1, VideoTrackingSync.nearestEvent(new long[0], 1, 1));
    }

    @Test
    public void invalidCalibrationIsRejected() {
        assertNull(VideoTrackingSync.Calibration.of(0, 0, 10));
        assertNull(VideoTrackingSync.Calibration.of(0, 61, 10));
        assertNull(VideoTrackingSync.Calibration.of(0, 25, 0));
        assertEquals(-1, VideoTrackingSync.frameAt(null, 1000));
    }
}
