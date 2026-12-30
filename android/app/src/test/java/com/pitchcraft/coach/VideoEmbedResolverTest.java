package com.pitchcraft.coach;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Match link resolution: Koora first, ON Sport backup, embeds only when provider and host allow. */
public class VideoEmbedResolverTest {

    private static final Map<String, String> NO_PROVIDERS = Collections.emptyMap();
    private static final Set<String> NO_HOSTS = Collections.emptySet();

    @Test
    public void zamalekSourcesPutKooraFirstAndOnSportAsBackup() {
        List<VideoEmbedResolver.Resolution> r = VideoEmbedResolver.resolve(
                VideoEmbedResolver.zamalekSources(), NO_PROVIDERS, NO_HOSTS);
        assertEquals(2, r.size());
        assertEquals("koora", r.get(0).source.id);
        assertEquals("on-sport", r.get(1).source.id);
        assertTrue(r.get(1).source.name.contains("backup"));
    }

    @Test
    public void withoutAnAllowlistedEmbedEverySourceOpensTheOriginalPage() {
        for (VideoEmbedResolver.Resolution r : VideoEmbedResolver.resolve(
                VideoEmbedResolver.zamalekSources(), NO_PROVIDERS, NO_HOSTS)) {
            assertEquals(VideoEmbedResolver.Mode.OPEN_LINK, r.mode);
            assertEquals(r.source.pageUrl, r.url);
        }
    }

    @Test
    public void kooraEmbedsOnlyWhenProviderAndHostAreListed() {
        Map<String, String> providers = new HashMap<>();
        providers.put("koora", "https://player.koora.test/embed/{id}");
        Set<String> hosts = new HashSet<>();
        hosts.add("player.koora.test");

        List<VideoEmbedResolver.Resolution> r = VideoEmbedResolver.resolve(
                VideoEmbedResolver.zamalekSources(), providers, hosts);
        assertEquals(VideoEmbedResolver.Mode.EMBED, r.get(0).mode);
        assertEquals("https://player.koora.test/embed/10529", r.get(0).url);
        // ON Sport has no listed provider, so it stays a link.
        assertEquals(VideoEmbedResolver.Mode.OPEN_LINK, r.get(1).mode);
    }

    @Test
    public void embedWithUnlistedHostFallsBackToPage() {
        Map<String, String> providers = new HashMap<>();
        providers.put("koora", "https://player.koora.test/embed/{id}");
        VideoEmbedResolver.Resolution r = VideoEmbedResolver.resolveOne(
                VideoEmbedResolver.zamalekSources().get(0), providers, NO_HOSTS);
        assertEquals(VideoEmbedResolver.Mode.OPEN_LINK, r.mode);
        assertTrue(r.reason.startsWith("embed refused"));
    }

    @Test
    public void unsafePageLinkIsUnavailable() {
        VideoEmbedResolver.Source s = new VideoEmbedResolver.Source(
                "x", "X", 0, null, null, "http://plain.test/v");
        assertEquals(VideoEmbedResolver.Mode.UNAVAILABLE, VideoEmbedResolver.resolveOne(s, NO_PROVIDERS, NO_HOSTS).mode);
        assertNull(VideoEmbedResolver.resolveOne(s, NO_PROVIDERS, NO_HOSTS).url);
    }

    @Test
    public void orderFollowsPriorityEvenWhenInputIsReversed() {
        List<VideoEmbedResolver.Source> src = VideoEmbedResolver.zamalekSources();
        Collections.reverse(src);
        List<VideoEmbedResolver.Resolution> r = VideoEmbedResolver.resolve(src, NO_PROVIDERS, NO_HOSTS);
        assertEquals("koora", r.get(0).source.id);
        assertNotNull(r.get(0).url);
    }
}
