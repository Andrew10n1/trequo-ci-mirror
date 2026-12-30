package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Partial #3 (23 Dec 2026): SkillCorner Open Data import UI route —
 * counted validation refusals, provenance/licence label, stride
 * thinning to the clip cap, and the ResourceHub row wired (not
 * not-wired). Fixtures are synthetic but field-for-field in the real
 * v3 shapes SkillCornerParserTest verified against match 2017461.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkillCornerImportTest {

    private static final String MATCH_JSON = "{"
            + "\"id\": 2017461,"
            + "\"home_team_score\": 0,\"away_team_score\": 1,"
            + "\"date_time\": \"2025-05-17T09:35:00Z\","
            + "\"home_team\": {\"id\": 868, \"name\": \"Melbourne Victory\","
            + " \"short_name\": \"Melbourne V FC\"},"
            + "\"away_team\": {\"id\": 4177, \"name\": \"Auckland FC\","
            + " \"short_name\": \"Auckland FC\"},"
            + "\"home_team_side\": [\"left_to_right\", \"right_to_left\"],"
            + "\"pitch_length\": 105,\"pitch_width\": 68,"
            + "\"ball\": {\"trackable_object\": 55},"
            + "\"match_periods\": [{\"period\": 1, \"start_frame\": 2510,"
            + " \"end_frame\": 30210}],"
            + "\"players\": ["
            + "{\"team_id\": 868, \"short_name\": \"A. Badolato\","
            + " \"number\": 23, \"trackable_object\": 101,"
            + " \"start_time\": \"00:00:00\"},"
            + "{\"team_id\": 868, \"short_name\": \"Home Two\","
            + " \"number\": 4, \"trackable_object\": 102,"
            + " \"start_time\": \"00:00:00\"},"
            + "{\"team_id\": 4177, \"short_name\": \"D. Arzani\","
            + " \"number\": 17, \"trackable_object\": 201,"
            + " \"start_time\": \"00:00:00\"},"
            + "{\"team_id\": 4177, \"short_name\": \"Away Two\","
            + " \"number\": 5, \"trackable_object\": 202,"
            + " \"start_time\": \"00:00:00\"}"
            + "]}";

    private static String frame(long index, double tSeconds, double ballX) {
        int cs = (int) Math.round(tSeconds * 100.0);
        String ts = String.format(Locale.ROOT, "%02d:%02d:%02d.%02d",
                cs / 360000, (cs / 6000) % 60, (cs / 100) % 60, cs % 100);
        return "{\"frame\": " + index + ", \"timestamp\": \"" + ts + "\","
                + " \"period\": 1,"
                + " \"ball_data\": {\"x\": " + ballX + ", \"y\": 1.0,"
                + " \"is_detected\": true},"
                + " \"possession\": {\"player_id\": 101, \"group\": \"home\"},"
                + " \"player_data\": ["
                + "{\"player_id\": 101, \"x\": -10.0, \"y\": 2.0,"
                + " \"is_detected\": true},"
                + "{\"player_id\": 102, \"x\": -20.0, \"y\": -5.0,"
                + " \"is_detected\": false},"
                + "{\"player_id\": 201, \"x\": 12.0, \"y\": 3.0,"
                + " \"is_detected\": true},"
                + "{\"player_id\": 202, \"x\": 25.0, \"y\": -8.0,"
                + " \"is_detected\": true}]}";
    }

    private static List<String> threeFrames() {
        return Arrays.asList(
                "{\"frame\": 0, \"timestamp\": null, \"period\": null,"
                        + " \"ball_data\": {\"x\": null, \"y\": null},"
                        + " \"player_data\": []}",
                frame(2510, 0.0, 0.0),
                frame(2511, 0.1, 56.18), // ball beyond the line: clamped
                "not json",
                frame(2512, 0.2, 1.0));
    }

    private static final String DYNAMIC_CSV =
            "event_id,event_type,event_subtype,period,time_start,time_end,"
            + "frame_start,frame_end,team_shortname,player_id,player_name,"
            + "x_start,y_start,x_end,y_end\n"
            + "8_0,player_possession,,1,00:00.1,00:01.0,2511,2520,"
            + "Auckland FC,201,D. Arzani,0.54,0.61,2.0,1.0\n"
            + "9_0,off_ball_run,run_ahead_of_the_ball,1,00:01.3,00:02.9,"
            + "2523,2539,Melbourne V FC,101,A. Badolato,4.14,17.23,"
            + "12.95,18.09\n";

    private static final String PHASES_CSV =
            "index,period,frame_start,frame_end,time_start,time_end,"
            + "team_in_possession_shortname,team_in_possession_phase_type,"
            + "team_out_of_possession_phase_type,"
            + "team_in_possession_width_start,"
            + "team_in_possession_length_start,"
            + "team_out_of_possession_width_start,"
            + "team_out_of_possession_length_start\n"
            + "0,1,2511,2539,00:00.1,00:02.9,Melbourne V FC,create,"
            + "medium_block,40.59,42.74,30.0,35.0\n";

    @Test
    public void happyPathImportsWithCountsLicenceAndReplayEntry() {
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON,
                        threeFrames(), DYNAMIC_CSV, PHASES_CSV, false);
        assertTrue(r.reason, r.imported);
        assertEquals(3, r.frames);
        assertEquals(3, r.sourceFrames);
        assertEquals(1, r.placeholderLines);
        assertEquals(1, r.malformedLines);
        assertEquals(1, r.clampedPoints);
        assertEquals(0, r.unknownPlayerRows);
        assertEquals(2, r.dynamicEvents);
        assertEquals(1, r.offBallRuns);
        assertEquals(1, r.phases);
        assertEquals(1, r.stride);
        assertLabel(r.reading, "Melbourne Victory v Auckland FC 0-1");
        assertLabel(r.reading, "MIT licence");
        assertLabel(r.reading, "Credit SkillCorner");
        assertLabel(r.reading, "Study > tracking clip");
        assertLabel(r.clipJson, "SkillCorner Open Data");
        assertEquals(MatchCapability.State.ON_DEVICE,
                r.capability.state(MatchCapability.Capability.TRACKING));
        // Events counted, not stored: combined stays unclaimed.
        assertEquals(MatchCapability.State.UNAVAILABLE,
                r.capability.state(MatchCapability.Capability.COMBINED));
    }

    @Test
    public void trackingOnlyImportStatesCombinedWithheld() {
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON,
                        threeFrames(), null, null, true);
        assertTrue(r.reason, r.imported);
        assertLabel(r.reading, "Importiert:");
        assertLabel(r.reading, "MIT");
        assertLabel(r.reading, "kombinierte Analyse nicht");
    }

    @Test
    public void wrongMatchFileRefusedCounted() {
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner("{\"hello\": 1}",
                        threeFrames(), null, null, false);
        assertFalse(r.imported);
        assertTrue(r.clipJson.isEmpty());
        assertLabel(r.reason, "0 players");
        assertLabel(r.reason, "_match.json");
    }

    @Test
    public void placeholderOnlyTrackingRefusedCounted() {
        List<String> lines = Arrays.asList(
                "{\"frame\": 0, \"timestamp\": null, \"period\": null,"
                        + " \"player_data\": []}",
                "{\"frame\": 1, \"timestamp\": null, \"period\": null,"
                        + " \"player_data\": []}",
                "garbage");
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON, lines,
                        null, null, false);
        assertFalse(r.imported);
        assertLabel(r.reason, "Only 0 valid");
        assertLabel(r.reason, "3 lines");
        assertLabel(r.reason, "2 pre-match placeholder");
        assertLabel(r.reason, "1 unreadable");
    }

    @Test
    public void mismatchedTrackingRefusedCounted() {
        List<String> lines = Arrays.asList(
                frame(2510, 0.0, 0.0).replace("101", "901")
                        .replace("102", "902"),
                frame(2511, 0.1, 0.0).replace("101", "901")
                        .replace("102", "902"));
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON, lines,
                        null, null, false);
        assertFalse(r.imported);
        assertLabel(r.reason, r.reason, "0 home");
        assertLabel(r.reason, "unknown player id");
        assertLabel(r.reason, "same match folder");
    }

    @Test
    public void wrongOptionalFileRefusedCountedNotDropped() {
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON,
                        threeFrames(), "a,b,c\n1,2,3\n", null, false);
        assertFalse(r.imported);
        assertLabel(r.reason, "_dynamic_events.csv");
        assertLabel(r.reason, "1 data row");
        assertLabel(r.reason, "cancel that step to skip");
    }

    @Test
    public void outOfOrderFramesDroppedCounted() {
        List<String> lines = Arrays.asList(
                frame(2510, 0.0, 0.0),
                frame(2510, 0.1, 0.0), // duplicate frame number
                frame(2512, 0.2, 0.0),
                frame(2513, 0.3, 0.0));
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON, lines,
                        null, null, false);
        assertTrue(r.reason, r.imported);
        assertEquals(1, r.droppedFrames);
        assertEquals(3, r.frames);
        assertLabel(r.reading, "1 frames dropped");
    }

    @Test
    public void longMatchThinnedToClipCapWithStrideReported() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 20000; i++) {
            lines.add(frame(2510L + i, i * 0.1, 0.0));
        }
        UserImportRoutes.SkillCornerResult r =
                UserImportRoutes.importSkillCorner(MATCH_JSON, lines,
                        null, null, false);
        assertTrue(r.reason, r.imported);
        assertEquals(20000, r.sourceFrames);
        assertTrue("frames " + r.frames, r.frames <= 7500);
        assertTrue("stride " + r.stride, r.stride > 1);
        assertLabel(r.reading, "fps instead of 10");
    }

    @Test
    public void resourceHubAndRouteSayWiredWithLicence() {
        boolean hubWired = false;
        for (ResourceHub.Resource res : ResourceHub.all()) {
            if ("skillcorner".equals(res.sourceId)
                    && res.category == ResourceHub.Category.DATA) {
                assertEquals(ResourceHub.Wiring.WIRED, res.wiring);
                assertTrue(res.how.startsWith("Wired"));
                assertFalse(res.label().contains("Not wired"));
                assertLabel(res.label(), "MIT");
                hubWired = true;
            }
        }
        assertTrue(hubWired);
        boolean routeFound = false;
        boolean metricaStillThere = false;
        for (UserImportRoutes.Route route : ResourceHub.userFileRoutes()) {
            if ("skillcorner-user-files".equals(route.id)) {
                routeFound = true;
                assertTrue(route.userFilesOnly);
                assertLabel(route.label(), "MIT");
                assertLabel(route.label(), "Next:");
                assertLabel(route.nextStep, "tracking clip");
            }
            if ("metrica-user-files".equals(route.id)) {
                metricaStillThere = true;
            }
        }
        assertTrue(routeFound);
        assertTrue(metricaStillThere);
    }

    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
    private static void assertLabel(String message, String text, String needle) {
        org.junit.Assert.assertTrue(message + " missing: " + needle,
                text != null && text.contains(needle));
    }
}
