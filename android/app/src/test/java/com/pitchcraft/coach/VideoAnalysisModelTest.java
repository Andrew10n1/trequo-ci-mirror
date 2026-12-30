package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Logic checks for the video analysis data (bookmarks and freeze-frame strokes). Not playback; JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VideoAnalysisModelTest {
    @Test public void marksStaySortedAndReplaceTheSameTime() {
        JSONArray m = VideoAnalysisModel.addMark(null, 9000, "late");
        m = VideoAnalysisModel.addMark(m, 2000, "early");
        m = VideoAnalysisModel.addMark(m, 9000, "late again");
        assertEquals(2, m.length());
        assertEquals(2000, m.optJSONObject(0).optLong("t"));
        assertEquals("late again", m.optJSONObject(1).optString("note"));
    }

    @Test public void nextAndPreviousSkipTheCurrentTime() {
        JSONArray m = VideoAnalysisModel.addMark(VideoAnalysisModel.addMark(VideoAnalysisModel.addMark(null, 1000, "a"), 5000, "b"), 8000, "c");
        assertEquals(2, VideoAnalysisModel.nextMark(m, 5000));
        assertEquals(0, VideoAnalysisModel.previousMark(m, 5000));
        assertEquals(-1, VideoAnalysisModel.nextMark(m, 8000));
        assertEquals(-1, VideoAnalysisModel.previousMark(m, 1000));
    }

    @Test public void noteIsTrimmedAndCapped() {
        StringBuilder sb = new StringBuilder("  ");
        for (int i = 0; i < 300; i++) sb.append('x');
        JSONArray m = VideoAnalysisModel.addMark(null, -5, sb.toString());
        assertEquals(0, m.optJSONObject(0).optLong("t"));
        assertEquals(VideoAnalysisModel.MAX_NOTE, m.optJSONObject(0).optString("note").length());
    }

    @Test public void removeMarkDropsOnlyThatIndex() {
        JSONArray m = VideoAnalysisModel.addMark(VideoAnalysisModel.addMark(null, 1000, "a"), 2000, "b");
        JSONArray r = VideoAnalysisModel.removeMark(m, 0);
        assertEquals(1, r.length());
        assertEquals("b", r.optJSONObject(0).optString("note"));
    }

    @Test public void clockFormats() {
        assertEquals("0:00", VideoAnalysisModel.clock(-1));
        assertEquals("1:05", VideoAnalysisModel.clock(65000));
        assertEquals("1:01:01", VideoAnalysisModel.clock(3661000));
    }

    @Test public void strokesGroupByFrameClampAndUndo() {
        JSONArray f = VideoAnalysisModel.addStroke(null, 4000, new float[]{-1f, 0.2f, 0.5f, 2f}, 0xFFCCFF00);
        f = VideoAnalysisModel.addStroke(f, 4000, new float[]{0.1f, 0.1f, 0.2f, 0.2f}, 0xFFFFFFFF);
        f = VideoAnalysisModel.addStroke(f, 7000, new float[]{0.1f, 0.1f, 0.3f, 0.3f}, 0xFFFFFFFF);
        assertEquals(2, VideoAnalysisModel.strokesAt(f, 4000).length());
        assertEquals(0.0, VideoAnalysisModel.strokesAt(f, 4000).optJSONObject(0).optJSONArray("p").optDouble(0), 0.0001);
        assertEquals(1.0, VideoAnalysisModel.strokesAt(f, 4000).optJSONObject(0).optJSONArray("p").optDouble(3), 0.0001);
        f = VideoAnalysisModel.undoStroke(f, 7000);
        assertEquals(0, VideoAnalysisModel.strokesAt(f, 7000).length());
        assertEquals(2, VideoAnalysisModel.strokesAt(f, 4000).length());
    }

    @Test public void longStrokeIsThinned() {
        float[] xy = new float[4000];
        for (int i = 0; i < xy.length; i++) xy[i] = (i % 100) / 100f;
        JSONArray f = VideoAnalysisModel.addStroke(null, 0, xy, 0xFFFFFFFF);
        int pts = VideoAnalysisModel.strokesAt(f, 0).optJSONObject(0).optJSONArray("p").length() / 2;
        assertTrue("thinned to the cap, got " + pts, pts <= VideoAnalysisModel.MAX_POINTS_PER_STROKE);
    }

    @Test public void tooFewPointsAddsNothing() {
        assertEquals(0, VideoAnalysisModel.addStroke(null, 0, new float[]{0.1f, 0.1f}, 0xFFFFFFFF).length());
    }

    @Test public void drawingReappearsNearItsFrameAndHoldsDuringReplay() {
        JSONArray f = VideoAnalysisModel.addStroke(null, 5000, new float[]{.1f, .1f, .5f, .5f}, 1);
        // a real player seeks to 5000 but reports a nearby position; paused tolerance is 500 ms
        assertEquals(1, VideoAnalysisModel.strokesNear(f, 5120, 500).length());
        assertEquals(1, VideoAnalysisModel.strokesNear(f, 4900, 500).length());
        assertEquals(0, VideoAnalysisModel.strokesNear(f, 5800, 500).length());
        // during playback a drawing holds for 2.5 s after its frame, then goes away; it is not shown before it exists
        assertEquals(1, VideoAnalysisModel.strokesNear(f, 7400, 2500).length());
        assertEquals(0, VideoAnalysisModel.strokesNear(f, 7600, 2500).length());
        assertEquals(0, VideoAnalysisModel.strokesNear(f, 4000, 2500).length());
        assertEquals(5000, VideoAnalysisModel.frameTimeNear(f, 5120, 500));
        assertEquals(-1, VideoAnalysisModel.frameTimeNear(f, 9000, 500));
    }

    @Test public void shapeKindIsStoredAndUnknownKindFallsBackToLine() {
        JSONArray f = VideoAnalysisModel.addStroke(null, 1000, new float[]{.1f, .1f, .2f, .2f, .6f, .5f}, 7, VideoAnalysisModel.KIND_ARROW);
        assertEquals("arrow", f.optJSONObject(0).optJSONArray("s").optJSONObject(0).optString("k"));
        f = VideoAnalysisModel.addStroke(f, 1000, new float[]{.3f, .3f, .4f, .4f}, 7, "bogus");
        assertEquals("line", f.optJSONObject(0).optJSONArray("s").optJSONObject(1).optString("k"));
        // old saved strokes have no kind and read as a line
        assertEquals("line", VideoAnalysisModel.kindOf(new org.json.JSONObject()));
    }

    @Test public void noteStoresTrimmedTextAtPointAndBlankNoteIsIgnored() {
        JSONArray f = VideoAnalysisModel.addNote(null, 2000, .4f, .6f, 5, "  Press here now  ");
        org.json.JSONObject s = f.optJSONObject(0).optJSONArray("s").optJSONObject(0);
        assertEquals("note", VideoAnalysisModel.kindOf(s));
        assertEquals("Press here now", s.optString("x"));
        assertEquals(.4, s.optJSONArray("p").optDouble(0), 0.001);
        JSONArray g = VideoAnalysisModel.addNote(f, 2000, .1f, .1f, 5, "   ");
        assertEquals(1, g.optJSONObject(0).optJSONArray("s").length());
        String longText = new String(new char[200]).replace('\0', 'a');
        s = VideoAnalysisModel.addNote(null, 0, .1f, .1f, 5, longText).optJSONObject(0).optJSONArray("s").optJSONObject(0);
        assertEquals(VideoAnalysisModel.MAX_NOTE_CHARS, s.optString("x").length());
    }
}
