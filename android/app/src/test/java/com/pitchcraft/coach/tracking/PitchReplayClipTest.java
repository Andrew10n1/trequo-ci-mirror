package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.EventReplay;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.GZIPOutputStream;

/**
 * The clip contract: what a converted pitch-replay clip must contain, what the
 * reader refuses, and the honesty labels that keep tracking data out of the
 * "event data" slot.
 *
 * Fixture shape for every test below: 6 frames at 25 fps, frames 0-2 usable,
 * frames 3-5 an unusable "shot" segment, home track 7, away track 9, ball 1,
 * referee 12, and home's position extrapolated in frame 1 only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchReplayClipTest {

    private static final String SOURCE = "Metrica Sports sample";

    @Test
    public void parsesTheContractFields() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        assertEquals(PitchReplayClip.CONTRACT, clip.contract);
        assertEquals(PitchReplayClip.FROM_CONTRACT, clip.fromContract);
        assertEquals(PitchReplayClip.FORMAT_VERSION, clip.formatVersion);
        assertEquals(25.0, clip.fps, 1e-9);
        assertEquals(6, clip.nFrames);
        assertEquals(105.0, clip.pitch.lengthMeters, 1e-9);
        assertEquals(68.0, clip.pitch.widthMeters, 1e-9);
        assertEquals("left", clip.homeAttacks);
        assertTrue(clip.homeAttacksStated);
        assertEquals(0.24, clip.durationSeconds(), 1e-9);
        assertEquals("#E63946", clip.home.colourHex);
        assertEquals("#2A6FDB", clip.away.colourHex);
    }

    @Test
    public void playersComeFromHomeAndAwayRolesOnly() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        assertEquals(2, clip.match.players.size());
        assertEquals(TeamSide.HOME, clip.match.playerById("7").team);
        assertEquals(TeamSide.AWAY, clip.match.playerById("9").team);
        // The referee is validated but is not a team player, and the ball is
        // never a player: no invented team for either.
        assertNull(clip.match.playerById("12"));
        assertNull(clip.match.playerById("1"));
        assertNotNull(clip.frames.get(0).ball);
        // home + away only: the referee and the ball are not team players.
        assertEquals(2, clip.frames.get(0).players.size());
    }

    @Test
    public void extrapolatedPositionAndConfidenceSurvive() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        TrackedObject frameZero = clip.frames.get(0).players.get("7");
        TrackedObject frameOne = clip.frames.get(1).players.get("7");
        assertTrue(frameZero.isDetected);
        assertFalse("the converter's observed=false must stay false", frameOne.isDetected);
        assertEquals(0.9, frameZero.confidence, 1e-9);
        assertEquals(0.3, frameOne.confidence, 1e-9);
    }

    @Test
    public void unusableSegmentsAreKeptAndExcluded() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        assertEquals(2, clip.segments.size());
        assertTrue(clip.usable(0));
        assertTrue(clip.usable(2));
        assertFalse(clip.usable(3));
        assertEquals("shot", clip.unusableReason(4));
        assertNull(clip.unusableReason(1));
        // Frames outside every segment are not playable either.
        assertFalse(clip.usable(6));
        List<TrackingFrame> usable = clip.usableFrames();
        assertEquals(3, usable.size());
        assertEquals(0L, usable.get(0).frameIndex);
        assertEquals(2L, usable.get(2).frameIndex);
    }

    @Test
    public void statedDirectionMapsToTheCanonicalFrame() {
        assertEquals(AttackDirection.MINUS_X,
                PitchReplayClip.parse(validClip()).match.homeAttacksPeriod1);
        PitchReplayClip.Clip right = PitchReplayClip.parse(
                clip(SOURCE, "\"right\"", segments(), frames(6), 6, 1, "#E63946", 105.0, ""));
        assertEquals(AttackDirection.PLUS_X, right.match.homeAttacksPeriod1);
    }

    @Test
    public void unstatedDirectionIsFlaggedNotInvented() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(
                clip(SOURCE, "null", segments(), frames(6), 6, 1, "#E63946", 105.0, ""));
        assertNull(clip.homeAttacks);
        assertFalse(clip.homeAttacksStated);
        assertTrue(clip.provenanceNote().contains("attacking direction not stated"));
    }

    @Test
    public void provenanceNoteCountsObservedAndExtrapolated() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        // 2 players x 6 frames = 12 positions, one of them extrapolated.
        String note = clip.provenanceNote();
        assertTrue(note, note.contains("Observed position 11"));
        assertTrue(note, note.contains("extrapolated 1"));
        // The unusable segment spans frames 3..5, straight from the fixture.
        assertTrue(note, note.contains("3 frames marked unusable"));
    }

    @Test
    public void trackingLabelNeverReadsAsEventData() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        assertEquals("tracking", clip.dataKind());
        assertTrue(clip.honestyLabel().startsWith(PitchReplayClip.TRACKING_DATA_KIND));
        assertTrue(clip.honestyLabel(), clip.honestyLabel().contains(
                clip.provenance.shortLabelEn()));
        assertEquals(TrackingProvenance.Kind.MEASURED_FEED, clip.provenance.kind);
        assertFalse(clip.honestyLabel().toLowerCase(java.util.Locale.ROOT).contains("event"));

        EventReplay eventReplay = new EventReplay(EventReplay.Source.STATSBOMB,
                List.of(new EventReplay.Event(1.0, "pass", 0, 0, 1, 1,
                        List.of(new EventReplay.Dot(0, 0, true, true)))));
        assertEquals("event", eventReplay.dataKind());
        assertFalse("the two kinds must stay apart", clip.dataKind().equals(eventReplay.dataKind()));
        assertTrue(eventReplay.honestyLabel().startsWith("Event data"));
        assertTrue(eventReplay.notTrackingLabel().equals("Not tracking"));
    }

    @Test
    public void statisticsNoteKeepsTheRulesVisible() {
        String note = TrackingAnalytics.statisticsNote();
        assertTrue(note, note.contains("observed positions in usable frames"));
        assertTrue(note, note.contains("never owns the ball"));
        assertTrue(note, note.contains("unusable stretch"));
    }

    @Test
    public void knownFeedsKeepTheirAttributionAndUnknownProducersDoNot() {
        assertSame(TrackingSource.METRICA_CSV, PitchReplayClip.parse(validClip()).match.source);
        assertSame(TrackingSource.SKILLCORNER, PitchReplayClip.trackingSourceFor("SkillCorner Open"));
        assertSame(TrackingSource.IDSSE, PitchReplayClip.trackingSourceFor("DFL TRACAB export"));
        assertSame(TrackingSource.PITCH_REPLAY,
                PitchReplayClip.trackingSourceFor("in-house CV pipeline"));

        PitchReplayClip.Clip unknown = PitchReplayClip.parse(
                clip("in-house CV pipeline", "\"left\"", segments(), frames(6), 6, 1,
                        "#E63946", 105.0, ""));
        assertSame(TrackingSource.PITCH_REPLAY, unknown.match.source);
        // Every source must answer its docs, repo and licence without throwing.
        assertNotNull(TrackingSources.docsUrl(TrackingSource.PITCH_REPLAY));
        assertNotNull(TrackingSources.repoUrl(TrackingSource.PITCH_REPLAY));
        assertTrue(TrackingLicences.forSource(TrackingSource.PITCH_REPLAY)
                .licenceShort.toLowerCase(java.util.Locale.ROOT).contains("mit"));
    }

    @Test
    public void frameLookupStaysExact() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(validClip());
        assertEquals(1L, clip.frameAt(1).frameIndex);
        assertEquals(0.04, clip.frameAt(1).timeSeconds, 1e-9);
        assertNull(clip.frameAt(99));
    }

    @Test
    public void viewFootprintIsCarriedWhenPresent() {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(
                clip(SOURCE, "\"left\"", segments(), frames(6), 6, 1, "#E63946", 105.0,
                        ",\"view\":[[0,[-52.5,-34.0,52.5,-34.0,52.5,34.0,-52.5,34.0]]]"));
        assertEquals(1, clip.view.size());
        assertEquals(0.0, clip.view.get(0)[0], 1e-9);
        assertEquals(9, clip.view.get(0).length);
    }

    @Test
    public void gzipFilesReadThroughTheStreamReader() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer)) {
            gzip.write(validClip().getBytes(StandardCharsets.UTF_8));
        }
        PitchReplayClip.Clip clip = PitchReplayClip.read(
                new ByteArrayInputStream(buffer.toByteArray()), true);
        assertEquals(6, clip.nFrames);
        assertEquals(2, clip.match.players.size());
    }

    @Test
    public void converterOutputParsesAsTheContractSays() throws Exception {
        // Generated by tools/pitch-replay-clip.py from a fixture clip folder
        // (match.json + frames.csv): the two sides are tested against each other,
        // not against two hand-written copies of the same idea.
        String json;
        try (java.io.InputStream in =
                     getClass().getResourceAsStream("/tracking/pitch-replay-clip.json")) {
            assertNotNull("generated clip fixture is missing", in);
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        PitchReplayClip.Clip clip = PitchReplayClip.parse(json);

        assertEquals(25.0, clip.fps, 1e-9);
        assertEquals(6, clip.nFrames);
        assertEquals("Metrica Sports sample", clip.source);
        assertSame(TrackingSource.METRICA_CSV, clip.match.source);
        assertEquals(6, clip.frames.size());
        assertEquals(2, clip.match.players.size());
        assertEquals(-5.0, clip.frames.get(0).players.get("7").point.x, 1e-6);
        assertTrue(clip.usable(2));
        assertFalse(clip.usable(3));
        assertEquals("shot", clip.unusableReason(4));
        assertFalse(clip.frames.get(1).players.get("7").isDetected);
        // The converter wrote 12 player positions, one of them extrapolated.
        assertTrue(clip.provenanceNote().contains("Observed position 11"));
    }

    // ------------------------------------------------------------ rejections --

    @Test
    public void rejectsWrongContract() {
        assertRejected("unsupported contract",
                validClip().replace(PitchReplayClip.CONTRACT, "trequo.tracking-clip/9"));
    }

    @Test
    public void rejectsWrongFormatVersion() {
        assertRejected("unsupported formatVersion",
                clip(SOURCE, "\"left\"", segments(), frames(6), 6, 2, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsNonHexColour() {
        assertRejected("colour must be #RRGGBB",
                clip(SOURCE, "\"left\"", segments(), frames(6), 6, 1, "red", 105.0, ""));
    }

    @Test
    public void rejectsNonCanonicalPitch() {
        assertRejected("geometry is 105.0x68.0",
                clip(SOURCE, "\"left\"", segments(), frames(6), 6, 1, "#E63946", 100.0, ""));
    }

    @Test
    public void rejectsDuplicateFrameAndTrack() {
        String duplicate = frames(6).replace(
                "{\"frame\":2,\"t\":0.08,\"tracks\":[",
                "{\"frame\":2,\"t\":0.08,\"tracks\":["
                        + "{\"id\":7,\"role\":\"home\",\"x\":0,\"y\":0,\"observed\":true},"
                        + "{\"id\":7,\"role\":\"home\",\"x\":1,\"y\":0,\"observed\":true},");
        assertRejected("duplicate (frame, track_id)",
                clip(SOURCE, "\"left\"", segments(), duplicate, 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsUnknownRole() {
        String coach = frames(6).replace("\"role\":\"referee\"", "\"role\":\"coach\"");
        assertRejected("must be one of home, away, referee, ball, unknown",
                clip(SOURCE, "\"left\"", segments(), coach, 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsSegmentOutsideClip() {
        assertRejected("bounds must satisfy 0 <= start <= end < nFrames",
                clip(SOURCE, "\"left\"",
                        "[{\"startFrame\":0,\"endFrame\":6,\"usable\":true,\"reason\":null}]",
                        frames(6), 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsBadSegmentReason() {
        assertRejected("reason must be shot, mapping or null",
                clip(SOURCE, "\"left\"",
                        "[{\"startFrame\":0,\"endFrame\":5,\"usable\":false,\"reason\":\"weather\"}]",
                        frames(6), 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsUnorderedFrames() {
        String swapped = "[" + frameBody(1) + "," + frameBody(0) + "," + frameBody(2) + ","
                + frameBody(3) + "," + frameBody(4) + "," + frameBody(5) + "]";
        assertRejected("frames must be ordered by frame",
                clip(SOURCE, "\"left\"", segments(), swapped, 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsNonNumericCoordinate() {
        String broken = frames(6).replace("\"x\":-5.0", "\"x\":\"left\"");
        assertRejected("x must be a number",
                clip(SOURCE, "\"left\"", segments(), broken, 6, 1, "#E63946", 105.0, ""));
    }

    @Test
    public void rejectsEmptyClipAndEmptyInput() {
        assertRejected("the clip has no frames",
                clip(SOURCE, "\"left\"", segments(), "[]", 6, 1, "#E63946", 105.0, ""));
        assertRejected("clip JSON is empty", "");
    }

    private static void assertRejected(String message, String json) {
        PitchReplayClip.ClipFormatException error = assertThrows(
                PitchReplayClip.ClipFormatException.class, () -> PitchReplayClip.parse(json));
        assertTrue(error.getMessage(), error.getMessage().contains(message));
    }

    // --------------------------------------------------------------- fixtures --

    private static String validClip() {
        return clip(SOURCE, "\"left\"", segments(), frames(6), 6, 1, "#E63946", 105.0, "");
    }

    private static String segments() {
        return "[{\"startFrame\":0,\"endFrame\":2,\"usable\":true,\"reason\":null},"
                + "{\"startFrame\":3,\"endFrame\":5,\"usable\":false,\"reason\":\"shot\"}]";
    }

    private static String frames(int count) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < count; i++) {
            if (i > 0) json.append(',');
            json.append(frameBody(i));
        }
        return json.append(']').toString();
    }

    private static String frameBody(int index) {
        boolean homeObserved = index != 1;
        double confidence = homeObserved ? 0.9 : 0.3;
        String time = String.format(java.util.Locale.ROOT, "%.2f", index * 0.04);
        return "{\"frame\":" + index + ",\"t\":" + time + ",\"tracks\":["
                + "{\"id\":7,\"role\":\"home\",\"x\":-5.0,\"y\":0.0,\"observed\":"
                + homeObserved + ",\"confidence\":" + confidence + "},"
                + "{\"id\":9,\"role\":\"away\",\"x\":5.0,\"y\":0.0,\"observed\":true,"
                + "\"confidence\":0.8},"
                + "{\"id\":1,\"role\":\"ball\",\"x\":-4.5,\"y\":0.0,\"observed\":true,"
                + "\"confidence\":0.7},"
                + "{\"id\":12,\"role\":\"referee\",\"x\":0.0,\"y\":0.0,\"observed\":true,"
                + "\"confidence\":0.5}]}";
    }

    private static String clip(String source, String homeAttacksJson, String segmentsJson,
                              String framesJson, int nFrames, int version, String homeColour,
                              double pitchLength, String extra) {
        return "{"
                + "\"contract\":\"" + PitchReplayClip.CONTRACT + "\","
                + "\"fromContract\":\"" + PitchReplayClip.FROM_CONTRACT + "\","
                + "\"formatVersion\":" + version + ","
                + "\"fps\":25.0,"
                + "\"nFrames\":" + nFrames + ","
                + "\"pitch\":{\"length\":" + pitchLength + ",\"width\":68.0},"
                + "\"homeAttacks\":" + homeAttacksJson + ","
                + "\"source\":\"" + source + "\","
                + "\"sourceVideo\":null,"
                + "\"home\":{\"name\":\"Home FC\",\"colour\":\"" + homeColour + "\"},"
                + "\"away\":{\"name\":\"Away FC\",\"colour\":\"#2A6FDB\"},"
                + "\"segments\":" + segmentsJson + ","
                + "\"frames\":" + framesJson
                + extra
                + "}";
    }
}
