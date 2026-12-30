package com.pitchcraft.coach;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The embed allowlist rules (AGENTS.md section 2). Hosts here are test fixtures, not providers. */
public class VideoEmbedPolicyTest {

    private static final String HOST = "player.example.test";
    private static final Set<String> HOSTS = new HashSet<>(Collections.singletonList(HOST));

    private static boolean allowed(String url) {
        return VideoEmbedPolicy.check(url, HOSTS).allowed();
    }

    @Test
    public void allowedHostIsAllowed() {
        assertTrue(allowed("https://player.example.test/embed/abc123"));
    }

    @Test
    public void subdomainOfAllowedHostIsAllowed() {
        assertTrue(allowed("https://cdn.player.example.test/embed/abc123"));
    }

    @Test
    public void hostMatchIgnoresCase() {
        assertTrue(allowed("https://PLAYER.Example.TEST/embed/abc123"));
    }

    @Test
    public void wrongHostIsDenied() {
        assertFalse(allowed("https://other.example.test/embed/abc123"));
        assertFalse(allowed("https://notplayer.example.test/embed/abc123"));
        assertFalse(allowed("https://player.example.test.evil.test/embed/abc123"));
    }

    @Test
    public void httpIsDenied() {
        assertFalse(allowed("http://player.example.test/embed/abc123"));
    }

    @Test
    public void userInfoIsDenied() {
        assertFalse(allowed("https://user:secret@player.example.test/embed/abc123"));
        assertFalse(allowed("https://user@player.example.test/"));
    }

    @Test
    public void oddPortIsDenied() {
        assertFalse(allowed("https://player.example.test:8443/embed/abc123"));
        assertFalse(allowed("https://player.example.test:80/embed/abc123"));
    }

    @Test
    public void explicitPort443IsAllowed() {
        assertTrue(allowed("https://player.example.test:443/embed/abc123"));
    }

    @Test
    public void emptyAllowlistDeniesEverything() {
        assertFalse(VideoEmbedPolicy.check("https://player.example.test/embed/abc123",
                Collections.<String>emptySet()).allowed());
        assertFalse(VideoEmbedPolicy.check("https://player.example.test/embed/abc123", null).allowed());
    }

    @Test
    public void malformedAndNullUrlsAreDenied() {
        assertFalse(allowed(null));
        assertFalse(allowed(""));
        assertFalse(allowed("not a url"));
        assertFalse(allowed("https://"));
        assertFalse(allowed("javascript:alert(1)"));
        assertFalse(allowed("file:///sdcard/video.mp4"));
    }

    @Test
    public void everyDenialHasAReason() {
        VideoEmbedPolicy.Result result = VideoEmbedPolicy.check("http://player.example.test/", HOSTS);
        assertEquals(VideoEmbedPolicy.Verdict.DENY, result.verdict);
        assertFalse(result.reason.isEmpty());
    }

    @Test
    public void checkUrlAcceptsAnyHttpsLinkWithoutAllowlist() {
        assertTrue(VideoEmbedPolicy.checkUrl("https://www.example.test/watch?v=1").allowed());
        assertFalse(VideoEmbedPolicy.checkUrl("http://www.example.test/watch?v=1").allowed());
        assertFalse(VideoEmbedPolicy.checkUrl("https://u@www.example.test/").allowed());
    }

    @Test
    public void embedUrlIsNullWithoutAProvider() {
        assertNull(VideoEmbedPolicy.embedUrl("any", "abc123", new HashMap<String, String>()));
        assertNull(VideoEmbedPolicy.embedUrl(null, "abc123", new HashMap<String, String>()));
    }

    @Test
    public void embedUrlFillsTheVideoIdForAKnownProvider() {
        Map<String, String> providers = new HashMap<>();
        providers.put("fixture", "https://player.example.test/embed/{id}");
        assertEquals("https://player.example.test/embed/abc_123-X",
                VideoEmbedPolicy.embedUrl("fixture", "abc_123-X", providers));
    }

    @Test
    public void embedUrlRejectsUnsafeVideoIdsAndTemplates() {
        Map<String, String> providers = new HashMap<>();
        providers.put("fixture", "https://player.example.test/embed/{id}");
        providers.put("plain", "http://player.example.test/embed/{id}");
        providers.put("noplaceholder", "https://player.example.test/embed/");
        assertNull(VideoEmbedPolicy.embedUrl("fixture", "../etc", providers));
        assertNull(VideoEmbedPolicy.embedUrl("fixture", "a b", providers));
        assertNull(VideoEmbedPolicy.embedUrl("fixture", "", providers));
        assertNull(VideoEmbedPolicy.embedUrl("plain", "abc", providers));
        assertNull(VideoEmbedPolicy.embedUrl("noplaceholder", "abc", providers));
        assertNull(VideoEmbedPolicy.embedUrl("missing", "abc", providers));
    }
}
