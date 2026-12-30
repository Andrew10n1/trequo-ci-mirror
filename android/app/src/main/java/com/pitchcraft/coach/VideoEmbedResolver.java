package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a match link into the way Trequo should show it (R11, R14, R19, AGENTS.md video rule). Pure logic.
 *
 * <p>For each source, in priority order, the result is one of:
 * <ul>
 *   <li>{@link Mode#EMBED}: the provider offers an official embed for this video and the host is allowlisted.</li>
 *   <li>{@link Mode#OPEN_LINK}: the original page opens in the browser. This is the fallback for every other case.</li>
 *   <li>{@link Mode#UNAVAILABLE}: the page link is not a safe https link, so nothing is offered.</li>
 * </ul>
 * Nothing here downloads, captures or reads a player or its frames.
 */
final class VideoEmbedResolver {

    enum Mode { EMBED, OPEN_LINK, UNAVAILABLE }

    /** A place the match can be watched. Lower priority numbers come first. */
    static final class Source {
        final String id;
        final String name;
        final int priority;
        /** Provider key in content/video-providers.json, or null when none is known. */
        final String providerId;
        /** Provider's video ID for embeds, or null. */
        final String videoId;
        /** The original page, always available as the link fallback. */
        final String pageUrl;

        Source(String id, String name, int priority, String providerId, String videoId, String pageUrl) {
            this.id = id;
            this.name = name;
            this.priority = priority;
            this.providerId = providerId;
            this.videoId = videoId;
            this.pageUrl = pageUrl;
        }
    }

    /** The resolved way to show one source. */
    static final class Resolution {
        final Source source;
        final Mode mode;
        /** The embed URL for EMBED, the page URL for OPEN_LINK, null for UNAVAILABLE. */
        final String url;
        final String reason;

        Resolution(Source source, Mode mode, String url, String reason) {
            this.source = source;
            this.mode = mode;
            this.url = url;
            this.reason = reason;
        }
    }

    private VideoEmbedResolver() {
    }

    /**
     * Sources for a Zamalek match, Koora first and ON Sport as backup (R19). Koora is a third-party page whose
     * rights are not yet checked, so it is link-only until its provider entry and host are added. ON Sport is
     * the broadcaster's own full-match upload on YouTube.
     */
    static List<Source> zamalekSources() {
        List<Source> out = new ArrayList<>();
        out.add(new Source("koora", "Koora", 0, "koora", "10529",
                "https://koora.now/en/video/10529-el-zamalek-vs-al-masry-full-match/"));
        out.add(new Source("on-sport", "ON Sport (backup)", 1, "youtube", "xr7icLGNldI",
                "https://www.youtube.com/watch?v=xr7icLGNldI"));
        return out;
    }

    /**
     * Resolves every source in priority order. {@code providers} maps provider IDs to embed templates and
     * {@code hosts} is the owner's embed allowlist; both are passed in so the caller decides what is loaded.
     */
    static List<Resolution> resolve(List<Source> sources, Map<String, String> providers, Set<String> hosts) {
        List<Source> ordered = new ArrayList<>();
        if (sources != null) for (Source s : sources) if (s != null) ordered.add(s);
        Collections.sort(ordered, Comparator.comparingInt(s -> s.priority));

        List<Resolution> out = new ArrayList<>();
        for (Source s : ordered) {
            out.add(resolveOne(s, providers, hosts));
        }
        return out;
    }

    static Resolution resolveOne(Source s, Map<String, String> providers, Set<String> hosts) {
        VideoEmbedPolicy.Result page = VideoEmbedPolicy.checkUrl(s.pageUrl);
        if (!page.allowed()) {
            return new Resolution(s, Mode.UNAVAILABLE, null, page.reason);
        }
        String embed = VideoEmbedPolicy.embedUrl(s.providerId, s.videoId, providers);
        if (embed != null) {
            VideoEmbedPolicy.Result allowed = VideoEmbedPolicy.check(embed, hosts);
            if (allowed.allowed()) {
                return new Resolution(s, Mode.EMBED, embed, allowed.reason);
            }
            return new Resolution(s, Mode.OPEN_LINK, s.pageUrl, "embed refused: " + allowed.reason);
        }
        String why = s.providerId == null
                ? "no official embed is known for this source"
                : "no official embed is listed for " + s.providerId;
        return new Resolution(s, Mode.OPEN_LINK, s.pageUrl, why);
    }
}
