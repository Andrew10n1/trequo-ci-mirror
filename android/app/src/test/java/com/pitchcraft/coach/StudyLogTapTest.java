package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Tap-to-log mapping: pitch position, timeline time, and match minute from a video time.
 * The pitch rectangle is the 105:68 fit (105 wide, 68 deep), so a 1050x680 area draws the
 * pitch edge to edge. Not run here: no Android SDK in this environment.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyLogTapTest {

    @Test
    public void pitchPointMapsCentreAndCorners() {
        float[] centre = StudyLogTap.pitchPoint(525f, 340f, 0, 0, 1050f, 680f);
        assertEquals(0.5f, centre[0], 0.001f);
        assertEquals(0.5f, centre[1], 0.001f);
        float[] topLeft = StudyLogTap.pitchPoint(0f, 0f, 0, 0, 1050f, 680f);
        assertEquals(0f, topLeft[0], 0.001f);
        assertEquals(0f, topLeft[1], 0.001f);
        float[] bottomRight = StudyLogTap.pitchPoint(1050f, 680f, 0, 0, 1050f, 680f);
        assertEquals(1f, bottomRight[0], 0.001f);
        assertEquals(1f, bottomRight[1], 0.001f);
    }

    @Test
    public void pitchPointClampsATouchOutsideThePitch() {
        float[] outside = StudyLogTap.pitchPoint(-50f, 900f, 0, 0, 1050f, 680f);
        assertEquals(0f, outside[0], 0.001f);
        assertEquals(1f, outside[1], 0.001f);
    }

    @Test
    public void onPitchKnowsInsideFromOutside() {
        assertTrue(StudyLogTap.onPitch(525f, 340f, 0, 0, 1050f, 680f));
        assertFalse(StudyLogTap.onPitch(-10f, 340f, 0, 0, 1050f, 680f));
        assertFalse(StudyLogTap.onPitch(525f, 700f, 0, 0, 1050f, 680f));
    }

    @Test
    public void pitchRectKeepsThe105To68Shape() {
        // A tall area: the pitch is width-bound, centred vertically.
        float[] r = StudyLogTap.pitchRect(0, 0, 1050f, 1000f);
        assertEquals(1050f, r[2], 0.01f);
        assertEquals(680f, r[3], 0.01f);
        assertEquals(160f, r[1], 0.01f);
    }

    @Test
    public void videoMsForTapScalesWithDuration() {
        assertEquals(3_600_000L, StudyLogTap.videoMsForTap(0.5f, 7_200_000L));
        assertEquals(0L, StudyLogTap.videoMsForTap(0f, 7_200_000L));
        assertEquals(7_200_000L, StudyLogTap.videoMsForTap(1f, 7_200_000L));
        assertEquals(7_200_000L, StudyLogTap.videoMsForTap(1.5f, 7_200_000L));
        assertEquals(-1, StudyLogTap.videoMsForTap(0.5f, 0));
    }

    @Test
    public void matchMinuteIsOneBasedFromKickoff() {
        assertEquals(1, StudyLogTap.matchMinuteFor(0L, 0L));
        assertEquals(1, StudyLogTap.matchMinuteFor(59_999L, 0L));
        assertEquals(2, StudyLogTap.matchMinuteFor(60_000L, 0L));
        // 63:00 elapsed is the 64th minute: minute 1 is the first 60 seconds, so
        // minute N runs from (N-1):00 to (N-1):59 — the old 63 here forgot the +1.
        assertEquals(64, StudyLogTap.matchMinuteFor(3_780_000L, 0L));
    }

    @Test
    public void matchMinuteHonoursTheKickoffOffset() {
        // Kick-off sits 30 seconds into the video: 90 seconds of video is minute 2.
        assertEquals(2, StudyLogTap.matchMinuteFor(90_000L, 30_000L));
        assertEquals(1, StudyLogTap.matchMinuteFor(30_000L, 30_000L));
        // Before kick-off, and with no captured time, the minute is unknown (0), never guessed.
        assertEquals(0, StudyLogTap.matchMinuteFor(10_000L, 30_000L));
        assertEquals(0, StudyLogTap.matchMinuteFor(-1L, 0L));
    }

    @Test
    public void clockLabelFormatsMinutesAndSeconds() {
        assertEquals("0:05", StudyLogTap.clockLabel(5_000L));
        assertEquals("12:34", StudyLogTap.clockLabel(754_000L));
        assertEquals("63:00", StudyLogTap.clockLabel(3_780_000L));
        assertEquals("--:--", StudyLogTap.clockLabel(-1L));
    }
}
