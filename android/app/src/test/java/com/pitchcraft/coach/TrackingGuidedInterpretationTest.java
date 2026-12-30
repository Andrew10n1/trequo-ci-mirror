package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.TrackingImportSummary;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane D guided tracking interpretation: commit-before-reveal,
 * Question→Evidence→Interpret→Next on constructed clips, gate
 * refusals as evidence, and the speed/distance/space-control
 * explainer entries (detected never worded as measured).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingGuidedInterpretationTest {

    /**
     * Two phases, 15 frames each at 10 fps. Phase A: home spread
     * (compactness ~21.2 m), ball on a home player. Phase B: home
     * tight (compactness ~4.2 m), ball on an away player. So home is
     * more compact without the ball.
     */
    private static String twoPhaseClipJson(String qualityBlock) {
        StringBuilder frames = new StringBuilder();
        double[][] homeSpread = {{-40, -15}, {-40, 15}, {-10, -15}, {-10, 15}};
        double[][] homeTight = {{-35, -3}, {-35, 3}, {-29, -3}, {-29, 3}};
        double[][] away = {{30, -5}, {30, 5}, {40, -5}, {40, 5}};
        for (int i = 0; i < 30; i++) {
            if (i > 0) frames.append(',');
            double[][] home = i < 15 ? homeSpread : homeTight;
            double[] ball = i < 15 ? homeSpread[0] : away[0];
            frames.append("{\"frame\":").append(i)
                    .append(",\"t\":").append(i * 0.1).append(",\"tracks\":[");
            for (int p = 0; p < 4; p++) {
                frames.append("{\"id\":").append(p + 1)
                        .append(",\"role\":\"home\",\"x\":").append(home[p][0])
                        .append(",\"y\":").append(home[p][1])
                        .append(",\"observed\":true},");
                frames.append("{\"id\":").append(p + 5)
                        .append(",\"role\":\"away\",\"x\":").append(away[p][0])
                        .append(",\"y\":").append(away[p][1])
                        .append(",\"observed\":true},");
            }
            frames.append("{\"id\":99,\"role\":\"ball\",\"x\":").append(ball[0])
                    .append(",\"y\":").append(ball[1])
                    .append(",\"observed\":true}]}");
        }
        return "{\"contract\":\"trequo.tracking-clip/1\","
                + "\"fromContract\":\"pitch-replay/match.json@1\","
                + "\"formatVersion\":1,\"fps\":10,\"nFrames\":30,"
                + "\"pitch\":{\"length\":105,\"width\":68},"
                + "\"homeAttacks\":\"right\","
                + "\"source\":\"Own match, own camera\",\"sourceVideo\":null,"
                + "\"home\":{\"name\":\"Us\",\"colour\":\"#E63946\"},"
                + "\"away\":{\"name\":\"Them\",\"colour\":\"#2A6FDB\"},"
                + "\"segments\":[{\"startFrame\":0,\"endFrame\":29,"
                + "\"usable\":true,\"reason\":null}],"
                + "\"provenance\":{\"kind\":\"detected_from_video\","
                + "\"producer\":\"trequo-tracking\",\"rightsAttested\":true},"
                + qualityBlock
                + "\"frames\":[" + frames + "]}";
    }

    private static PitchReplayClip.Clip goodClip() {
        return PitchReplayClip.parse(twoPhaseClipJson(
                "\"quality\":{\"coverage\":0.95,\"idFragmentation\":1.2,"
                        + "\"calibrationErrorM\":0.3},"));
    }

    @Test
    public void commitBeforeRevealIsEnforced() {
        TrackingGuidedInterpretation.Session session =
                new TrackingGuidedInterpretation.Session("compact_without_ball");
        assertFalse(session.canReveal());
        assertFalse(session.reveal());
        assertFalse(session.revealed());
        session.commit(0);
        assertTrue(session.canReveal());
        assertTrue(session.reveal());
        assertTrue(session.revealed());
        // Changing the question resets commit and reveal.
        session.select("space_control");
        assertEquals(-1, session.committed());
        assertFalse(session.revealed());
        // Out-of-range commits are ignored.
        session.commit(99);
        assertFalse(session.canReveal());
    }

    @Test
    public void everyQuestionHasNextActionAndParity() {
        assertEquals(4, TrackingGuidedInterpretation.QUESTIONS.size());
        for (TrackingGuidedInterpretation.Question q
                : TrackingGuidedInterpretation.QUESTIONS) {
            assertEquals(q.optionsEn.length, q.optionsDe.length);
            assertTrue(q.nextPage.equals("session") || q.nextPage.equals("boardpro"));
            assertFalse(q.nextLabelEn.isEmpty());
            assertFalse(q.nextLabelDe.isEmpty());
        }
    }

    @Test
    public void compactWithoutBallReadsTheConstructedPhases() {
        TrackingGuidedInterpretation.Read read = TrackingGuidedInterpretation
                .readFor("compact_without_ball", goodClip());
        assertEquals(0, read.correctOption);
        assertTrue(read.evidenceEn.contains("without ball"));
        assertTrue(read.evidenceEn.contains("visible home players/frame"));
        assertTrue(read.evidenceEn.contains("Detected from video"));
        assertTrue(read.interpretEn.contains("Descriptive"));
        assertTrue(read.verdictEn(0).contains("matches"));
        assertTrue(read.verdictEn(1).contains("evidence supports"));
        assertTrue(read.evidenceDe.contains("ohne Ball"));
    }

    @Test
    public void staticClipHasNoGroundAtSpeed() {
        TrackingGuidedInterpretation.Read read = TrackingGuidedInterpretation
                .readFor("most_ground_at_speed", goodClip());
        assertEquals(2, read.correctOption);
        assertTrue(read.evidenceEn.contains("No high-speed distance"));
    }

    @Test
    public void gateRefusalIsTheEvidenceAndCantTellIsCorrect() {
        PitchReplayClip.Clip thin = PitchReplayClip.parse(twoPhaseClipJson(
                "\"quality\":{\"coverage\":0.5,\"idFragmentation\":1.2,"
                        + "\"calibrationErrorM\":0.3},"));
        TrackingGuidedInterpretation.Read read = TrackingGuidedInterpretation
                .readFor("most_ground_at_speed", thin);
        assertEquals(2, read.correctOption);
        assertTrue(read.evidenceEn.contains("refused"));
        assertTrue(read.evidenceEn.contains("50%"));
        TrackingGuidedInterpretation.Read compact = TrackingGuidedInterpretation
                .readFor("compact_without_ball", thin);
        // 50% coverage clears the shape floor exactly: shape still reads.
        assertEquals(0, compact.correctOption);
    }

    @Test
    public void defensiveLineAndSpaceReadsCarryDenominators() {
        PitchReplayClip.Clip clip = goodClip();
        TrackingGuidedInterpretation.Read line = TrackingGuidedInterpretation
                .readFor("defensive_line", clip);
        // Deepest four home mean x: phase A -25, phase B -32, mean -28.5;
        // height = -28.5 + 52.5 = 24 m, under the 28 m split: deep line.
        assertEquals(1, line.correctOption);
        assertTrue(line.evidenceEn.contains("24.0 m above own goal"));
        TrackingGuidedInterpretation.Read space = TrackingGuidedInterpretation
                .readFor("space_control", clip);
        assertTrue(space.evidenceEn.contains("frames sampled"));
        assertTrue(space.interpretEn.contains("not professional pitch control"));
    }

    @Test
    public void explainersAreSixPartAndNeverCallDetectedMeasured() {
        PitchReplayClip.Clip clip = goodClip();
        TrackingImportSummary.Summary summary = TrackingImportSummary.of(clip);
        com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics.Report report =
                com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics.compute(
                        clip.frames, clip.match, clip::usable, clip.homeAttacksStated);
        MetricExplainer.Explanation speed = TrackingGuidedInterpretation
                .trackingSpeed(report.players.get(0), summary);
        assertEquals(6, speed.linesEn().length);
        assertEquals(6, speed.linesDe().length);
        assertTrue(speed.textEn().contains("Detected from video (not measured)"));
        assertFalse(speed.textEn().contains("Measured feed"));
        MetricExplainer.Explanation distance = TrackingGuidedInterpretation
                .trackingDistance(report.players.get(0), summary);
        assertEquals(6, distance.linesEn().length);
        assertTrue(distance.textEn().contains("Does not prove"));
        MetricExplainer.Explanation space = TrackingGuidedInterpretation
                .spaceControl(report, summary);
        assertEquals(6, space.linesEn().length);
        assertTrue(space.textEn().contains("Not time-to-intercept"));
        assertTrue(space.textDe().contains("Keine"));
    }

    @Test
    public void explainerRefusalWhenGateFails() {
        PitchReplayClip.Clip thin = PitchReplayClip.parse(twoPhaseClipJson(
                "\"quality\":{\"coverage\":0.5},"));
        TrackingImportSummary.Summary summary = TrackingImportSummary.of(thin);
        com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics.Report report =
                com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics.compute(
                        thin.frames, thin.match, thin::usable, thin.homeAttacksStated);
        MetricExplainer.Explanation speed = TrackingGuidedInterpretation
                .trackingSpeed(report.players.get(0), summary);
        assertTrue(speed.textEn().contains("refused"));
        assertTrue(speed.textEn().contains("50%"));
        assertTrue(speed.textDe().contains("verweigert"));
    }
}
