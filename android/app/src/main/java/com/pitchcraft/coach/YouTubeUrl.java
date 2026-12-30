package com.pitchcraft.coach;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * YouTube URL to video id, for the pro-match study flow (Lane 2, 3 Dec 2026).
 *
 * Pure Java on purpose: no Android classes, so it is covered by a plain JUnit test
 * ({@code YouTubeUrlTest}) with no Robolectric runner.
 *
 * Accepts the link shapes a learner pastes: watch URLs (v parameter anywhere in the
 * query), youtu.be short links, /embed/, /shorts/, /live/ and /v/ paths, the
 * youtube-nocookie embed host, and music.youtube.com. A bare 11-character id is
 * accepted too. Anything else — a non-YouTube host, a playlist or channel URL, a
 * too-short id — returns null, and the picker shows an inline error instead of
 * opening anything.
 *
 * A video id is exactly 11 characters from [A-Za-z0-9_-]. This is stricter than
 * {@code ArticleWebActivity.youtubeId}, which accepts 6-20 characters for the
 * coaching-feed path and only handles watch and youtu.be links; that method is
 * left untouched and this one is the study-flow extractor.
 */
final class YouTubeUrl {
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern PATH_ID =
            Pattern.compile("^/(embed|shorts|live|v)/([A-Za-z0-9_-]{11})([/?#].*)?$");

    private YouTubeUrl() {
    }

    static boolean isValidId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    /** The video id in {@code input}, or null when it is not a YouTube video link. */
    static String extract(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;
        if (isValidId(s)) return s;
        URI uri;
        try {
            uri = new URI(s);
        } catch (Exception e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) return null;
        String host = uri.getHost();
        if (host == null) return null;
        host = host.toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) host = host.substring(4);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (host.equals("youtu.be")) {
            String first = firstSegment(path);
            return isValidId(first) ? first : null;
        }
        if (host.equals("youtube.com") || host.endsWith(".youtube.com")
                || host.equals("youtube-nocookie.com") || host.endsWith(".youtube-nocookie.com")) {
            if ("/watch".equals(path)) return queryParam(uri.getRawQuery(), "v");
            Matcher m = PATH_ID.matcher(path);
            if (m.matches()) return m.group(2);
            return null;
        }
        return null;
    }

    private static String firstSegment(String path) {
        String p = path.startsWith("/") ? path.substring(1) : path;
        int slash = p.indexOf('/');
        if (slash >= 0) p = p.substring(0, slash);
        return p;
    }

    private static String queryParam(String rawQuery, String name) {
        if (rawQuery == null) return null;
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            if (name.equals(pair.substring(0, eq))) {
                String value = pair.substring(eq + 1);
                return isValidId(value) ? value : null;
            }
        }
        return null;
    }

    /** Canonical watch URL for a valid id, or null. */
    static String watchUrl(String videoId) {
        return isValidId(videoId) ? "https://www.youtube.com/watch?v=" + videoId : null;
    }

    /** Official embed URL for a valid id, or null. */
    static String embedUrl(String videoId) {
        return isValidId(videoId) ? "https://www.youtube.com/embed/" + videoId : null;
    }

    /** YouTube's own still for a valid id (hqdefault), or null. Stills only — never video. */
    static String thumbnailUrl(String videoId) {
        return isValidId(videoId) ? "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg" : null;
    }
}
