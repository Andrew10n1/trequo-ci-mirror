package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Set;

/** The shipped allowlist and provider table: the content copy and the assets copy match, and YouTube/Vimeo embeds pass. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VideoEmbedAllowlistTest {

    private static String read(String rel) throws Exception {
        Path p = Paths.get(rel);
        if (!Files.exists(p)) p = Paths.get("..", rel);
        if (!Files.exists(p)) p = Paths.get("../..", rel);
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static Set<String> hosts() throws Exception {
        return VideoEmbedPolicy.parseHosts(read("app/src/main/assets/video_embed_hosts.json"));
    }

    private static Map<String, String> providers() throws Exception {
        return VideoEmbedPolicy.parseProviders(read("app/src/main/assets/video_providers.json"));
    }

    @Test
    public void contentAndAssetsCopiesAgree() throws Exception {
        assertEquals(hosts(), VideoEmbedPolicy.parseHosts(read("../content/video-embed-hosts.json")));
        assertEquals(providers(), VideoEmbedPolicy.parseProviders(read("../content/video-providers.json")));
    }

    @Test
    public void youtubeAndVimeoEmbedsAreAllowed() throws Exception {
        String yt = VideoEmbedPolicy.embedUrl("youtube", "xr7icLGNldI", providers());
        assertNotNull(yt);
        assertTrue(yt.startsWith("https://www.youtube-nocookie.com/embed/xr7icLGNldI"));
        assertTrue(VideoEmbedPolicy.check(yt, hosts()).allowed());
        String vi = VideoEmbedPolicy.embedUrl("vimeo", "76979871", providers());
        assertTrue(VideoEmbedPolicy.check(vi, hosts()).allowed());
    }

    @Test
    public void unlistedAndLookalikeHostsStayBlocked() throws Exception {
        assertFalse(VideoEmbedPolicy.check("https://koora.now/embed/1", hosts()).allowed());
        assertFalse(VideoEmbedPolicy.check("https://evilyoutube.com/embed/x", hosts()).allowed());
        assertFalse(VideoEmbedPolicy.check("http://www.youtube.com/embed/x", hosts()).allowed());
        assertNull(VideoEmbedPolicy.embedUrl("koora", "10529", providers()));
    }

    @Test
    public void detectsOfficialPageLinks() {
        assertEquals("xr7icLGNldI", VideoEmbedPolicy.detectProvider("https://www.youtube.com/watch?v=xr7icLGNldI&t=3")[1]);
        assertEquals("youtube", VideoEmbedPolicy.detectProvider("https://youtu.be/xr7icLGNldI")[0]);
        assertEquals("vimeo", VideoEmbedPolicy.detectProvider("https://vimeo.com/76979871")[0]);
        assertNull(VideoEmbedPolicy.detectProvider("https://www.uefa.com/video/1"));
        assertNull(VideoEmbedPolicy.detectProvider("https://evil.com/watch?v=abc"));
        assertNull(VideoEmbedPolicy.detectProvider("http://www.youtube.com/watch?v=abc"));
    }
}
