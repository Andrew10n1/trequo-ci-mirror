package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides how each watch source of a picked match is shown (R11, R14, R19): in the app through an official embed,
 * or as a link that opens the official site. Pure logic over {@link VideoEmbedResolver}, so a test can pin the
 * Koora-first order and the link-only fallback without a device.
 */
final class MatchVideoRouting {

    private MatchVideoRouting() {
    }

    /** One watch option in display order. */
    static final class Option {
        final String name;
        final VideoEmbedResolver.Mode mode;
        final String url;
        final String reason;

        Option(String name, VideoEmbedResolver.Mode mode, String url, String reason) {
            this.name = name;
            this.mode = mode;
            this.url = url;
            this.reason = reason;
        }
    }

    /**
     * Options for the link sources of a selection. Koora comes first and ON Sport second (R19); any other link source
     * follows. A source that resolves to UNAVAILABLE (not a safe https link) is left out.
     */
    static List<Option> options(AnalyseSelection selection, Map<String, String> providers, Set<String> hosts) {
        List<VideoEmbedResolver.Source> sources = new ArrayList<>();
        int other = 2;
        for (SourceAvailability s : selection.links()) {
            MatchSourceRegister.Entry entry = MatchSourceRegister.require(s.sourceId);
            int priority = "koora".equals(s.sourceId) ? 0 : "on-sport".equals(s.sourceId) ? 1 : other++;
            String provider = "koora".equals(s.sourceId) ? "koora" : "on-sport".equals(s.sourceId) ? "youtube" : null;
            String videoId = provider == null || s.ref.isEmpty() ? null : s.ref;
            if (videoId == null && !"koora".equals(provider)) {
                String[] found = VideoEmbedPolicy.detectProvider(s.url);
                if (found != null) {
                    provider = found[0];
                    videoId = found[1];
                }
            }
            sources.add(new VideoEmbedResolver.Source(s.sourceId, entry.name, priority, provider, videoId, s.url));
        }
        List<Option> out = new ArrayList<>();
        for (VideoEmbedResolver.Resolution r : VideoEmbedResolver.resolve(sources, providers, hosts)) {
            if (r.mode == VideoEmbedResolver.Mode.UNAVAILABLE) continue;
            out.add(new Option(r.source.name, r.mode, r.url, r.reason));
        }
        return out;
    }

    /** The first option that plays in the app, or null when every option is a link out. */
    static Option firstEmbed(List<Option> options) {
        for (Option o : options) if (o.mode == VideoEmbedResolver.Mode.EMBED) return o;
        return null;
    }
}
