package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * Live football photos from Wikimedia Commons (free licences only), refreshed automatically and rotated.
 *
 * <p>Topics: Lionel Messi, FC Barcelona, SSC Napoli, Olympique de Marseille, Borussia Dortmund (BVB 09). Per topic the app
 * asks the public Commons search API for JPEG files, keeps only entries that are verifiably free to reuse
 * (CC BY, CC BY-SA, CC0 or public domain), that name an author, that come from {@code upload.wikimedia.org} over https and
 * that are big enough to look good, and caches the result on disk for 24 hours. Every photo keeps its author, licence and
 * Commons page so the screen can credit it. Nothing here is bundled: with no network and no cache the strip simply does
 * not appear. The refresh offset changes each time, so newly uploaded or previously unseen photos enter the rotation.
 *
 * <p>All data from the network and from the cache file is untrusted: every field is validated on parse and again on load.
 * No credentials are involved and nothing is logged. Not affiliated with the clubs or the players shown.
 */
final class ClubPhotoFeed {

    /** One photo with the credit the licence requires. */
    static final class Photo {
        final String topic;
        final String imageUrl;
        final String pageUrl;
        final String title;
        final String artist;
        final String license;

        Photo(String topic, String imageUrl, String pageUrl, String title, String artist, String license) {
            this.topic = topic;
            this.imageUrl = imageUrl;
            this.pageUrl = pageUrl;
            this.title = title;
            this.artist = artist;
            this.license = license;
        }

        String credit() {
            return "Photo: " + artist + "  ·  " + license + "  ·  Wikimedia Commons";
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("topic", topic).put("imageUrl", imageUrl).put("pageUrl", pageUrl)
                    .put("title", title).put("artist", artist).put("license", license);
        }

        static Photo fromJson(JSONObject o) {
            if (o == null) return null;
            Photo p = new Photo(o.optString("topic"), o.optString("imageUrl"), o.optString("pageUrl"),
                    o.optString("title"), o.optString("artist"), o.optString("license"));
            return accept(p) ? p : null;
        }
    }

    /** Topic label shown on screen, and the Commons search phrase. */
    static final String[][] TOPICS = {
            {"Lionel Messi", "Lionel Messi"},
            {"FC Barcelona", "FC Barcelona"},
            {"SSC Napoli", "SSC Napoli"},
            {"Olympique de Marseille", "Olympique de Marseille"},
            {"Borussia Dortmund · BVB 09", "Borussia Dortmund"},
            {"Shikabala", "Shikabala"},
    };

    static final String API_HOST = "commons.wikimedia.org";
    static final String IMAGE_HOST = "upload.wikimedia.org";
    static final long REFRESH_MS = 24L * 60 * 60 * 1000;
    static final long RETRY_MS = 60L * 60 * 1000;
    static final int KEEP_PER_TOPIC = 10;
    static final int MIN_WIDTH = 900;
    static final int MIN_HEIGHT = 500;
    static final int MAX_FIELD = 120;

    private static final Pattern FREE_LICENSE = Pattern.compile(
            "^(CC BY(-SA)? [1-4]\\.0( [A-Za-z]{2,3})?|CC0( 1\\.0)?|Public domain|PD[- ][A-Za-z0-9 .-]{0,30})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_A_PHOTO = Pattern.compile(
            "(?i)\\b(logo|crest|badge|emblem|flag|kit|jersey|shirt|map|plan|diagram|poster|stamp|coin|statue|banknote)\\b");

    private ClubPhotoFeed() {
    }

    /** Commons API URL for one topic; {@code offset} moves the window so repeated refreshes reach new photos. */
    static String queryUrl(String searchPhrase, int offset) {
        try {
            return "https://" + API_HOST + "/w/api.php?action=query&format=json&formatversion=2"
                    + "&generator=search&gsrnamespace=6&gsrlimit=20&gsroffset=" + Math.max(0, offset)
                    + "&gsrsearch=" + URLEncoder.encode(searchPhrase + " filetype:bitmap", "UTF-8")
                    + "&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiurlwidth=1080"
                    + "&iiextmetadatafilter=LicenseShortName%7CArtist%7CObjectName";
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** True when the photo may be shown: https images from Wikimedia only, a free licence, a named author. */
    static boolean accept(Photo p) {
        if (p == null) return false;
        if (!hostIs(p.imageUrl, IMAGE_HOST) || !hostIs(p.pageUrl, API_HOST)) return false;
        if (p.artist == null || p.artist.trim().isEmpty() || p.artist.length() > MAX_FIELD) return false;
        if (p.title == null || p.title.length() > MAX_FIELD * 2 || NOT_A_PHOTO.matcher(p.title).find()) return false;
        return licenseAllowed(p.license);
    }

    static boolean licenseAllowed(String license) {
        if (license == null) return false;
        String t = license.trim();
        if (t.isEmpty() || t.length() > 40) return false;
        String up = t.toUpperCase(Locale.ROOT);
        if (up.contains("NC") || up.contains("-ND") || up.contains(" ND")) return false;
        return FREE_LICENSE.matcher(t).matches();
    }

    static boolean hostIs(String url, String host) {
        if (url == null || !url.startsWith("https://")) return false;
        try {
            return host.equals(new java.net.URL(url).getHost().toLowerCase(Locale.ROOT));
        } catch (java.net.MalformedURLException e) {
            return false;
        }
    }

    /** Markup out, entities decoded, whitespace collapsed, length capped. */
    static String plainText(String html) {
        if (html == null) return "";
        String t = html.replaceAll("(?s)<[^>]*>", " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'")
                .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
        t = t.replaceAll("\\s+", " ").trim();
        if (t.length() > MAX_FIELD) t = t.substring(0, MAX_FIELD - 1).trim() + "…";
        return t;
    }

    /** Title of a Commons file with the namespace, extension and underscores removed. */
    static String cleanTitle(String fileTitle) {
        String t = fileTitle == null ? "" : fileTitle;
        if (t.startsWith("File:")) t = t.substring(5);
        int dot = t.lastIndexOf('.');
        if (dot > 0) t = t.substring(0, dot);
        return plainText(t.replace('_', ' '));
    }

    /** Parses one Commons API response (formatversion 2 or the older keyed form) into validated photos, best match first. */
    static List<Photo> parse(String json, String topic) {
        List<Photo> out = new ArrayList<>();
        if (json == null || json.length() > 2_000_000) return out;
        try {
            JSONObject query = new JSONObject(json).optJSONObject("query");
            if (query == null) return out;
            List<JSONObject> pages = new ArrayList<>();
            Object raw = query.opt("pages");
            if (raw instanceof JSONArray) {
                for (int i = 0; i < ((JSONArray) raw).length(); i++) {
                    JSONObject o = ((JSONArray) raw).optJSONObject(i);
                    if (o != null) pages.add(o);
                }
            } else if (raw instanceof JSONObject) {
                JSONObject keyed = (JSONObject) raw;
                for (java.util.Iterator<String> it = keyed.keys(); it.hasNext(); ) {
                    JSONObject o = keyed.optJSONObject(it.next());
                    if (o != null) pages.add(o);
                }
            }
            Collections.sort(pages, (x, y) -> Integer.compare(x.optInt("index", 0), y.optInt("index", 0)));
            for (JSONObject page : pages) {
                JSONArray infos = page.optJSONArray("imageinfo");
                JSONObject info = infos == null ? null : infos.optJSONObject(0);
                if (info == null) continue;
                if (!"image/jpeg".equals(info.optString("mime"))) continue;
                if (info.optInt("width") < MIN_WIDTH || info.optInt("height") < MIN_HEIGHT) continue;
                if (info.optInt("width") <= info.optInt("height")) continue; // landscape only: the strip is a wide band
                JSONObject meta = info.optJSONObject("extmetadata");
                if (meta == null) continue;
                Photo p = new Photo(topic, info.optString("thumburl"), info.optString("descriptionurl"),
                        cleanTitle(page.optString("title")), plainText(metaValue(meta, "Artist")),
                        plainText(metaValue(meta, "LicenseShortName")));
                if (accept(p)) out.add(p);
                if (out.size() >= KEEP_PER_TOPIC) break;
            }
        } catch (JSONException e) {
            return new ArrayList<>();
        }
        return out;
    }

    private static String metaValue(JSONObject meta, String key) {
        JSONObject v = meta.optJSONObject(key);
        return v == null ? "" : v.optString("value", "");
    }

    // ---- cache (a small JSON file per topic in the app's cache directory; not part of backups) ----

    private static File cacheFile(File dir, int topic) {
        return new File(dir, "topic-" + topic + ".json");
    }

    private static File tryFile(File dir, int topic) {
        return new File(dir, "topic-" + topic + ".try");
    }

    /** Reads the cached photos of every topic. Entries are re-validated; a damaged file is ignored. */
    static List<List<Photo>> loadCached(File dir) {
        List<List<Photo>> all = new ArrayList<>();
        for (int i = 0; i < TOPICS.length; i++) {
            List<Photo> list = new ArrayList<>();
            File f = cacheFile(dir, i);
            if (f.isFile() && f.length() < 500_000) {
                try {
                    JSONArray arr = new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                    for (int k = 0; k < arr.length() && list.size() < KEEP_PER_TOPIC; k++) {
                        Photo p = Photo.fromJson(arr.optJSONObject(k));
                        if (p != null && TOPICS[i][0].equals(p.topic)) list.add(p);
                    }
                } catch (IOException | JSONException e) {
                    list.clear();
                }
            }
            all.add(list);
        }
        return all;
    }

    /**
     * Refreshes every topic whose cache is older than 24 hours (or empty and not tried within the last hour).
     * Blocking: call from a background thread. A failed fetch keeps the old cache. Returns true when any topic changed.
     */
    static boolean refresh(HttpGet http, File dir, long now, Random random) {
        boolean changed = false;
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        for (int i = 0; i < TOPICS.length; i++) {
            File cache = cacheFile(dir, i), attempt = tryFile(dir, i);
            boolean hasCache = cache.isFile() && cache.length() > 2;
            if (hasCache && now - cache.lastModified() < REFRESH_MS) continue;
            if (attempt.isFile() && now - attempt.lastModified() < RETRY_MS) continue;
            try {
                String body = http.get(queryUrl(TOPICS[i][1], random.nextInt(60)));
                List<Photo> photos = parse(body, TOPICS[i][0]);
                touch(attempt, now);
                if (photos.isEmpty()) continue;
                JSONArray arr = new JSONArray();
                for (Photo p : photos) arr.put(p.toJson());
                try (FileOutputStream out = new FileOutputStream(cache)) {
                    out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                }
                //noinspection ResultOfMethodCallIgnored
                cache.setLastModified(now);
                changed = true;
            } catch (IOException | JSONException e) {
                touch(attempt, now);
            }
        }
        return changed;
    }

    private static void touch(File f, long now) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write('1');
        } catch (IOException ignored) {
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        f.setLastModified(now);
    }

    /**
     * The rotation order: topics take turns (Messi, Barcelona, Napoli, Marseille, Dortmund, then round again) and the photos
     * inside a topic are shuffled with a seed that changes each day, so the strip looks different tomorrow.
     */
    static List<Photo> rotation(List<List<Photo>> perTopic, long daySeed) {
        List<List<Photo>> lists = new ArrayList<>();
        for (List<Photo> l : perTopic) {
            List<Photo> c = new ArrayList<>(l);
            Collections.shuffle(c, new Random(daySeed * 31 + lists.size()));
            lists.add(c);
        }
        List<Photo> out = new ArrayList<>();
        for (int round = 0; ; round++) {
            boolean any = false;
            for (List<Photo> l : lists) {
                if (round < l.size()) { out.add(l.get(round)); any = true; }
            }
            if (!any) break;
        }
        return out;
    }
}
