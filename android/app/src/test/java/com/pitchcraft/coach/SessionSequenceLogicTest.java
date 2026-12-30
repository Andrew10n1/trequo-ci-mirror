package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Pure session-screen logic (Lane C, Dec 2026): drag-reorder, chapter
 * widths, start minutes, block add/remove/link, and the save/reopen
 * round-trip at the data layer. JVM only — no device, no compile here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionSequenceLogicTest {

    private static JSONArray blocks(int... minutes) throws Exception {
        JSONArray out = new JSONArray();
        for (int i = 0; i < minutes.length; i++) {
            JSONObject b = new JSONObject();
            b.put("name", "Chapter " + (i + 1));
            b.put("minutes", minutes[i]);
            out.put(b);
        }
        return out;
    }

    private static String[] names(JSONArray blocks) throws Exception {
        String[] out = new String[blocks.length()];
        for (int i = 0; i < out.length; i++) out[i] = blocks.getJSONObject(i).getString("name");
        return out;
    }

    @Test public void dragReorderMovesChapter() throws Exception {
        JSONArray moved = SessionSequenceView.moveTo(blocks(10, 20, 30), 0, 2);
        assertArrayEquals(new String[]{"Chapter 2", "Chapter 3", "Chapter 1"}, names(moved));
        JSONArray back = SessionSequenceView.moveTo(moved, 2, 0);
        assertArrayEquals(new String[]{"Chapter 1", "Chapter 2", "Chapter 3"}, names(back));
    }

    @Test public void dragReorderOutOfRangeIsNoOp() throws Exception {
        JSONArray b = blocks(10, 20);
        assertArrayEquals(new String[]{"Chapter 1", "Chapter 2"}, names(SessionSequenceView.moveTo(b, 0, 5)));
        assertArrayEquals(new String[]{"Chapter 1", "Chapter 2"}, names(SessionSequenceView.moveTo(b, 0, -1)));
    }

    @Test public void fractionsSumToOneAndFollowMinutes() throws Exception {
        float[] f = CreateHubArt.fractions(blocks(10, 20, 30));
        assertEquals(3, f.length);
        assertEquals(1f / 6f, f[0], 0.001f);
        assertEquals(2f / 6f, f[1], 0.001f);
        assertEquals(3f / 6f, f[2], 0.001f);
        float sum = 0;
        for (float v : f) sum += v;
        assertEquals(1f, sum, 0.001f);
    }

    @Test public void startsAreCumulative() throws Exception {
        assertArrayEquals(new int[]{0, 10, 30}, CreateHubArt.starts(blocks(10, 20, 30)));
        assertArrayEquals(new int[]{0}, CreateHubArt.starts(blocks(45)));
    }

    @Test public void moveRemoveAndDrillLinkRoundTrip() throws Exception {
        JSONArray b = blocks(10, 20, 30);
        JSONArray moved = CreateHubArt.move(b, 0, 1);
        assertEquals("Chapter 2", moved.getJSONObject(0).getString("name"));
        JSONArray linked = CreateHubArt.setDrill(moved, 0, "press");
        assertEquals("press", linked.getJSONObject(0).optString("drillId"));
        JSONArray unlinked = CreateHubArt.setDrill(linked, 0, null);
        assertTrue(unlinked.getJSONObject(0).optString("drillId").isEmpty());
        JSONArray removed = CreateHubArt.remove(unlinked, 1);
        assertEquals(2, removed.length());
        // Corrected expectation (flagged in the Job 4 report): after move(0,1) the order is
        // [Chapter 2, Chapter 1, Chapter 3]; removing index 1 drops Chapter 1, leaving
        // [Chapter 2, Chapter 3]. This test was added "written, not run" in 19fec325 and expected
        // "Chapter 1" at index 1, which no remove-by-index can produce. Chapter 1 must be gone.
        assertEquals("Chapter 2", removed.getJSONObject(0).getString("name"));
        assertEquals("Chapter 3", removed.getJSONObject(1).getString("name"));
    }

    @Test public void shortChapterKeepsMinimumTouchWidth() {
        // 2 min beside 40 min on a 304dp strip: proportional alone gave
        // the short chapter ~15dp; the minimum keeps a 48dp target and
        // the strip still ends exactly at the right edge.
        float[] edges = SessionSequenceView.chapterEdges(
                0f, 304f, new float[]{2f / 42f, 40f / 42f}, 48f);
        assertTrue(edges[1] - edges[0] >= 48f);
        assertEquals(304f, edges[2], 0.001f);
        // Too many chapters to afford the minimum: proportional fallback.
        float[] many = SessionSequenceView.chapterEdges(
                0f, 304f, new float[]{0.5f, 0.5f}, 200f);
        assertEquals(152f, many[1], 0.001f);
        assertEquals(104, SessionSequenceView.heightDp(1f));
        assertEquals(160, SessionSequenceView.heightDp(2f));
    }

    /** Pinned: save/reopen at the data layer keeps the blocks and never duplicates them. */
    @Test public void saveReopenKeepsBlocksWithoutDuplicates() throws Exception {
        PitchCraftStore store = new PitchCraftStore(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        JSONArray b = blocks(10, 20, 30);
        store.put("session.blocks", b.toString());
        store.put("session.blocks", b.toString()); // saved twice, e.g. two renders
        JSONArray back = store.getArray("session.blocks");
        assertEquals(3, back.length());
        assertArrayEquals(new String[]{"Chapter 1", "Chapter 2", "Chapter 3"}, names(back));
    }
}
