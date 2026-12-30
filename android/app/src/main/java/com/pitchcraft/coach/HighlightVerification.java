package com.pitchcraft.coach;

/**
 * The gate between "a video link exists" and "the app may show it".
 *
 * Rule (from the feature brief, non-negotiable): every clip must be verified
 * official before embedding, using the app's existing oEmbed check; an
 * unverified Reddit/Twitter clip must NEVER be embedded. Highlightly's own
 * {@code VERIFIED} flag is necessary but NOT sufficient — the docs say a
 * verified clip "in most cases" comes from the copyright owner, and the host
 * can still geo-restrict or block embedding. So the decision needs all three:
 * Highlightly type, the oEmbed check, and (when the plan offers it) the
 * geo-restrictions answer.
 *
 * Verdicts:
 * <ul>
 *   <li>{@link Verdict#EMBED_OK} — play inside the app (official YouTube player
 *       only, as elsewhere in the app).</li>
 *   <li>{@link Verdict#LINK_ONLY} — show as an external link, never an embed.
 *       The user opens the owner's page in the browser.</li>
 *   <li>{@link Verdict#REJECT} — do not show at all. An unverified clip from a
 *       non-YouTube source is not even link-worthy: it may be a re-upload of
 *       someone else's footage.</li>
 * </ul>
 */
public final class HighlightVerification {

    public enum Verdict {
        EMBED_OK,
        LINK_ONLY,
        REJECT
    }

    /** A verdict plus the human-readable reason, for logging and for the UI. */
    public static final class Decision {
        public final Verdict verdict;
        public final String reason;

        Decision(Verdict verdict, String reason) {
            this.verdict = verdict;
            this.reason = reason == null ? "" : reason;
        }
    }

    private HighlightVerification() {
    }

    /**
     * Decides what the app may do with one Highlightly highlight.
     *
     * @param highlight      the clip; null is rejected
     * @param oembedVerified the app's existing oEmbed check passed for the clip's
     *                       URL (the video exists and the host allows embedding)
     * @param geo            geo-restrictions answer, or null when unavailable
     *                       (it is NOT available on Highlightly Basic/Free — a
     *                       null here means "unknown", never "allowed everywhere")
     * @param viewerCountryIso the viewer's ISO 3166 country code, or "" when unknown
     */
    public static Decision decide(HighlightlyClient.Highlight highlight,
                                  boolean oembedVerified,
                                  HighlightlyClient.GeoRestrictions geo,
                                  String viewerCountryIso) {
        if (highlight == null || highlight.url == null || highlight.url.trim().isEmpty()) {
            return new Decision(Verdict.REJECT, "No video URL");
        }
        if (geo != null && geo.blocks(viewerCountryIso)) {
            return new Decision(Verdict.LINK_ONLY,
                    "Geo-blocked for " + viewerCountryIso + ": link out only, never embed");
        }
        if (!highlight.isVerified()) {
            if (highlight.isYoutube() && oembedVerified) {
                return new Decision(Verdict.LINK_ONLY,
                        "Unverified clip from YouTube: link out only, never embed");
            }
            return new Decision(Verdict.REJECT,
                    "Unverified clip from " + highlight.source + ": never embed, do not show");
        }
        if (geo != null && Boolean.FALSE.equals(geo.embeddable)) {
            return new Decision(Verdict.LINK_ONLY,
                    "Host forbids embedding this clip: link out only");
        }
        if (!highlight.isYoutube()) {
            return new Decision(Verdict.LINK_ONLY,
                    "Verified clip from " + highlight.source + ": open externally, never embed");
        }
        if (highlight.embedUrl == null || highlight.embedUrl.trim().isEmpty()) {
            return new Decision(Verdict.LINK_ONLY,
                    "Verified YouTube clip without an embed URL: link out only");
        }
        if (!oembedVerified) {
            return new Decision(Verdict.LINK_ONLY,
                    "oEmbed check did not confirm this clip: link out only, never embed");
        }
        return new Decision(Verdict.EMBED_OK, "Verified YouTube clip, oEmbed confirmed");
    }

    /** Convenience overload when no geo answer exists (free plan). */
    public static Decision decide(HighlightlyClient.Highlight highlight, boolean oembedVerified) {
        return decide(highlight, oembedVerified, null, "");
    }

    /**
     * True when a URL belongs to YouTube (the only host the app ever embeds,
     * through the official player). Anything else is link-out at most.
     */
    public static boolean isYoutubeUrl(String url) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(java.util.Locale.ROOT);
        return lower.startsWith("https://www.youtube.com/")
                || lower.startsWith("https://youtube.com/")
                || lower.startsWith("https://m.youtube.com/")
                || lower.startsWith("https://youtu.be/")
                || lower.startsWith("http://www.youtube.com/")
                || lower.startsWith("http://youtu.be/");
    }

    /**
     * Decides what the app may do with a bare video URL from another source
     * (e.g. TheSportsDB {@code strVideo}). The URL's host decides the source:
     * only a YouTube URL that passes oEmbed may embed; everything else is a
     * link-out, and a non-YouTube URL that fails oEmbed is rejected outright.
     */
    public static Decision decideUrl(String url, boolean oembedVerified) {
        if (url == null || url.trim().isEmpty()) {
            return new Decision(Verdict.REJECT, "No video URL");
        }
        if (isYoutubeUrl(url)) {
            if (oembedVerified) {
                return new Decision(Verdict.EMBED_OK, "YouTube URL, oEmbed confirmed");
            }
            return new Decision(Verdict.LINK_ONLY,
                    "YouTube URL without oEmbed confirmation: link out only");
        }
        if (oembedVerified) {
            return new Decision(Verdict.LINK_ONLY,
                    "Non-YouTube video URL: open externally, never embed");
        }
        return new Decision(Verdict.REJECT,
                "Non-YouTube video URL without oEmbed confirmation: do not show");
    }
}
