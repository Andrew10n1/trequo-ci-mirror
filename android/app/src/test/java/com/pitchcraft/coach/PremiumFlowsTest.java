package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Flow tests across the premium-audit paths, using the real classes at their storage and
 * boundary seams: session player evidence (write, duplicate, reload), video import (picker
 * result to saved list and back), the embed gate (allowlist decides embed or link), and the
 * coaching feed time bound when every feed is unreachable.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumFlowsTest {

    private static final class MapKv implements KeyValueStore {
        private final Map<String, String> data = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = data.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { data.put(key, value); }
    }

    @Test
    public void sessionPlayerRecordsEachPartOnceAndReloads() {
        MapKv kv = new MapKv();
        String day = "2026-12-17";
        assertTrue(SessionPlayerEvidence.record(kv, "lesson-1", SessionSteps.Part.VISUAL, day));
        assertFalse("same lesson, part and day is a duplicate",
                SessionPlayerEvidence.record(kv, "lesson-1", SessionSteps.Part.VISUAL, day));
        assertTrue(SessionPlayerEvidence.record(kv, "lesson-1", SessionSteps.Part.TRANSFER, day));
        assertFalse("bad date is refused", SessionPlayerEvidence.record(kv, "lesson-1", SessionSteps.Part.GUIDED, "17.12.2026"));

        List<SessionPlayerEvidence.Record> loaded = SessionPlayerEvidence.load(kv, "lesson-1");
        assertEquals(2, loaded.size());
        assertEquals(SessionSteps.Part.VISUAL, loaded.get(0).part);
        assertEquals(SessionPlayerEvidence.Source.LESSON, loaded.get(0).source);
        assertEquals(SessionPlayerEvidence.Source.PRACTICE, loaded.get(1).source);
    }

    @Test
    public void sessionPlayerTreatsCorruptStoredEvidenceAsEmpty() {
        MapKv kv = new MapKv();
        kv.put(SessionPlayerEvidence.KEY_PREFIX + "lesson-2", "{not json");
        assertTrue(SessionPlayerEvidence.load(kv, "lesson-2").isEmpty());
    }

    @Test
    public void importedVideoPassesPickerValidationAndRoundTripsThroughTheList() {
        VideoImportModel.Result ok = VideoImportModel.validate("v1", "content://media/external/video/42",
                "  training_clip.mp4 ", "video/mp4", 60_000L, 1280, 720, 5_000_000L);
        assertTrue(String.valueOf(ok.error), ok.ok());
        List<VideoImportModel.Import> all = VideoImportModel.add(Collections.emptyList(), ok.value);
        List<VideoImportModel.Import> back = VideoImportModel.fromJson(VideoImportModel.toJson(all));
        assertEquals(1, back.size());
        assertEquals("content://media/external/video/42", back.get(0).uri);
        assertTrue(VideoImportModel.remove(back, "v1").isEmpty());
    }

    @Test
    public void importRefusesWhatThePickerMustNotProvide() {
        assertEquals("only a local file from the picker can be imported",
                VideoImportModel.validate("v2", "https://example.com/a.mp4", "a.mp4", "video/mp4", 1000L, 640, 360, 1000L).error);
        assertEquals("the file is not a video",
                VideoImportModel.validate("v3", "content://x/1", "a.jpg", "image/jpeg", 1000L, 640, 360, 1000L).error);
        assertEquals("the video length is not usable",
                VideoImportModel.validate("v4", "content://x/2", "a.mp4", "video/mp4", 0L, 640, 360, 1000L).error);
    }

    @Test
    public void embedShowsOnlyWhenTheHostIsAllowlisted() {
        VideoEmbedResolver.Source s = new VideoEmbedResolver.Source("src", "Match", 0, "youtube", "abc123",
                "https://www.youtube.com/watch?v=abc123");
        Map<String, String> providers = new HashMap<>();
        providers.put("youtube", "https://www.youtube.com/embed/{id}");

        // Empty allowlist denies everything: the coach gets the original link, never a player.
        VideoEmbedResolver.Resolution denied = VideoEmbedResolver.resolveOne(s, providers, Collections.emptySet());
        assertEquals(VideoEmbedResolver.Mode.OPEN_LINK, denied.mode);
        assertEquals("https://www.youtube.com/watch?v=abc123", denied.url);

        Set<String> allowed = Collections.singleton("www.youtube.com");
        VideoEmbedResolver.Resolution embed = VideoEmbedResolver.resolveOne(s, providers, allowed);
        assertEquals(VideoEmbedResolver.Mode.EMBED, embed.mode);
        assertEquals("https://www.youtube.com/embed/abc123", embed.url);
    }

    @Test
    public void coachingFeedGivesUpWithinItsBudgetWhenFeedsAreUnreachable() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        PitchCraftStore store = new PitchCraftStore(context);
        long start = System.nanoTime();
        try {
            CoachingFeed.refresh(store, 1);
        } catch (Exception expected) {
            // Expected when no feed is reachable; the message names the failure.
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        assertTrue("refresh took " + ms + " ms with a 1 s budget", ms < 8000L);
        assertEquals(10L, CoachingFeed.REFRESH_BUDGET_SECONDS);
    }
}
