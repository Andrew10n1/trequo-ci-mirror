package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lane 6: export allowlist, YUV, playlist + telestration export/import. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane6CoachingExportsTest {

    @Test
    public void exportProviderAllowlistCoversGifMp4JsonButNothingElse() {
        assertEquals("image/png", ExportFiles.mimeFor("trequo-board-1.png"));
        // Regression: board GIF was written as .gif but provider served png only.
        assertEquals("image/gif", ExportFiles.mimeFor("trequo-board-1.gif"));
        assertEquals("video/mp4", ExportFiles.mimeFor("trequo-board-1.mp4"));
        assertEquals("application/json", ExportFiles.mimeFor("trequo-playlist-1.json"));
        assertNull(ExportFiles.mimeFor("trequo-board-1.apk"));
        assertNull(ExportFiles.mimeFor(".hidden.png"));
        assertNull(ExportFiles.mimeFor("../secret.png"));
        assertNull(ExportFiles.mimeFor("a/b.png"));
        assertNull(ExportFiles.mimeFor(null));
        assertEquals("trequo-board-42.mp4", ExportFiles.fileName("Trequo Board!", "mp4", 42));
    }

    @Test
    public void yuv420KnownColours() {
        // 2x2: white, black, red, green.
        int[] argb = {0xFFFFFFFF, 0xFF000000, 0xFFFF0000, 0xFF00FF00};
        Yuv420.Planes p = Yuv420.fromArgb(argb, 2, 2);
        assertEquals(235, p.y[0] & 0xFF); // white luma, limited range
        assertEquals(16, p.y[1] & 0xFF);  // black luma
        assertEquals(1, p.u.length);
        assertEquals(128, p.u[0] & 0xFF); // chroma sampled from white
        assertEquals(128, p.v[0] & 0xFF);
        boolean threw = false;
        try {
            Yuv420.fromArgb(new int[3], 3, 1);
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        assertTrue(threw);
    }

    private static ClipPlaylist.Clip clip(long start, long end, String label) {
        ClipPlaylist.Clip c = new ClipPlaylist.Clip();
        c.startMs = start;
        c.endMs = end;
        c.label = label;
        c.purpose = "Watch the trigger";
        c.kind = "press";
        c.minute = (int) (start / 60_000);
        return c;
    }

    @Test
    public void playlistJsonRoundTripsAndDetailedTextHasWindows() {
        List<ClipPlaylist.Clip> clips = Arrays.asList(
                clip(65_000, 79_000, "Press trap"), clip(600_000, 614_000, "Goal"));
        String json = PlaylistExport.toJsonString("Staff clips", clips);
        assertTrue(json, json.contains("trequo.playlist"));
        assertTrue(json.contains("No video included"));
        PlaylistExport.ImportResult in = PlaylistExport.parseImport(json);
        assertEquals("", in.error);
        assertEquals(2, in.clips.size());
        assertEquals("Press trap", in.clips.get(0).label);
        assertEquals(79_000, in.clips.get(0).endMs);

        String text = PlaylistExport.detailedText("Staff clips", clips, false);
        assertTrue(text.contains("1:05–1:19"));
        assertTrue(text.contains("10:00–10:14"));
        assertTrue(PlaylistExport.detailedText("x", clips, true).contains("kein Video"));
    }

    @Test
    public void playlistImportValidatesAndMergesWithoutOverwrite() {
        assertEquals("schema", PlaylistExport.parseImport(
                "{\"schema\":\"other/9\",\"clips\":[]}").error);
        assertEquals("not-json", PlaylistExport.parseImport("hello").error);
        PlaylistExport.ImportResult in = PlaylistExport.parseImport(
                "{\"clips\":[{\"start\":5000,\"end\":99999999,\"label\":\"Long\"},"
                        + "{\"start\":1,\"end\":2,\"label\":\"\"}]}");
        assertEquals(1, in.clips.size());
        assertEquals(1, in.skipped);
        assertEquals(5_000 + PlaylistExport.MAX_CLIP_MS, in.clips.get(0).endMs);

        List<ClipPlaylist.Clip> existing = new ArrayList<>(
                Arrays.asList(clip(65_000, 79_000, "Press trap")));
        int added = PlaylistExport.mergeInto(existing, Arrays.asList(
                clip(65_000, 80_000, "press trap"), // duplicate: dropped
                clip(10_000, 20_000, "Kickoff")));  // new: added, sorted first
        assertEquals(1, added);
        assertEquals(2, existing.size());
        assertEquals("Kickoff", existing.get(0).label);
        assertEquals(79_000, existing.get(1).endMs); // original untouched
    }

    @Test
    public void telestrationGroupsByTagSecondAndRoundTrips() {
        Telestration marks = new Telestration();
        marks.add(Telestration.Shape.ARROW, new double[]{0.1, 0.2, 0.4, 0.2}, 65, "pass lane");
        marks.add(Telestration.Shape.ZONE, new double[]{0.5, 0.3, 0.8, 0.7}, 65, "");
        marks.add(Telestration.Shape.SPOTLIGHT, new double[]{0.3, 0.3}, 600, "");
        assertEquals(Arrays.asList(65, 600), TelestrationExport.seconds(marks));

        List<ClipPlaylist.Clip> tags = Arrays.asList(clip(65_000, 79_000, "Press trap"));
        String json = TelestrationExport.toJsonString("own.mp4", tags, marks);
        assertTrue(json, json.contains("trequo.telestration"));
        assertTrue(json, json.contains("Press trap"));
        TelestrationExport.ImportResult in = TelestrationExport.parseImport(json);
        assertEquals("", in.error);
        assertEquals(0, in.skipped);
        assertEquals(3, in.marks.all().size());
        assertEquals(2, in.marks.at(65).size());

        String text = TelestrationExport.text("own.mp4", tags, marks, false);
        assertTrue(text.contains("1:05"));
        assertTrue(text.contains("arrow (pass lane)"));
        assertTrue(TelestrationExport.text("own.mp4", tags, marks, true).contains("Pfeil"));
    }

    @Test
    public void telestrationImportSkipsInvalidMarks() {
        TelestrationExport.ImportResult in = TelestrationExport.parseImport(
                "{\"schema\":\"" + TelestrationExport.SCHEMA + "\",\"frames\":["
                        + "{\"second\":10,\"marks\":["
                        + "{\"shape\":\"ARROW\",\"pts\":[0.1,0.1,2.0,0.2],\"cue\":\"\"},"
                        + "{\"shape\":\"NOPE\",\"pts\":[0.1,0.1],\"cue\":\"\"},"
                        + "{\"shape\":\"SPOTLIGHT\",\"pts\":[0.5,0.5],\"cue\":\"here\"}]}]}");
        assertEquals(2, in.skipped);
        assertEquals(1, in.marks.all().size());
        assertFalse(in.marks.all().isEmpty());
    }
}
