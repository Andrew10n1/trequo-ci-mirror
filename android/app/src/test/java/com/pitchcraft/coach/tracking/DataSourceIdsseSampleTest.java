package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.List;

import org.junit.Test;

/**
 * Checks the bundled IDSSE teaching samples (seven matches, one 10-second window each).
 * Expected values are read from the figshare source files, not invented: each sample keeps
 * those lines verbatim. The "first player" values are the first player listed for that match.
 */
public class DataSourceIdsseSampleTest {

    private static final String DIR = "src/main/assets/tracking/idsse/";

    /** match id, ball X and Y at the first frame, first player id, that player's X and Y. */
    private static final String[][] KNOWN = {
        {"DFL-MAT-J03WMX", "-13.61", "-11.01", "DFL-OBJ-0002DR", "-38.94", "-1.23"},
        {"DFL-MAT-J03WN1", "53.57", "-17.41", "DFL-OBJ-0001I0", "50.24", "-2.01"},
        {"DFL-MAT-J03WOH", "43.28", "32.74", "DFL-OBJ-00003X", "46.98", "3.82"},
        {"DFL-MAT-J03WOY", "34.08", "19.43", "DFL-OBJ-002FZB", "-31.49", "1.42"},
        {"DFL-MAT-J03WPY", "9.19", "5.36", "DFL-OBJ-0000NZ", "14.07", "25.66"},
        {"DFL-MAT-J03WQQ", "-51.60", "-34.11", "DFL-OBJ-00008K", "-46.41", "-5.95"},
        {"DFL-MAT-J03WR9", "33.87", "9.89", "DFL-OBJ-0025YM", "20.78", "8.76"},
    };

    private static InputStream open(String path) throws Exception {
        InputStream in = new FileInputStream(new File(path));
        assertNotNull("missing sample file: " + path, in);
        return in;
    }

    private static String text(String path) throws Exception {
        return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
    }

    private static String sha256(String path) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(new File(path).toPath()));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private static String positionsPath(String matchId) {
        long[] w = IdsseTeachingSample.window(matchId);
        return DIR + matchId + "-positions-frames-" + w[0] + "-" + w[1] + ".xml";
    }

    @Test
    public void allSevenMatchesAreSampled() {
        assertEquals(7, IdsseTeachingSample.matchIds().size());
        for (String[] row : KNOWN) {
            assertTrue(IdsseTeachingSample.matchIds().contains(row[0]));
        }
    }

    @Test
    public void matchInformationMatchesSource() throws Exception {
        try (InputStream mi = open(DIR + "DFL-MAT-J03WMX-matchinformation.xml");
             InputStream pos = open(positionsPath("DFL-MAT-J03WMX"))) {
            IdsseTeachingSample.Loaded loaded = IdsseTeachingSample.load("DFL-MAT-J03WMX", mi, pos);
            // From the source matchinformation file.
            assertEquals("1. FC Köln", loaded.meta.homeTeamName);
            assertEquals("FC Bayern München", loaded.meta.awayTeamName);
            assertEquals("1:2", loaded.meta.result);
            assertEquals("2023-05-27T13:30:12.220+00:00", loaded.meta.kickoffIso);
        }
    }

    @Test
    public void everyWindowHasTheExpectedFramesAndKnownValues() throws Exception {
        for (String[] row : KNOWN) {
            String matchId = row[0];
            long[] w = IdsseTeachingSample.window(matchId);
            List<TrackingFrame> frames;
            try (InputStream mi = open(DIR + matchId + "-matchinformation.xml");
                 InputStream pos = open(positionsPath(matchId))) {
                frames = IdsseTeachingSample.load(matchId, mi, pos).frames;
            }
            // 250 frames (10 s) per object; 22 players and the ball are listed, referees are skipped.
            assertEquals(matchId, 250, frames.size());
            assertEquals(matchId, w[0], frames.get(0).frameIndex);
            assertEquals(matchId, w[1], frames.get(249).frameIndex);

            TrackingFrame first = frames.get(0);
            assertEquals(matchId, 22, first.players.size());
            assertEquals(matchId, Double.parseDouble(row[1]), first.ball.point.x, 1e-9);
            assertEquals(matchId, Double.parseDouble(row[2]), first.ball.point.y, 1e-9);
            assertEquals(matchId, Double.parseDouble(row[4]), first.players.get(row[3]).point.x, 1e-9);
            assertEquals(matchId, Double.parseDouble(row[5]), first.players.get(row[3]).point.y, 1e-9);
        }
    }

    @Test
    public void attributionAndLicenceTravelWithEverySample() throws Exception {
        String attribution = IdsseTeachingSample.ATTRIBUTION;
        assertTrue(attribution.contains("DFL"));
        assertTrue(attribution.contains("Bassek et al. (2025)"));
        assertTrue(attribution.contains(IdsseTeachingSample.LICENCE));
        assertTrue(text(DIR + "teaching-examples.json").contains(attribution));

        for (String[] row : KNOWN) {
            String matchId = row[0];
            String sidecar = text(DIR + matchId + ".sidecar.json");
            assertTrue(matchId, sidecar.contains(attribution));
            assertTrue(matchId, sidecar.contains("\"licence\": \"" + IdsseTeachingSample.LICENCE + "\""));
            assertTrue(matchId, sidecar.contains("\"match_id\": \"" + matchId + "\""));
        }
    }

    @Test
    public void sidecarHashesMatchTheBundledFiles() throws Exception {
        for (String[] row : KNOWN) {
            String matchId = row[0];
            String sidecar = text(DIR + matchId + ".sidecar.json");
            assertTrue(matchId, sidecar.contains(sha256(DIR + matchId + "-matchinformation.xml")));
            assertTrue(matchId, sidecar.contains(sha256(positionsPath(matchId))));
        }
    }

    @Test
    public void teachingExamplesListEveryMatch() throws Exception {
        String examples = text(DIR + "teaching-examples.json");
        for (String[] row : KNOWN) {
            assertTrue(row[0], examples.contains("\"match_id\": \"" + row[0] + "\""));
        }
    }
}
