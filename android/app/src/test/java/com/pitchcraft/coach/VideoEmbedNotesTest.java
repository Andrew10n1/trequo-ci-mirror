package com.pitchcraft.coach;

import com.pitchcraft.coach.hub.HubStorage;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The coach's notes per official link, and the timecode parser. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VideoEmbedNotesTest {

    private static final String LINK = "https://www.example.test/watch?v=1";

    /** Map-backed storage, as the hub tests use. */
    private static final class MapStorage implements HubStorage {
        final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            return values.containsKey(key) ? values.get(key) : fallback;
        }

        @Override
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    @Test
    public void noNotesWhenNothingSaved() {
        assertTrue(new VideoNotes(new MapStorage()).load(LINK).isEmpty());
    }

    @Test
    public void notesComeBackInTimecodeOrderAndStayPerLink() {
        MapStorage storage = new MapStorage();
        VideoNotes notes = new VideoNotes(storage);
        assertTrue(notes.add(LINK, 90, " Second | with a pipe "));
        assertTrue(notes.add(LINK, 15, "First"));

        List<VideoNotes.Note> saved = notes.load(LINK);
        assertEquals(2, saved.size());
        assertEquals(15, saved.get(0).seconds, 0.0);
        assertEquals("First", saved.get(0).text);
        assertEquals("Second | with a pipe", saved.get(1).text);
        assertTrue(new VideoNotes(storage).load("https://www.example.test/watch?v=2").isEmpty());
        assertTrue(storage.values.keySet().iterator().next().startsWith(VideoNotes.PREFIX));
    }

    @Test
    public void invalidNotesAreRefused() {
        VideoNotes notes = new VideoNotes(new MapStorage());
        assertFalse(notes.add(LINK, -1, "x"));
        assertFalse(notes.add(LINK, Double.NaN, "x"));
        assertFalse(notes.add(LINK, 10, "   "));
        assertFalse(notes.add(LINK, 10, null));
        assertFalse(notes.add(LINK, 10, new String(new char[VideoNotes.MAX_TEXT + 1]).replace('\0', 'a')));
        assertTrue(notes.load(LINK).isEmpty());
    }

    @Test
    public void unreadableStoredNotesGiveNoNotes() {
        MapStorage storage = new MapStorage();
        storage.put(VideoNotes.PREFIX + LINK, "not json");
        assertTrue(new VideoNotes(storage).load(LINK).isEmpty());
    }

    @Test
    public void timecodesParseAsSeconds() {
        assertEquals(12, VideoNotes.parseClock("12"), 0.0);
        assertEquals(65, VideoNotes.parseClock("1:05"), 0.0);
        assertEquals(3723, VideoNotes.parseClock("1:02:03"), 0.0);
        assertEquals(-1, VideoNotes.parseClock("1:75"), 0.0);
        assertEquals(-1, VideoNotes.parseClock("1:2:3:4"), 0.0);
        assertEquals(-1, VideoNotes.parseClock("abc"), 0.0);
        assertEquals(-1, VideoNotes.parseClock(""), 0.0);
        assertEquals(-1, VideoNotes.parseClock(null), 0.0);
    }
}
