package com.pitchcraft.coach;

import static org.junit.Assert.*;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * Converter tests on real SoccerTrack detections: RF-DETR Small INT8 person boxes on 40 samples of clip 117093
 * (CC BY 4.0), before the pitch mask. The fixture's own source field says how it was produced.
 */
@RunWith(RobolectricTestRunner.class)
public class DetectionReplayTest {

    private static final String FIXTURE = "/tracking/soccertrack_dets_117093.json";

    private static JSONObject fixture() throws Exception {
        try (InputStream in = DetectionReplayTest.class.getResourceAsStream(FIXTURE)) {
            assertNotNull("fixture on the test classpath", in);
            return new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static PitchCornerCalibration calibration(JSONObject f) throws Exception {
        JSONArray c = f.getJSONArray("corners");
        double[] flat = new double[8];
        for (int i = 0; i < 4; i++) {
            flat[2 * i] = c.getJSONArray(i).getDouble(0);
            flat[2 * i + 1] = c.getJSONArray(i).getDouble(1);
        }
        PitchCornerCalibration p = PitchCornerCalibration.fromCorners(flat);
        assertNotNull(p);
        return p;
    }

    /** Runs the tracker over the fixture frames and returns the clip JSON. */
    private static String clipJson(JSONObject f, PitchCornerCalibration pitch, List<Integer> frameCounts) throws Exception {
        int w = f.getInt("frameW");
        int h = f.getInt("frameH");
        JSONArray frames = f.getJSONArray("frames");
        DetectionPipeline.State state = new DetectionPipeline.State();
        List<DetectionReplay.Frame> out = new ArrayList<>();
        for (int i = 0; i < frames.length(); i++) {
            JSONArray dets = frames.getJSONObject(i).getJSONArray("dets");
            List<DetectorPrePost.Det> list = new ArrayList<>();
            for (int k = 0; k < dets.length(); k++) {
                JSONArray d = dets.getJSONArray(k);
                double[] box = {d.getDouble(0), d.getDouble(1), d.getDouble(2), d.getDouble(3)};
                list.add(new DetectorPrePost.Det(box, d.getDouble(4)));
            }
            DetectionReplay.Frame fr = DetectionReplay.frame(state, i, list, pitch, w, h);
            out.add(fr);
            frameCounts.add(fr.tracks.size());
        }
        return DetectionReplay.toClipJson(out, pitch, w, h, 1.0);
    }

    @Test
    public void detectedClipParsesAndPlacesPlayersOnThePitch() throws Exception {
        JSONObject f = fixture();
        PitchCornerCalibration pitch = calibration(f);
        List<Integer> counts = new ArrayList<>();
        String json = clipJson(f, pitch, counts);

        PitchReplayClip.Clip clip = PitchReplayClip.parse(json); // throws on any format violation
        assertEquals(40, clip.nFrames);
        assertTrue(clip.frames.size() > 0 && clip.frames.size() <= 40);
        // Role "unknown" is validated but not placed on a team by the parser, so the parsed frames hold no
        // players here. The raw JSON below is where the tracks are checked.
        assertTrue(clip.frames.size() > 0);

        int total = 0;
        for (Integer c : counts) total += c;
        assertTrue("tracks were produced", total > 100);
    }

    @Test
    public void everyTrackIsOnThePitchAndUnassignedToATeam() throws Exception {
        JSONObject f = fixture();
        PitchCornerCalibration pitch = calibration(f);
        String json = clipJson(f, pitch, new ArrayList<>());
        JSONArray frames = new JSONObject(json).getJSONArray("frames");
        for (int i = 0; i < frames.length(); i++) {
            JSONArray tracks = frames.getJSONObject(i).getJSONArray("tracks");
            Set<Integer> ids = new HashSet<>();
            for (int k = 0; k < tracks.length(); k++) {
                JSONObject t = tracks.getJSONObject(k);
                assertEquals("unknown", t.getString("role"));
                assertTrue(t.getBoolean("observed"));
                double x = t.getDouble("x");
                double y = t.getDouble("y");
                assertTrue("x within pitch length: " + x, Math.abs(x) <= 52.5 + 1e-3);
                assertTrue("y within pitch width: " + y, Math.abs(y) <= 34.0 + 1e-3);
                assertTrue("unique id per frame", ids.add(t.getInt("id")));
            }
        }
    }

    @Test
    public void maskDropsDetectionsOffThePitch() throws Exception {
        JSONObject f = fixture();
        PitchCornerCalibration pitch = calibration(f);
        int w = f.getInt("frameW");
        int h = f.getInt("frameH");
        int detections = 0;
        int inside = 0;
        JSONArray frames = f.getJSONArray("frames");
        for (int i = 0; i < frames.length(); i++) {
            JSONArray dets = frames.getJSONObject(i).getJSONArray("dets");
            for (int k = 0; k < dets.length(); k++) {
                JSONArray d = dets.getJSONArray(k);
                detections++;
                double fx = ((d.getDouble(0) + d.getDouble(2)) / 2.0) / w;
                double fy = d.getDouble(3) / h;
                if (pitch.containsFramePoint(fx, fy)) inside++;
            }
        }
        assertEquals(865, detections);
        assertTrue("mask keeps some and drops some", inside > 0 && inside < detections);
    }

    @Test
    public void storedClipRoundTripsThroughTheStore() throws Exception {
        JSONObject f = fixture();
        String json = clipJson(f, calibration(f), new ArrayList<>());
        java.io.File dir = java.nio.file.Files.createTempDirectory("detected").toFile();
        DetectionReplay.store(dir, json);
        assertNotNull(DetectionReplay.loadStored(dir));
        assertNull(DetectionReplay.loadStored(java.nio.file.Files.createTempDirectory("empty").toFile()));
    }

    @Test
    public void rgbConversionAndCropKeepPixelOrder() {
        int[] argb = {0xFF102030, 0xFF405060, 0xFF708090, 0xFF0A0B0C};
        int[] rgb = DetectionFrames.toRgb(argb);
        assertArrayEquals(new int[] {0x10, 0x20, 0x30, 0x40, 0x50, 0x60, 0x70, 0x80, 0x90, 0x0A, 0x0B, 0x0C}, rgb);
        int[] c = DetectionFrames.crop(rgb, 2, 1, 1, 1, 1);
        assertArrayEquals(new int[] {0x0A, 0x0B, 0x0C}, c);
    }

    /** Runs the fixture through the tracker with its torso colours and returns the parsed clip JSON. */
    private static String clipJsonWithColours(JSONObject f, PitchCornerCalibration pitch) throws Exception {
        int w = f.getInt("frameW");
        int h = f.getInt("frameH");
        JSONArray frames = f.getJSONArray("frames");
        DetectionPipeline.State state = new DetectionPipeline.State();
        List<DetectionReplay.Frame> out = new ArrayList<>();
        for (int i = 0; i < frames.length(); i++) {
            JSONArray dets = frames.getJSONObject(i).getJSONArray("dets");
            List<DetectorPrePost.Det> list = new ArrayList<>();
            List<double[]> colours = new ArrayList<>();
            for (int k = 0; k < dets.length(); k++) {
                JSONArray d = dets.getJSONArray(k);
                double[] box = {d.getDouble(0), d.getDouble(1), d.getDouble(2), d.getDouble(3)};
                list.add(new DetectorPrePost.Det(box, d.getDouble(4)));
                JSONArray t = d.isNull(5) ? null : d.getJSONArray(5);
                colours.add(t == null ? null : new double[] {t.getDouble(0), t.getDouble(1), t.getDouble(2)});
            }
            out.add(DetectionReplay.frame(state, i, list, colours, pitch, w, h));
        }
        return DetectionReplay.toClipJson(out, pitch, w, h, 1.0);
    }

    @Test
    public void kitColoursGiveTwoTeamsAndFewReferees() throws Exception {
        JSONObject f = fixture();
        String json = clipJsonWithColours(f, calibration(f));
        JSONArray frames = new JSONObject(json).getJSONArray("frames");
        int home = 0, away = 0, referee = 0, unknown = 0;
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < frames.length(); i++) {
            JSONArray tracks = frames.getJSONObject(i).getJSONArray("tracks");
            for (int k = 0; k < tracks.length(); k++) {
                JSONObject t = tracks.getJSONObject(k);
                if (!seen.add(t.getInt("id"))) continue; // count each track once
                switch (t.getString("role")) {
                    case "home": home++; break;
                    case "away": away++; break;
                    case "referee": referee++; break;
                    default: unknown++;
                }
            }
        }
        assertTrue("home team found: " + home, home > 0);
        assertTrue("away team found: " + away, away > 0);
        assertTrue("referee/keeper outliers are the minority: " + referee, referee < home + away);
        assertTrue("tracks with a colour are labelled: " + unknown, unknown < home + away + referee);
    }

    @Test
    public void torsoColoursSplitIntoTwoSeparatedTeams() throws Exception {
        JSONObject f = fixture();
        List<double[]> colours = new ArrayList<>();
        JSONArray frames = f.getJSONArray("frames");
        for (int i = 0; i < frames.length(); i++) {
            JSONArray dets = frames.getJSONObject(i).getJSONArray("dets");
            for (int k = 0; k < dets.length(); k++) {
                JSONArray t = dets.getJSONArray(k).isNull(5) ? null : dets.getJSONArray(k).getJSONArray(5);
                colours.add(t == null ? null : new double[] {t.getDouble(0), t.getDouble(1), t.getDouble(2)});
            }
        }
        int[] labels = TeamColours.assign(colours);
        assertEquals(colours.size(), labels.length);
        int a = 0, b = 0;
        for (int l : labels) {
            if (l == TeamColours.TEAM_A) a++;
            if (l == TeamColours.TEAM_B) b++;
        }
        assertTrue("team A has players: " + a, a > 50);
        assertTrue("team B has players: " + b, b > 50);
        assertTrue("the two kit colours are well apart", TeamColours.centreGap(colours, labels) > 30);
        assertArrayEquals("assignment is deterministic", labels, TeamColours.assign(colours));
    }

    @Test
    public void torsoMeanReadsTheBandAndIgnoresTheRest() {
        // 8x8 frame: left half pure red, right half pure blue. Box covers the whole frame.
        int w = 8, h = 8;
        int[] rgb = new int[w * h * 3];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = (y * w + x) * 3;
            if (x < 4) rgb[i] = 255; else rgb[i + 2] = 255;
        }
        double[] red = TeamColours.torsoMean(rgb, w, h, new double[] {0, 0, 8, 8});
        assertNotNull(red);
        assertEquals(255.0 * (0.5), red[0], 1e-6); // band spans both halves: mean red is half of 255
        assertNull(TeamColours.torsoMean(rgb, w, h, new double[] {20, 20, 30, 30}));
    }

    @Test
    public void assignmentNeedsEnoughSamplesAndMarksTheOutlier() {
        List<double[]> colours = new ArrayList<>();
        for (int i = 0; i < 10; i++) colours.add(new double[] {200, 30, 30});
        for (int i = 0; i < 10; i++) colours.add(new double[] {30, 30, 200});
        colours.add(new double[] {30, 200, 30});
        colours.add(null);
        int[] labels = TeamColours.assign(colours);
        assertEquals(TeamColours.NONE, labels[labels.length - 1]);
        assertEquals(TeamColours.OUTLIER, labels[20]);
        // Which cluster is A or B depends on the start point; the two must differ.
        assertNotEquals(labels[0], labels[10]);
        assertTrue(labels[0] == TeamColours.TEAM_A || labels[0] == TeamColours.TEAM_B);
        assertTrue(labels[10] == TeamColours.TEAM_A || labels[10] == TeamColours.TEAM_B);
        int[] few = TeamColours.assign(colours.subList(0, 3));
        assertEquals(TeamColours.NONE, few[0]);
    }

    @Test
    public void swapExchangesHomeAndAwayOnly() throws Exception {
        String json = "{\"name\":\"home\",\"tracks\":[{\"role\":\"home\"},{\"role\":\"away\"},"
                + "{\"role\":\"referee\"},{\"role\":\"unknown\"}]}";
        String swapped = DetectionReplay.swapRoles(json);
        assertEquals("{\"name\":\"home\",\"tracks\":[{\"role\":\"away\"},{\"role\":\"home\"},"
                + "{\"role\":\"referee\"},{\"role\":\"unknown\"}]}", swapped);
        assertEquals(json, DetectionReplay.swapRoles(swapped));
    }

    @Test
    public void twelfthTrackInOneKitColourIsDemotedToUnknownNotAPlayer() {
        // 12 red + 11 blue in one frame: a team has 11 players, so the
        // least-supported red track (tie: highest id) loses its team claim
        // instead of the whole clip being refused by the import gate.
        List<DetectionReplay.Track> tracks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            tracks.add(new DetectionReplay.Track(i, new double[] {0, 0, 10, 20},
                    new double[] {200, 30, 30}));
        }
        for (int i = 0; i < 11; i++) {
            tracks.add(new DetectionReplay.Track(20 + i, new double[] {0, 0, 10, 20},
                    new double[] {30, 30, 200}));
        }
        java.util.Map<Integer, String> roles = DetectionReplay.roles(
                java.util.Collections.singletonList(new DetectionReplay.Frame(0, tracks)));
        long home = roles.values().stream().filter("home"::equals).count();
        long away = roles.values().stream().filter("away"::equals).count();
        assertEquals(11, Math.max(home, away));
        assertEquals(11, Math.min(home, away));
        assertFalse("demoted track has no team role", roles.containsKey(11));
    }

    @Test
    public void swapFlagChangesWhatTheReplayLoads() throws Exception {
        JSONObject f = fixture();
        String json = clipJsonWithColours(f, calibration(f));
        java.io.File dir = java.nio.file.Files.createTempDirectory("swap").toFile();
        DetectionReplay.store(dir, json);
        assertTrue(DetectionReplay.hasStored(dir));
        assertFalse(DetectionReplay.isSwapped(dir));
        DetectionReplay.toggleSwap(dir);
        assertTrue(DetectionReplay.isSwapped(dir));
        DetectionReplay.toggleSwap(dir);
        assertFalse(DetectionReplay.isSwapped(dir));
    }
}
