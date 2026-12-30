package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Lane W7: DETECTED_FROM_VIDEO provenance must never read as a feed. */
public class DetectedFromVideoProvenanceTest {

    @Test
    public void sourceStringMapsToDetectedFromVideo() {
        assertEquals(TrackingSource.DETECTED_FROM_VIDEO,
                PitchReplayClip.trackingSourceFor(
                        "DETECTED_FROM_VIDEO · YOLO (football.pt) · imgsz1280 · clip.mp4"));
        assertEquals(TrackingSource.DETECTED_FROM_VIDEO,
                PitchReplayClip.trackingSourceFor("Detected from video (estimated)"));
    }

    @Test
    public void licenceFlagsAgplAndNoIdentities() {
        TrackingLicences.LicenceInfo info =
                TrackingLicences.forSource(TrackingSource.DETECTED_FROM_VIDEO);
        assertFalse(info.licenceShort.isEmpty());
        assertFalse(info.usageNote.isEmpty());
        assertFalse(info.attribution.isEmpty());
        assertTrue(TrackingSource.DETECTED_FROM_VIDEO.displayName
                .contains("estimated"));
    }

    @Test
    public void knownFeedsStillWinTheirOwnNames() {
        assertEquals(TrackingSource.IDSSE,
                PitchReplayClip.trackingSourceFor("IDSSE (DFL / TRACAB)"));
        assertEquals(TrackingSource.PITCH_REPLAY,
                PitchReplayClip.trackingSourceFor("synthetic demo clip"));
    }
}
