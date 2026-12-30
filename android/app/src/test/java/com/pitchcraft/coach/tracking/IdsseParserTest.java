package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * IDSSE parser tests.
 *
 * The matchinformation fixture is the REAL file for J03WMX (1. FC Köln vs
 * FC Bayern München), fetched live from the HuggingFace mirror on 5 Dec
 * 2026. The events/positions fixtures are synthetic but built
 * field-for-field from the real J03WMX file heads fetched the same day
 * (kick-off event, first referee FrameSet frames).
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class IdsseParserTest {

    private String resource(String name) throws Exception {
        InputStream in = getClass().getClassLoader().getResourceAsStream("tracking/" + name);
        if (in == null) throw new IllegalStateException("missing test resource: " + name);
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append("\n");
        }
        return sb.toString();
    }

    private static final String EVENTS_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\" ?>"
            + "<PutDataRequest>"
            + "<Event MatchId=\"DFL-MAT-J03WMX\" X-Source-Position=\"52.50\" EventTime=\"2023-05-27T15:30:12.230+02:00\" Y-Source-Position=\"34.00\" EventId=\"18226500000006\" X-Position=\"52.50\" Y-Position=\"34.00\">"
            + " <KickOff TeamLeft=\"DFL-CLU-00000G\" TeamRight=\"DFL-CLU-000008\" GameSection=\"firstHalf\">"
            + "  <Play Player=\"DFL-OBJ-0027G6\" Team=\"DFL-CLU-00000G\" Evaluation=\"successfullyCompleted\">"
            + "   <Pass FreeKickLayup=\"false\"/>"
            + "  </Play>"
            + " </KickOff>"
            + "</Event>"
            + "<Event MatchId=\"DFL-MAT-J03WMX\" X-Source-Position=\"38.27\" EventTime=\"2023-05-27T15:30:15.059+02:00\" Y-Source-Position=\"33.80\" EventId=\"18226500000007\" X-Position=\"38.27\" Y-Position=\"33.80\">"
            + " <Play Player=\"DFL-OBJ-0027KL\" Team=\"DFL-CLU-00000G\" Evaluation=\"unsuccessful\" GameSection=\"firstHalf\">"
            + "  <Pass Direction=\"diagonalBall\"/>"
            + " </Play>"
            + "</Event>"
            + "</PutDataRequest>";

    private static final String POSITIONS_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\" ?>"
            + "<PutDataRequest>"
            + "<Positions EventTime=\"2023-05-27T13:30:12.600+00:00\">"
            + "<MetaData MatchId=\"DFL-MAT-J03WMX\" Type=\"pitch-size\">"
            + "<PitchSize X=\"105.00\" Y=\"68.00\" />"
            + "</MetaData>"
            + "<FrameSet GameSection=\"firstHalf\" MatchId=\"DFL-MAT-J03WMX\" TeamId=\"referee\" PersonId=\"DFL-OBJ-00011W\">"
            + "<Frame N=\"10000\" T=\"2023-05-27T13:30:12.600+00:00\" X=\"19.95\" Y=\"-34.45\" D=\"0.00\" S=\"0.00\" A=\"0.00\" M=\"1\"/>"
            + "<Frame N=\"10001\" T=\"2023-05-27T13:30:12.640+00:00\" X=\"19.92\" Y=\"-34.45\" D=\"3.40\" S=\"1.77\" A=\"1.48\" M=\"1\"/>"
            + "</FrameSet>"
            + "<FrameSet GameSection=\"firstHalf\" MatchId=\"DFL-MAT-J03WMX\" TeamId=\"DFL-CLU-000008\" PersonId=\"DFL-OBJ-0002DR\">"
            + "<Frame N=\"10000\" T=\"2023-05-27T13:30:12.600+00:00\" X=\"-50.00\" Y=\"0.00\" D=\"0.00\" S=\"0.00\" A=\"0.00\" M=\"1\"/>"
            + "<Frame N=\"10001\" T=\"2023-05-27T13:30:12.640+00:00\" X=\"-50.01\" Y=\"0.10\" D=\"0.00\" S=\"2.50\" A=\"0.00\" M=\"1\"/>"
            + "</FrameSet>"
            + "<FrameSet GameSection=\"firstHalf\" MatchId=\"DFL-MAT-J03WMX\" TeamId=\"BALL\" PersonId=\"DFL-OBJ-BALL\">"
            + "<Frame N=\"10000\" T=\"2023-05-27T13:30:12.600+00:00\" X=\"0.00\" Y=\"0.00\" D=\"0.00\" S=\"0.00\" A=\"0.00\" M=\"1\"/>"
            + "<Frame N=\"10001\" T=\"2023-05-27T13:30:12.640+00:00\" X=\"0.50\" Y=\"0.00\" D=\"0.00\" S=\"12.50\" A=\"0.00\" M=\"1\"/>"
            + "</FrameSet>"
            + "</Positions>"
            + "</PutDataRequest>";

    @Test
    public void realMatchinformationParses() throws Exception {
        String xml = resource("idsse-matchinformation-J03WMX.xml");
        IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(xml);
        assertEquals("DFL-MAT-J03WMX", meta.matchId);
        assertEquals("Bundesliga", meta.competition);
        assertEquals("34", meta.matchDay);
        assertEquals("2022/2023", meta.season);
        assertEquals("1. FC Köln", meta.homeTeamName);
        assertEquals("DFL-CLU-000008", meta.homeTeamId);
        assertEquals("FC Bayern München", meta.awayTeamName);
        assertEquals("DFL-CLU-00000G", meta.awayTeamId);
        assertEquals("1:2", meta.result);
        assertEquals(105.0, meta.pitch.lengthMeters, 0.0);
        assertEquals(68.0, meta.pitch.widthMeters, 0.0);
        assertTrue(!meta.playersByPersonId.isEmpty());
        TrackedPlayer sommer = meta.playersByPersonId.get("DFL-OBJ-0002DR");
        assertNotNull(sommer);
        assertEquals("Y. Sommer", sommer.displayName);
        assertEquals(27, sommer.shirtNumber.intValue());
        assertEquals(TeamSide.AWAY, sommer.team);
        assertEquals("TW", sommer.position);
        TrackedMatch tracked = meta.toTrackedMatch(
                new SnapshotInfo(
                        TrackingSource.IDSSE,
                        "Bundesliga 2022/23",
                        "2023-05-27",
                        "2026-12-05",
                        "CC BY 4.0",
                        "Data: DFL",
                        "https://huggingface.co/datasets/pysport/idsse-data"));
        assertEquals(1, tracked.scoreHome.intValue());
        assertEquals(2, tracked.scoreAway.intValue());
        assertEquals(25.0, tracked.fps, 0.0);
    }

    @Test
    public void realKickoffEventMapsToCentreAndSetsOrientation() throws Exception {
        String xml = resource("idsse-matchinformation-J03WMX.xml");
        IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(xml);
        IdsseParser.EventsResult result = IdsseParser.parseEvents(EVENTS_XML, meta);
        assertEquals(2, result.events.size());
        TrackingEvent kickoff = result.events.get(0);
        assertEquals("KickOff", kickoff.type);
        assertEquals("Pass", kickoff.subtype);
        // Real kick-off: (52.5, 34.0) -> canonical (0, 0).
        assertEquals(0.0, kickoff.start.x, 1e-9);
        assertEquals(0.0, kickoff.start.y, 1e-9);
        assertEquals(0.0, kickoff.end.x, 1e-9);
        assertEquals(TeamSide.AWAY, kickoff.team);
        // TeamLeft in the real kick-off is Bayern (away) -> away attacks +x
        // in period 1, so home attacks -x.
        assertEquals(AttackDirection.MINUS_X, result.homeAttacksPeriod1);
        TrackingEvent second = result.events.get(1);
        assertEquals("Play", second.type);
        assertEquals("Pass", second.subtype);
        assertEquals((38.27 - 52.5), second.start.x, 1e-9);
        assertEquals((33.80 - 34.0), second.start.y, 1e-9);
        assertEquals(1, second.period);
        // 2.829 s after kick-off.
        assertEquals(2.829, second.timeSeconds, 0.001);
    }

    @Test
    public void positionsStreamParsesWindowedAndSkipsReferees() throws Exception {
        String xml = resource("idsse-matchinformation-J03WMX.xml");
        IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(xml);
        ByteArrayInputStream input = new ByteArrayInputStream(POSITIONS_XML.getBytes(StandardCharsets.UTF_8));
        IdsseParser.PositionsResult result = IdsseParser.parsePositions(input, meta, 10000L, 10001L);
        assertEquals(2, result.frames.size());
        assertEquals(false, result.truncated);
        TrackingFrame first = result.frames.get(0);
        assertEquals(10000L, first.frameIndex);
        assertEquals(1, first.period);
        assertEquals(0.0, first.timeSeconds, 1e-9);
        // Referee FrameSet skipped: only the player + ball present.
        assertEquals(1, first.players.size());
        assertTrue(first.players.containsKey("DFL-OBJ-0002DR"));
        TrackedObject ball = first.ball;
        assertNotNull(ball);
        assertEquals(0.0, ball.point.x, 1e-9);
        assertEquals(0.0, ball.point.y, 1e-9);
        // Second frame: 40 ms later at 25 fps.
        assertEquals(0.04, result.frames.get(1).timeSeconds, 1e-9);
        Double speed = result.frames.get(1).players.get("DFL-OBJ-0002DR").speedMps;
        assertEquals(2.5, speed == null ? 0.0 : speed, 1e-9);
    }

    @Test
    public void positionsWindowExcludesOutOfWindowFrames() throws Exception {
        String xml = resource("idsse-matchinformation-J03WMX.xml");
        IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(xml);
        ByteArrayInputStream input = new ByteArrayInputStream(POSITIONS_XML.getBytes(StandardCharsets.UTF_8));
        IdsseParser.PositionsResult result = IdsseParser.parsePositions(input, meta, 10001L, 10001L);
        assertEquals(1, result.frames.size());
        assertEquals(10001L, result.frames.get(0).frameIndex);
    }

    @Test
    public void eventTimeParsing() {
        assertEquals(1685194212230L, IdsseParser.parseEventTime("2023-05-27T15:30:12.230+02:00").longValue());
        assertEquals(null, IdsseParser.parseEventTime("not-a-date"));
        assertEquals(null, IdsseParser.parseEventTime(null));
    }
}
