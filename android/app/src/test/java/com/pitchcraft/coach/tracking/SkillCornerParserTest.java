package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * SkillCorner parser tests.
 *
 * Fixtures are REAL excerpts fetched live from SkillCorner/opendata on
 * 5 Dec 2026 (match 2017461, Melbourne Victory vs Auckland FC):
 * - `skillcorner-sample-frames.jsonl`: frames 2717-2723 (7 populated frames)
 * - `skillcorner-dynamic-events-head.csv`: header + 6 real rows
 * - `skillcorner-phases-head.csv`: header + 1 real row
 * The match.json fixture is synthetic but built field-for-field from the
 * real 2017461 match.json fetched the same day (only the player list is
 * shortened to two players).
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkillCornerParserTest {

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

    private static final String MATCH_JSON = "{"
            + "\"id\": 2017461,"
            + "\"home_team_score\": 0,"
            + "\"away_team_score\": 1,"
            + "\"date_time\": \"2025-05-17T09:35:00Z\","
            + "\"home_team\": {\"id\": 868, \"name\": \"Melbourne Victory Football Club\", \"short_name\": \"Melbourne V FC\", \"acronym\": \"MEL\"},"
            + "\"away_team\": {\"id\": 4177, \"name\": \"Auckland FC\", \"short_name\": \"Auckland FC\", \"acronym\": \"AUC\"},"
            + "\"home_team_side\": [\"left_to_right\", \"right_to_left\"],"
            + "\"pitch_length\": 105,"
            + "\"pitch_width\": 68,"
            + "\"ball\": {\"trackable_object\": 55},"
            + "\"match_periods\": ["
            + "{\"period\": 1, \"name\": \"period_1\", \"start_frame\": 2510, \"end_frame\": 30210},"
            + "{\"period\": 2, \"name\": \"period_2\", \"start_frame\": 39670, \"end_frame\": 70420}"
            + "],"
            + "\"players\": ["
            + "{\"team_player_id\": 1564070, \"team_id\": 868, \"id\": 795521, \"first_name\": \"Alexander\","
            + " \"last_name\": \"Badolato\", \"short_name\": \"A. Badolato\", \"number\": 23,"
            + " \"trackable_object\": 797084, \"start_time\": \"01:23:12\","
            + " \"player_role\": {\"id\": 13, \"position_group\": \"Wide Attacker\", \"name\": \"Right Winger\", \"acronym\": \"RW\"}},"
            + "{\"team_player_id\": 1, \"team_id\": 4177, \"id\": 2, \"first_name\": \"Daniel\","
            + " \"last_name\": \"Arzani\", \"short_name\": \"D. Arzani\", \"number\": 17,"
            + " \"trackable_object\": 11885, \"start_time\": \"00:00:00\","
            + " \"player_role\": {\"id\": 17, \"position_group\": \"Wide Attacker\", \"name\": \"Right Winger\", \"acronym\": \"RW\"}}"
            + "]"
            + "}";

    @Test
    public void matchJsonParsesWithReal2017461Shape() {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        assertEquals("2017461", meta.matchId);
        assertEquals("868", meta.homeTeamId);
        assertEquals("Melbourne V FC", meta.homeShortName);
        assertEquals("4177", meta.awayTeamId);
        assertEquals(0, meta.scoreHome.intValue());
        assertEquals(1, meta.scoreAway.intValue());
        assertEquals(105.0, meta.pitchLength, 0.0);
        assertEquals(68.0, meta.pitchWidth, 0.0);
        assertEquals(Arrays.asList("left_to_right", "right_to_left"), meta.homeTeamSide);
        assertEquals(AttackDirection.PLUS_X, meta.homeAttacksPeriod1());
        assertEquals(new PeriodRange(2510L, 30210L), meta.periods.get(1));
        assertEquals(new PeriodRange(39670L, 70420L), meta.periods.get(2));
        assertEquals("55", meta.ballTrackableId);
        assertEquals(2, meta.playersByTrackableId.size());
        TrackedPlayer badolato = meta.playersByTrackableId.get("797084");
        assertNotNull(badolato);
        assertEquals(TeamSide.HOME, badolato.team);
        assertEquals(23, badolato.shirtNumber.intValue());
        assertEquals("RW", badolato.position);
    }

    @Test
    public void realSampleFramesParseTo7FramesWith22Players() throws Exception {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String text = resource("skillcorner-sample-frames.jsonl");
        List<TrackingFrame> frames = SkillCornerParser.parseTrackingLines(
                Arrays.asList(text.split("\n", -1)), meta);
        assertEquals(7, frames.size());
        assertEquals(2717L, frames.get(0).frameIndex);
        assertEquals(2723L, frames.get(6).frameIndex);
        assertEquals(1, frames.get(0).period);
        // Frame 2717 timestamp "00:00:20.70" -> 20.7 s.
        assertEquals(20.7, frames.get(0).timeSeconds, 0.001);
        assertEquals(22, frames.get(0).players.size());
        // Ball from the real frame: x 56.18, y 27.12 (just beyond the +x line).
        TrackedObject ball = frames.get(0).ball;
        assertNotNull(ball);
        assertEquals(56.18, ball.point.x, 1e-9);
        assertEquals(27.12, ball.point.y, 1e-9);
        // Player 51678 at (-27.8, 1.92) in the real frame.
        TrackedObject player = frames.get(0).players.get("51678");
        assertNotNull(player);
        assertEquals(-27.8, player.point.x, 1e-9);
        assertEquals(1.92, player.point.y, 1e-9);
    }

    @Test
    public void placeholderFramesAreSkipped() {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String placeholder = "{\"frame\": 0, \"timestamp\": null, \"period\": null, \"ball_data\": {\"x\": null, \"y\": null, \"z\": null, \"is_detected\": null}, \"possession\": {\"player_id\": null, \"group\": null}, \"player_data\": []}";
        assertNull(SkillCornerParser.parseTrackingLine(placeholder, meta));
        assertNull(SkillCornerParser.parseTrackingLine("not json", meta));
        assertNull(SkillCornerParser.parseTrackingLine("", meta));
    }

    @Test
    public void windowedParseKeepsOnlyInWindowFrames() throws Exception {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String text = resource("skillcorner-sample-frames.jsonl");
        List<TrackingFrame> frames = SkillCornerParser.parseTrackingLines(
                Arrays.asList(text.split("\n", -1)), meta, 2719L, 2721L);
        assertEquals(3, frames.size());
        assertEquals(2719L, frames.get(0).frameIndex);
        assertEquals(2721L, frames.get(2).frameIndex);
    }

    @Test
    public void chunkParseHandlesPartialFirstAndLastLines() throws Exception {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String text = resource("skillcorner-sample-frames.jsonl");
        List<String> lines = new java.util.ArrayList<>();
        for (String raw : text.split("\n", -1)) {
            if (!raw.trim().isEmpty()) lines.add(raw);
        }
        // Simulate a Range fetch cut mid-line: first chunk ends mid-line 3.
        int cut = lines.get(2).length() / 2;
        String chunk1 = String.join("\n", lines.subList(0, 2)) + "\n" + lines.get(2).substring(0, cut);
        String chunk2 = lines.get(2).substring(cut) + "\n"
                + String.join("\n", lines.subList(3, lines.size())) + "\n";
        SkillCornerParser.ChunkResult result1 = SkillCornerParser.parseTrackingChunk(chunk1, meta);
        assertEquals(2, result1.frames.size());
        assertTrue(!result1.trailingPartial.isEmpty());
        SkillCornerParser.ChunkResult result2 = SkillCornerParser.parseTrackingChunk(
                chunk2, meta, result1.trailingPartial);
        assertEquals(5, result2.frames.size());
        assertEquals(2717L, result1.frames.get(0).frameIndex);
        assertEquals(2723L, result2.frames.get(result2.frames.size() - 1).frameIndex);
    }

    @Test
    public void timestampParsing() {
        assertEquals(20.7, SkillCornerParser.parseTimestamp("00:00:20.70"), 1e-9);
        assertEquals(3723.0, SkillCornerParser.parseTimestamp("01:02:03.00"), 1e-9);
        // Dynamic-events / phases use MM:SS.cs, not HH:MM:SS.cs.
        assertEquals(0.1, SkillCornerParser.parseTimestamp("00:00.1"), 1e-9);
        assertEquals(89.0, SkillCornerParser.parseTimestamp("01:29.0"), 1e-9);
        assertEquals(0.0, SkillCornerParser.parseTimestamp(null), 0.0);
        assertEquals(0.0, SkillCornerParser.parseTimestamp("garbage"), 0.0);
    }

    @Test
    public void realDynamicEventsParseInclOffBallRun() throws Exception {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String csv = resource("skillcorner-dynamic-events-head.csv");
        List<TrackingEvent> events = SkillCornerParser.parseDynamicEventsCsv(csv, meta);
        assertEquals(6, events.size());
        TrackingEvent first = events.get(0);
        assertEquals("8_0", first.id);
        assertEquals("player_possession", first.type);
        assertEquals(1, first.period);
        assertEquals(0.1, first.timeSeconds, 1e-9);
        assertEquals("11885", first.playerId);
        assertEquals("D. Arzani", first.playerName);
        // Real coords: x_start 0.54, y_start 0.61 (centre-origin metres).
        assertEquals(0.54, first.start.x, 1e-9);
        assertEquals(0.61, first.start.y, 1e-9);
        assertEquals(2511L, first.frameStart.longValue());

        List<OffBallRun> runs = SkillCornerParser.parseOffBallRuns(csv, meta);
        assertEquals(1, runs.size());
        OffBallRun run = runs.get(0);
        assertEquals("run_ahead_of_the_ball", run.subtype);
        assertEquals("11117", run.playerId);
        assertEquals("Z. Machach", run.playerName);
        assertEquals(4.14, run.start.x, 1e-9);
        assertEquals(17.23, run.start.y, 1e-9);
        assertEquals(12.95, run.end.x, 1e-9);
        assertEquals(18.09, run.end.y, 1e-9);
        assertEquals(2523L, run.frameStart);
        assertEquals(2539L, run.frameEnd);
    }

    @Test
    public void realPhasesRowParses() throws Exception {
        SkillCornerParser.MatchMeta meta = SkillCornerParser.parseMatchJson(MATCH_JSON);
        String csv = resource("skillcorner-phases-head.csv");
        List<PhaseOfPlay> phases = SkillCornerParser.parsePhasesCsv(csv, meta);
        assertEquals(1, phases.size());
        PhaseOfPlay phase = phases.get(0);
        assertEquals(0L, phase.index);
        assertEquals(2511L, phase.frameStart);
        assertEquals(2539L, phase.frameEnd);
        assertEquals("create", phase.inPossessionType);
        assertEquals("medium_block", phase.outOfPossessionType);
        assertEquals(TeamSide.HOME, phase.teamInPossession);
        assertEquals(40.59, phase.inPossessionWidthStart == null ? 0.0 : phase.inPossessionWidthStart, 1e-9);
        assertEquals(42.74, phase.inPossessionLengthStart == null ? 0.0 : phase.inPossessionLengthStart, 1e-9);
    }

    @Test
    public void csvSplitterHonoursQuotes() {
        List<String> fields = SkillCornerParser.splitCsvLine("a,\"b,c\",\"d\"\"e\",f");
        assertEquals(Arrays.asList("a", "b,c", "d\"e", "f"), fields);
    }
}
