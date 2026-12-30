package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane D import UX: pipeline JSON provenance/quality parsing, summary
 * card before analysis, gated export, human-readable validation
 * errors with a retry step.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingImportSummaryTest {

    /** Minimal clip JSON; {@code extra} is inserted before "frames". */
    private static String clipJson(String source, String extra, int frameCount) {
        StringBuilder frames = new StringBuilder();
        for (int i = 0; i < frameCount; i++) {
            if (i > 0) frames.append(',');
            frames.append("{\"frame\":").append(i)
                    .append(",\"t\":").append(i * 0.04)
                    .append(",\"tracks\":[")
                    .append("{\"id\":7,\"role\":\"home\",\"x\":").append(-20 + i * 0.1)
                    .append(",\"y\":0,\"observed\":true,\"confidence\":0.9},")
                    .append("{\"id\":9,\"role\":\"away\",\"x\":20,\"y\":0,"
                            + "\"observed\":true},")
                    .append("{\"id\":1,\"role\":\"ball\",\"x\":-20,\"y\":0,"
                            + "\"observed\":true}]}");
        }
        return "{\"contract\":\"trequo.tracking-clip/1\","
                + "\"fromContract\":\"pitch-replay/match.json@1\","
                + "\"formatVersion\":1,\"fps\":25,\"nFrames\":" + frameCount + ","
                + "\"pitch\":{\"length\":105,\"width\":68},"
                + "\"homeAttacks\":\"right\","
                + "\"source\":\"" + source + "\",\"sourceVideo\":null,"
                + "\"home\":{\"name\":\"Us\",\"colour\":\"#E63946\"},"
                + "\"away\":{\"name\":\"Them\",\"colour\":\"#2A6FDB\"},"
                + "\"segments\":[{\"startFrame\":0,\"endFrame\":"
                + (frameCount - 1) + ",\"usable\":true,\"reason\":null}],"
                + extra
                + "\"frames\":[" + frames + "]}";
    }

    private static final String PIPELINE_BLOCKS =
            "\"provenance\":{\"kind\":\"detected_from_video\","
                    + "\"producer\":\"trequo-tracking\",\"model\":\"yolo+bytetrack\","
                    + "\"rightsAttested\":true},"
                    + "\"quality\":{\"coverage\":0.62,\"ballCoverage\":0.5,"
                    + "\"idFragmentation\":1.4,\"idSwitches\":7,"
                    + "\"calibrationErrorM\":0.35,\"meanConfidence\":0.81},";

    @Test
    public void pipelineJsonProvenanceAndQualityAreParsedAndGate() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(
                clipJson("Own match, own camera", PIPELINE_BLOCKS, 10));
        assertEquals(TrackingProvenance.Kind.DETECTED_FROM_VIDEO,
                clip.provenance.kind);
        assertEquals(0.62, clip.provenance.quality.coverage, 1e-9);
        assertEquals(1.4, clip.provenance.quality.idFragmentation, 1e-9);
        assertEquals(7, clip.provenance.quality.idSwitches.intValue());
        assertEquals(0.35, clip.provenance.quality.calibrationErrorM, 1e-9);
        assertTrue(clip.provenance.rightsAttested);
        assertTrue(clip.honestyLabel().contains("Detected from video"));
        assertFalse(clip.honestyLabel().contains("Measured feed"));
        assertTrue(clip.provenanceNote().contains("coverage 62%"));

        TrackingImportSummary.Summary summary = TrackingImportSummary.of(clip);
        // 62% producer coverage: physical claims refused, shape allowed.
        assertFalse(summary.physicalGate.allowed);
        assertTrue(summary.shapeGate.allowed);
        String headline = summary.headlineEn();
        assertTrue(headline.contains("Before analysis"));
        assertTrue(headline.contains("Detected from video (not measured)"));
        assertTrue(headline.contains("Speed/distance claims refused"));
        assertTrue(headline.contains("62%"));
        assertTrue(summary.headlineDe().contains("Vor der Analyse"));
        assertTrue(summary.headlineDe().contains("verweigert"));
    }

    @Test
    public void gatedExportCarriesProvenanceAndNoRefusedNumbers() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(
                clipJson("Own match, own camera", PIPELINE_BLOCKS, 10));
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                clip.frames, clip.match, clip::usable, clip.homeAttacksStated);
        String export = TrackingImportSummary.exportTextEn(clip, report);
        assertTrue(export.contains("Provenance: Detected from video"));
        assertTrue(export.contains("Personal use only"));
        assertTrue(export.contains("Speed/distance claims refused"));
        // Player distance lines are refused numbers: absent from export.
        assertFalse(export.contains("tracked s (coverage"));
    }

    @Test
    public void qualityAliasesAreAccepted() {
        String extra = "\"provenance\":{\"kind\":\"detected\"},"
                + "\"quality\":{\"coverage\":0.9,"
                + "\"trackFragmentsPerPlayer\":1.2,"
                + "\"homographyErrorM\":0.4},";
        PitchReplayClip.Clip clip = PitchReplayClip.parse(
                clipJson("Own camera", extra, 5));
        assertEquals(1.2, clip.provenance.quality.idFragmentation, 1e-9);
        assertEquals(0.4, clip.provenance.quality.calibrationErrorM, 1e-9);
    }

    @Test
    public void outOfRangeQualityIsRefusedNotClamped() {
        String extra = "\"quality\":{\"coverage\":1.4},";
        try {
            PitchReplayClip.parse(clipJson("Own camera", extra, 5));
            fail("coverage 1.4 must be refused");
        } catch (PitchReplayClip.ClipFormatException e) {
            assertTrue(e.getMessage().contains("between 0 and 1"));
        }
    }

    @Test
    public void oldClipsWithoutBlocksStillClassifyFromSource() {
        PitchReplayClip.Clip demo = PitchReplayClip.parse(
                clipJson("Synthetic demo clip (not a real match)", "", 5));
        assertEquals(TrackingProvenance.Kind.DEMO_SYNTHETIC, demo.provenance.kind);
        assertFalse(demo.provenance.quality.stated());
        PitchReplayClip.Clip unknown = PitchReplayClip.parse(
                clipJson("Some export", "", 5));
        assertEquals(TrackingProvenance.Kind.IMPORTED_UNKNOWN,
                unknown.provenance.kind);
    }

    @Test
    public void csvImportIsUnknownWithSummaryCard() {
        String csv = "frame,team,player,x,y\n"
                + "0,home,7,-20,0\n0,away,9,20,0\n0,ball,ball,-20,0\n"
                + "1,home,7,-19,0\n1,away,9,20,0\n1,ball,ball,-19,0\n";
        TrackingImport.Result result = TrackingImport.fromCsv(csv, "match.csv");
        assertEquals(TrackingProvenance.Kind.IMPORTED_UNKNOWN,
                result.clip.provenance.kind);
        assertTrue(result.reading.contains("Before analysis"));
        assertTrue(result.reading.contains("Imported file (producer unknown)"));
        assertEquals(2, result.summary.framesWritten);
        // Provenance survives the stored-JSON round trip.
        PitchReplayClip.Clip roundTrip = PitchReplayClip.parse(result.json);
        assertEquals(TrackingProvenance.Kind.IMPORTED_UNKNOWN,
                roundTrip.provenance.kind);
    }

    @Test
    public void clipJsonImportReadingLeadsWithSummary() {
        TrackingImport.Result result = TrackingImport.fromClipJson(
                clipJson("Own match, own camera", PIPELINE_BLOCKS, 10),
                "pipeline.json");
        assertTrue(result.reading.contains("Before analysis"));
        assertTrue(result.reading.contains("Detected from video"));
        assertFalse(result.summary.physicalGate.allowed);
    }

    @Test
    public void humanErrorsExplainFixAndRetry() {
        String contract = TrackingImportSummary.humanErrorEn(
                "unsupported contract: other/9 (expected trequo.tracking-clip/1)");
        assertTrue(contract.contains("not a Trequo tracking clip"));
        assertTrue(contract.contains("try again"));
        assertTrue(contract.contains("Nothing was stored"));
        assertTrue(contract.contains("[unsupported contract"));

        String header = TrackingImportSummary.humanErrorEn(
                "tracking CSV header must contain frame,team,player,x,y (missing x)");
        assertTrue(header.contains("missing a required column"));

        String coords = TrackingImportSummary.humanErrorEn(
                "tracking CSV line 3: x,y must be metres in the centre-origin "
                        + "frame (x ±52.5, y ±34); got 900,400");
        assertTrue(coords.contains("centre-origin"));
        assertTrue(coords.contains("refused, not rescaled"));

        String empty = TrackingImportSummary.humanErrorDe("tracking CSV is empty");
        assertTrue(empty.contains("leer"));
        assertTrue(empty.contains("Es wurde nichts gespeichert"));

        String tooBig = TrackingImportSummary.humanErrorEn(
                "Tracking file is over 16 MB; shorten the window and import again.");
        assertTrue(tooBig.contains("too large"));
    }
}
