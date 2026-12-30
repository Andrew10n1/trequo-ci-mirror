package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane D provenance truth: detected/demo/unknown data is never
 * labelled measured, a measured claim from an unnamed producer is
 * downgraded out loud, and quality gates refuse with counts.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingProvenanceTest {

    private static TrackingProvenance.Info classify(TrackingSource source,
                                                    String sourceText,
                                                    String declared) {
        return TrackingProvenance.classify(source, sourceText, declared,
                TrackingProvenance.Quality.unknown(), false);
    }

    @Test
    public void demoClipIsSyntheticNeverMeasured() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Synthetic demo clip (not a real match)", null);
        assertEquals(TrackingProvenance.Kind.DEMO_SYNTHETIC, info.kind);
        assertTrue(info.labelEn().contains("synthetic"));
        assertFalse(info.labelEn().startsWith("Measured"));
        assertTrue(info.talkBackEn().contains("synthetic"));
    }

    @Test
    public void detectedClipIsDetectedNeverMeasured() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Detected from video: RF-DETR Small INT8 on device, "
                        + "unverified against ground truth", null);
        assertEquals(TrackingProvenance.Kind.DETECTED_FROM_VIDEO, info.kind);
        assertTrue(info.labelEn().contains("not measured"));
        assertTrue(info.labelDe().contains("nicht gemessen"));
        // Rights not attested in the file: stated, personal use only.
        assertTrue(info.labelEn().contains("personal use only"));
    }

    @Test
    public void pipelineDeclarationIsHonoured() {
        TrackingProvenance.Quality quality = new TrackingProvenance.Quality(
                0.93, 0.88, 1.4, 12, 0.35, 0.81, "trequo-tracking", "yolo+bytetrack");
        TrackingProvenance.Info info = TrackingProvenance.classify(
                TrackingSource.PITCH_REPLAY, "Own match, own camera",
                "detected_from_video", quality, true);
        assertEquals(TrackingProvenance.Kind.DETECTED_FROM_VIDEO, info.kind);
        assertTrue(info.declaredInFile);
        assertFalse(info.measuredClaimDowngraded);
        assertTrue(info.quality.lineEn().contains("coverage 93%"));
        assertTrue(info.quality.lineEn().contains("ID fragmentation 1.40"));
        assertTrue(info.quality.lineEn().contains("calibration error 0.35 m"));
        assertTrue(info.quality.lineDe().contains("Abdeckung 93%"));
    }

    @Test
    public void measuredClaimFromUnnamedProducerIsDowngradedOutLoud() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Some export from somewhere", "measured_feed");
        assertEquals(TrackingProvenance.Kind.IMPORTED_UNKNOWN, info.kind);
        assertTrue(info.measuredClaimDowngraded);
        assertTrue(info.labelEn().contains("could not verify"));
    }

    @Test
    public void detectedTextBeatsMeasuredDeclaration() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Detected from video with YOLO and ByteTrack", "measured_feed");
        assertEquals(TrackingProvenance.Kind.DETECTED_FROM_VIDEO, info.kind);
        assertTrue(info.measuredClaimDowngraded);
    }

    @Test
    public void namedMeasuredFeedsStayMeasured() {
        assertEquals(TrackingProvenance.Kind.MEASURED_FEED,
                classify(TrackingSource.IDSSE,
                        "IDSSE (DFL / TRACAB) J03WMX — CC BY 4.0", "measured_feed").kind);
        assertEquals(TrackingProvenance.Kind.MEASURED_FEED,
                classify(TrackingSource.METRICA_CSV, "Metrica sample", null).kind);
    }

    @Test
    public void skillCornerIsBroadcastDetectionNotMeasured() {
        // Its own licence note: estimated by computer vision from
        // broadcast video. Calling it measured would repeat the defect.
        assertEquals(TrackingProvenance.Kind.DETECTED_FROM_VIDEO,
                classify(TrackingSource.SKILLCORNER, "SkillCorner Open Data", null).kind);
    }

    @Test
    public void userCsvIsImportedUnknown() {
        assertEquals(TrackingProvenance.Kind.IMPORTED_UNKNOWN,
                classify(TrackingSource.PITCH_REPLAY,
                        "User-imported tracking CSV match.csv", "imported_unknown").kind);
    }

    private TrackedMatch match() {
        List<TrackedPlayer> players = Arrays.asList(
                new TrackedPlayer("1", TeamSide.HOME, "H", null, null, null, true),
                new TrackedPlayer("2", TeamSide.AWAY, "A", null, null, null, true));
        return new TrackedMatch(TrackingSource.PITCH_REPLAY, "test", "Home", "Away",
                "H", "A", null, null, null, Pitch.STANDARD, players, 10.0,
                AttackDirection.PLUS_X, null);
    }

    private List<TrackingFrame> frames(int observed, int extrapolated) {
        List<TrackingFrame> frames = new ArrayList<>();
        int total = observed + extrapolated;
        for (int i = 0; i < total; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            players.put("1", new TrackedObject(new PitchPoint(0, 0), i < observed, null));
            frames.add(new TrackingFrame(i, i * 0.1, 1, players,
                    new TrackedObject(new PitchPoint(0, 0)), null, null));
        }
        return frames;
    }

    @Test
    public void physicalGateRefusesBelowCoverageWithCounts() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Detected from video", "detected_from_video");
        TrackingProvenance.FrameCounts counts = TrackingProvenance.countFrames(
                frames(6, 4), match(), TrackingAnalytics.allFrames());
        TrackingProvenance.GateVerdict gate =
                TrackingProvenance.physicalGate(info, counts, 25.0);
        assertFalse(gate.allowed);
        assertEquals(0.6, gate.effectiveCoverage, 1e-9);
        assertFalse(gate.coverageProducerStated);
        String refusal = gate.refusalEn("Speed/distance claims");
        assertTrue(refusal.contains("60%"));
        assertTrue(refusal.contains("80%"));
        assertTrue(refusal.contains("6 observed of 10"));
        assertTrue(gate.refusalDe("Tempo-/Distanzangaben").contains("verweigert"));
    }

    @Test
    public void physicalGateAllowsAboveCoverage() {
        TrackingProvenance.Quality quality = new TrackingProvenance.Quality(
                0.93, null, 1.4, null, 0.35, null, "trequo-tracking", null);
        TrackingProvenance.Info info = TrackingProvenance.classify(
                TrackingSource.PITCH_REPLAY, "Own camera", "detected_from_video",
                quality, true);
        TrackingProvenance.FrameCounts counts = TrackingProvenance.countFrames(
                frames(10, 0), match(), TrackingAnalytics.allFrames());
        TrackingProvenance.GateVerdict gate =
                TrackingProvenance.physicalGate(info, counts, 25.0);
        assertTrue(gate.allowed);
        assertTrue(gate.coverageProducerStated);
    }

    @Test
    public void physicalGateRefusesCalibrationFragmentationAndSlowSampling() {
        TrackingProvenance.Quality quality = new TrackingProvenance.Quality(
                0.95, null, 3.1, null, 1.8, null, "pipeline", null);
        TrackingProvenance.Info info = TrackingProvenance.classify(
                TrackingSource.PITCH_REPLAY, "Own camera", "detected_from_video",
                quality, true);
        TrackingProvenance.FrameCounts counts = TrackingProvenance.countFrames(
                frames(10, 0), match(), TrackingAnalytics.allFrames());
        TrackingProvenance.GateVerdict gate =
                TrackingProvenance.physicalGate(info, counts, 2.0);
        assertFalse(gate.allowed);
        String refusal = gate.refusalEn("Speed/distance claims");
        assertTrue(refusal.contains("calibration error 1.80 m"));
        assertTrue(refusal.contains("ID fragmentation 3.10"));
        assertTrue(refusal.contains("sampling rate 2.0 fps"));
    }

    @Test
    public void shapeGateRefusesBelowHalfCoverage() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Detected from video", "detected_from_video");
        TrackingProvenance.FrameCounts counts = TrackingProvenance.countFrames(
                frames(4, 6), match(), TrackingAnalytics.allFrames());
        assertFalse(TrackingProvenance.shapeGate(info, counts).allowed);
        TrackingProvenance.FrameCounts better = TrackingProvenance.countFrames(
                frames(6, 4), match(), TrackingAnalytics.allFrames());
        assertTrue(TrackingProvenance.shapeGate(info, better).allowed);
    }

    @Test
    public void exportLinesCarryProvenanceAndPersonalUse() {
        TrackingProvenance.Info info = classify(TrackingSource.PITCH_REPLAY,
                "Detected from video with YOLO", "detected_from_video");
        String export = String.join("\n", info.exportLinesEn());
        assertTrue(export.contains("Detected from video (not measured)"));
        assertTrue(export.contains("Personal use only"));
        assertTrue(String.join("\n", info.exportLinesDe())
                .contains("Nur persönlicher Gebrauch"));
    }
}
