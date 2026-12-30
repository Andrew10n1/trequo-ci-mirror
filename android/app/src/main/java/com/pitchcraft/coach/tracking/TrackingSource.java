package com.pitchcraft.coach.tracking;

/** A tracking-data source the app can import from. */
public enum TrackingSource {
    SKILLCORNER("SkillCorner Open Data"),
    METRICA_CSV("Metrica Sports sample (CSV)"),
    METRICA_EPTS("Metrica Sports sample (FIFA EPTS)"),
    IDSSE("IDSSE (DFL / TRACAB)"),
    /**
     * Detected by Trequo's own desktop broadcast pipeline
     * ({@code tools/tracking/}: YOLO-style detection + ByteTrack-style
     * tracking + hand-calibrated homography). A single-camera
     * estimate, never measured/GPS tracking; labelled as such
     * wherever it is shown.
     */
    BROADCAST_CV("Broadcast CV estimate (Trequo pipeline)"),
    /**
     * A clip that came through the pitch-replay converter
     * ({@code tools/pitch-replay-clip.py}) from a producer the app cannot name
     * — synthetic data, an in-house CV pipeline, an unlabelled export. Labelled
     * as a clip rather than crediting a feed we cannot verify.
     */
    PITCH_REPLAY("Tracking clip (pitch-replay converter)"),
    /**
     * Positions detected by Trequo's own offline CV pipeline
     * ({@code tools/tracking}) from a video the owner lawfully holds.
     * Estimated positions only: track ids are anonymous, no player
     * identity, name or shirt number is ever asserted. Always labelled
     * DETECTED_FROM_VIDEO so it can never be read as licensed tracking.
     */
    DETECTED_FROM_VIDEO("Detected from video (Trequo CV pipeline, estimated)");

    public final String displayName;

    TrackingSource(String displayName) {
        this.displayName = displayName;
    }
}
