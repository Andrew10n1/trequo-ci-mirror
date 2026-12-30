package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Plain JUnit: YouTubeUrl is pure Java and needs no Robolectric runner. */
public class YouTubeUrlTest {
    @Test public void watchUrlVariants() {
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/watch?v=RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/watch?v=RgqKdplLIk4&t=123s"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://youtube.com/watch?time_continue=5&v=RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://m.youtube.com/watch?v=RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://music.youtube.com/watch?v=RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("  https://www.youtube.com/watch?v=RgqKdplLIk4  "));
    }

    @Test public void shortAndEmbedForms() {
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://youtu.be/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://youtu.be/RgqKdplLIk4?t=42"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/embed/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube-nocookie.com/embed/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/shorts/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/live/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://www.youtube.com/v/RgqKdplLIk4"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("RgqKdplLIk4"));
        assertEquals("-YbZsM26GDI", YouTubeUrl.extract("https://www.youtube.com/watch?v=-YbZsM26GDI"));
    }

    @Test public void rejectsNonYouTubeAndBadIds() {
        assertNull(YouTubeUrl.extract(null));
        assertNull(YouTubeUrl.extract(""));
        assertNull(YouTubeUrl.extract("   "));
        assertNull(YouTubeUrl.extract("not a link at all"));
        assertNull(YouTubeUrl.extract("https://example.com/watch?v=RgqKdplLIk4"));
        assertNull(YouTubeUrl.extract("https://www.youtube.com/watch"));
        assertNull(YouTubeUrl.extract("https://www.youtube.com/watch?v=short"));
        assertNull(YouTubeUrl.extract("https://youtu.be/short"));
        assertEquals("RgqKdplLIk4", YouTubeUrl.extract("https://youtu.be/RgqKdplLIk4/extra"));
        assertNull(YouTubeUrl.extract("https://www.youtube.com/playlist?list=PL1234567890a"));
        assertNull(YouTubeUrl.extract("https://www.youtube.com/channel/UC1234567890a"));
    }

    @Test public void helperUrls() {
        assertEquals("https://www.youtube.com/watch?v=RgqKdplLIk4", YouTubeUrl.watchUrl("RgqKdplLIk4"));
        assertEquals("https://www.youtube.com/embed/RgqKdplLIk4", YouTubeUrl.embedUrl("RgqKdplLIk4"));
        assertEquals("https://i.ytimg.com/vi/RgqKdplLIk4/hqdefault.jpg", YouTubeUrl.thumbnailUrl("RgqKdplLIk4"));
        assertNull(YouTubeUrl.watchUrl("short"));
        assertNull(YouTubeUrl.embedUrl(null));
        assertNull(YouTubeUrl.thumbnailUrl(null));
        assertTrue(YouTubeUrl.isValidId("RgqKdplLIk4"));
        assertTrue(YouTubeUrl.isValidId("-YbZsM26GDI"));
        assertFalse(YouTubeUrl.isValidId("short"));
        assertFalse(YouTubeUrl.isValidId("RgqKdplLIk4 "));
        assertFalse(YouTubeUrl.isValidId(null));
    }
}
