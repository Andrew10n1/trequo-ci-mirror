package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Local video import: picker URIs only, metadata checks, calibration survives a save and reload. */
@RunWith(RobolectricTestRunner.class)
public class VideoImportModelTest {

    private static VideoImportModel.Result good(String id) {
        return VideoImportModel.validate(id, "content://media/external/video/42", "  match\u0007 one.mp4 ",
                "video/mp4", 5_400_000L, 1920, 1080, 800_000_000L);
    }

    @Test
    public void acceptsPickerVideoAndCleansName() {
        VideoImportModel.Result r = good("v1");
        assertTrue(r.ok());
        assertEquals("match one.mp4", r.value.displayName);
        assertEquals("video/mp4", r.value.mimeType);
    }

    @Test
    public void refusesWebLinksAndNonVideo() {
        assertFalse(VideoImportModel.validate("v", "https://example.test/a.mp4", "a", "video/mp4",
                1000, 10, 10, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a.pdf", "application/pdf",
                1000, 10, 10, 10).ok());
        assertFalse(VideoImportModel.validate("v", null, "a", "video/mp4", 1000, 10, 10, 10).ok());
    }

    @Test
    public void refusesUnusableMetadata() {
        assertFalse(VideoImportModel.validate("v", "content://x", "a", "video/mp4", 0, 10, 10, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a", "video/mp4",
                VideoImportModel.MAX_DURATION_MS + 1, 10, 10, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a", "video/mp4", 1000, 0, 10, 10).ok());
        assertFalse(VideoImportModel.validate("v", "content://x", "a", "video/mp4", 1000, 10, 10, 0).ok());
    }

    @Test
    public void blankNameFallsBack() {
        assertEquals("Untitled video", VideoImportModel.cleanName("   "));
        assertEquals("Untitled video", VideoImportModel.cleanName(null));
    }

    @Test
    public void addReplacesSameIdAndKeepsNewestFirst() {
        List<VideoImportModel.Import> list = new ArrayList<>();
        list = VideoImportModel.add(list, good("a").value);
        list = VideoImportModel.add(list, good("b").value);
        list = VideoImportModel.add(list, good("a").value);
        assertEquals(2, list.size());
        assertEquals("a", list.get(0).id);
        assertEquals("b", list.get(1).id);
        assertEquals(1, VideoImportModel.remove(list, "a").size());
    }

    @Test
    public void roundTripKeepsCalibrationAndDropsBadEntries() {
        PitchCornerCalibration cal = PitchCornerCalibration.fromCorners(
                new double[]{0.25, 0.30, 0.75, 0.30, 0.95, 0.90, 0.05, 0.90});
        assertNotNull(cal);
        List<VideoImportModel.Import> list = new ArrayList<>();
        list.add(good("a").value.withCalibration(cal));
        String json = VideoImportModel.toJson(list);

        List<VideoImportModel.Import> back = VideoImportModel.fromJson(json);
        assertEquals(1, back.size());
        assertNotNull(back.get(0).calibration);
        assertEquals(0.95, back.get(0).calibration.corners[4], 1e-9);

        // A corrupt entry is dropped; the good one survives.
        String mixed = json.substring(0, json.length() - 1) + ",{\"id\":\"bad\",\"uri\":\"https://x\"}]";
        assertEquals(1, VideoImportModel.fromJson(mixed).size());
        assertTrue(VideoImportModel.fromJson("not json").isEmpty());
        assertTrue(VideoImportModel.fromJson(null).isEmpty());
    }
}
