package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Parsers for the embed allowlist and provider table, and the asset copies that must match content/. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VideoEmbedParsersTest {

    @Test
    public void emptyHostListGivesNoHosts() {
        assertTrue(VideoEmbedPolicy.parseHosts("{\"hosts\":[]}").isEmpty());
    }

    @Test
    public void unreadableHostListGivesNoHosts() {
        assertTrue(VideoEmbedPolicy.parseHosts(null).isEmpty());
        assertTrue(VideoEmbedPolicy.parseHosts("").isEmpty());
        assertTrue(VideoEmbedPolicy.parseHosts("not json").isEmpty());
        assertTrue(VideoEmbedPolicy.parseHosts("{}").isEmpty());
    }

    @Test
    public void hostsAreNormalisedAndBadEntriesDropped() {
        Set<String> hosts = VideoEmbedPolicy.parseHosts(
                "{\"hosts\":[\" Player.Example.TEST \",\"bad domain\",\"\",42,\"cdn.example.test\"]}");
        Set<String> expected = new HashSet<>();
        expected.add("player.example.test");
        expected.add("cdn.example.test");
        assertEquals(expected, hosts);
    }

    @Test
    public void emptyProviderTableGivesNoProviders() {
        assertTrue(VideoEmbedPolicy.parseProviders("{\"providers\":[]}").isEmpty());
        assertTrue(VideoEmbedPolicy.parseProviders("garbage").isEmpty());
    }

    @Test
    public void providerEntriesNeedIdAndTemplate() {
        Map<String, String> providers = VideoEmbedPolicy.parseProviders(
                "{\"providers\":[{\"id\":\"fixture\",\"embedTemplate\":\"https://player.example.test/embed/{id}\"},"
                        + "{\"id\":\"no-template\"},{\"embedTemplate\":\"https://x.example.test/{id}\"}]}");
        assertEquals(Collections.singletonMap("fixture", "https://player.example.test/embed/{id}"), providers);
    }

    /** The asset copies are what the app reads; they must say the same as the owner-edited content files. */
    @Test
    public void assetCopiesMatchContentFiles() throws IOException {
        assertSameFile("video-embed-hosts.json", "video_embed_hosts.json");
        assertSameFile("video-providers.json", "video_providers.json");
    }

    private static void assertSameFile(String contentName, String assetName) throws IOException {
        String content = read(new File("../../content/" + contentName));
        String asset = read(new File("src/main/assets/" + assetName));
        assertEquals(contentName + " and " + assetName + " differ; copy content/ to assets/", content, asset);
    }

    private static String read(File file) throws IOException {
        // The copies must say the same thing; line endings are a checkout
        // artifact (Windows autocrlf on the self-hosted runner converts
        // text files), not content, so normalise them before comparing.
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
    }
}
