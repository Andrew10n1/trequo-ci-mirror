package com.pitchcraft.coach;

import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

final class CoachingFeed {
    static final class Source {
        final String id;
        final String name;
        final String url;
        final String site;
        Source(String id, String name, String url, String site) {
            this.id = id; this.name = name; this.url = url; this.site = site;
        }
    }

    static final Source[] SOURCES = {
            new Source("cv", "Coaches' Voice", "https://www.coachesvoice.com/feed/", "https://learning.coachesvoice.com/"),
            new Source("cvv", "Coaches' Voice (video)", "https://www.youtube.com/feeds/videos.xml?channel_id=UCuR-ZdVJtF3muYhYUQ-he-Q", "https://www.youtube.com/@TheCoachesVoice"),
            new Source("gdn", "The Guardian Football", "https://www.theguardian.com/football/rss", "https://www.theguardian.com/football"),
            new Source("bbc", "BBC Sport Football", "https://feeds.bbci.co.uk/sport/football/rss.xml", "https://www.bbc.co.uk/sport/football"),
            new Source("sky", "Sky Sports Football", "https://www.skysports.com/rss/12040", "https://www.skysports.com/football"),
            // ESPN soccer RSS (24 Dec 2026): publisher feed for
            // aggregators; terms = display feed content only, link to
            // the full article, indicate ESPN provided it, no ads in
            // feed content. Headline+summary cached on-device only.
            new Source("espn", "ESPN Soccer", "https://www.espn.com/espn/rss/soccer/news", "https://www.espn.com/soccer/"),
    };

    private CoachingFeed() {}

    /* Feed staleness (Lane D, 3 Dec 2026): the feed page re-fetches on open when the cached
       copy is older than STALE_AFTER_MS, or when there is no cached copy at all. The
       15-minute throttle is a throttle, not "never refresh": opening the feed twice in five
       minutes reuses the fresh cache; opening it an hour later fetches. The manual refresh
       button always forces a fetch regardless of this throttle. */
    static final long STALE_AFTER_MS = 15 * 60 * 1000L;

    /** Epoch millis of the last successful refresh (feed.updated), or 0 when never
        refreshed or the stored value is unreadable. Never throws. */
    static long updatedMs(PitchCraftStore store) {
        try {
            return Long.parseLong(store.get("feed.updated", "0"));
        } catch (Exception e) {
            return 0;
        }
    }

    /** Pure staleness check: true when there is no timestamp, or it is older than
        STALE_AFTER_MS. Covered by CoachingFeedStalenessTest (plain JUnit). */
    static boolean isStale(long updatedMs, long nowMs) {
        return updatedMs <= 0 || nowMs - updatedMs > STALE_AFTER_MS;
    }

    /** "3 Dec 2026, 14:05" for a refresh timestamp, or "" when there is none. Same
        SimpleDateFormat mechanism Lane A uses for check dates ("d MMM yyyy", Locale.UK);
        the time is included because a date alone would hide within-day staleness — the
        15-minute throttle is only legible with a time on the line. */
    static String formatUpdated(long updatedMs) {
        if (updatedMs <= 0) return "";
        return new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.UK).format(new Date(updatedMs));
    }

    static JSONArray cached(PitchCraftStore store) {
        try {
            return new JSONArray(store.get("feed.items", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** Refresh budget. Each feed's connect timeout is 10 s, so a stalled feed ends its own request by then. */
    static final long REFRESH_BUDGET_SECONDS = 10;

    static JSONArray refresh(PitchCraftStore store) throws Exception {
        return refresh(store, REFRESH_BUDGET_SECONDS);
    }

    /** Package-private so the time bound can be tested without waiting for the full budget. */
    static JSONArray refresh(PitchCraftStore store, long budgetSeconds) throws Exception {
        JSONArray result = new JSONArray();
        List<Exception> errors = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(SOURCES.length);
        List<Future<JSONArray>> futures = new ArrayList<>();
        for (Source source : SOURCES) futures.add(pool.submit(() -> fetch(source)));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(budgetSeconds);
        try {
            for (int i = 0; i < futures.size(); i++) {
                try {
                    long remaining = Math.max(1, deadline - System.nanoTime());
                    JSONArray items = futures.get(i).get(remaining, TimeUnit.NANOSECONDS);
                    for (int j = 0; j < items.length(); j++) result.put(items.getJSONObject(j));
                } catch (Exception e) {
                    errors.add(new Exception(SOURCES[i].name + ": " + e.getMessage(), e));
                }
            }
        } finally {
            pool.shutdownNow();
        }
        if (result.length() == 0) {
            /* FP-11, 8 Dec 2026: the old message hid which feeds failed. Name each
               failed source and its error so the learner (and the log) can see it. */
            StringBuilder detail = new StringBuilder("No coaching feeds could be refreshed.");
            for (Exception error : errors) detail.append(" ").append(error.getMessage()).append(";");
            Exception failure = new Exception(detail.toString());
            for (Exception error : errors) failure.addSuppressed(error);
            throw failure;
        }
        /* Partial success: some feeds failed while others returned items. Record
           which ones, so the feed screen can say so instead of silently showing a
           shorter list. Cleared on a fully successful refresh. */
        if (errors.isEmpty()) {
            store.put("feed.errors", "");
        } else {
            StringBuilder failed = new StringBuilder();
            for (Exception error : errors) {
                if (failed.length() > 0) failed.append("; ");
                failed.append(error.getMessage());
            }
            store.put("feed.errors", failed.toString());
            android.util.Log.w("TrequoFeed", "Partial feed refresh: " + failed);
        }
        // Curation (lane 7, 12 Dec 2026): dedup across sources (coaching sources are
        // first in SOURCES, so their copy of a duplicated story wins) and sort newest
        // first for the cache; LearnHub re-ranks with learner context at render time.
        // Per-feed failure reporting is deliberately untouched here (PR #62 FP-11).
        result = curatedCache(result);
        store.put("feed.items", result.toString());
        store.put("feed.updated", Long.toString(System.currentTimeMillis()));
        return result;
    }

    private static JSONArray fetch(Source source) throws Exception {
        URL url = new URL(source.url);
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IllegalArgumentException("Feed URL must use HTTPS.");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(12000);
        connection.setRequestProperty("User-Agent", "Trequo Android coaching feed/1.0");
        connection.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException("HTTP " + status);
            byte[] xml;
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                int total = 0;
                while ((count = input.read(buffer)) != -1) {
                    total += count;
                    if (total > 1_000_000) throw new IllegalStateException("Feed exceeded 1 MB.");
                    output.write(buffer, 0, count);
                }
                xml = output.toByteArray();
            }
            return parse(xml, source);
        } finally {
            connection.disconnect();
        }
    }

    static JSONArray parse(byte[] xml, Source source) throws Exception {
        // Fail closed: feeds never need a DTD. Refuse any document that declares a DOCTYPE or ENTITY
        // (external entities, parameter entities, entity-expansion bombs) before the parser sees it.
        // Only UTF-8/ASCII/Latin-1 feeds are accepted, so the byte scan below sees the same text the parser would.
        // UTF-16/32 (BOM or NUL bytes) and any other declared encoding are refused before parsing.
        if (xml.length >= 2 && ((xml[0] == (byte) 0xFE && xml[1] == (byte) 0xFF) || (xml[0] == (byte) 0xFF && xml[1] == (byte) 0xFE))) {
            throw new IllegalArgumentException("Feed rejected: unsupported encoding (not allowed).");
        }
        for (byte b : xml) if (b == 0) throw new IllegalArgumentException("Feed rejected: unsupported encoding (not allowed).");
        String head = new String(xml, StandardCharsets.ISO_8859_1).toLowerCase(java.util.Locale.ROOT);
        java.util.regex.Matcher enc = java.util.regex.Pattern.compile("^\\s*(?:\\u00ef\\u00bb\\u00bf)?<\\?xml[^>]*encoding\\s*=\\s*[\"']([^\"']+)[\"']").matcher(head);
        if (enc.find() && !enc.group(1).matches("utf-8|us-ascii|iso-8859-1|latin1|utf8")) {
            throw new IllegalArgumentException("Feed rejected: unsupported encoding (not allowed).");
        }
        if (head.contains("<!doctype") || head.contains("<!entity")) {
            throw new IllegalArgumentException("Feed rejected: DTD/entity declarations are not allowed.");
        }
        XmlPullParser parser = Xml.newPullParser();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        // Android's KXmlParser rejects these SAX feature names ("unsupported feature") and never resolves
        // external entities anyway, so ignore the refusal instead of failing every feed.
        try { parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false); } catch (Exception ignored) { /* KXmlParser rejects this feature name and never resolves external entities; see above. */ }
        try { parser.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (Exception ignored) { /* KXmlParser rejects this feature name and never resolves external entities; see above. */ }
        try { parser.setFeature("http://xml.org/sax/features/external-parameter-entities", false); } catch (Exception ignored) { /* KXmlParser rejects this feature name and never resolves external entities; see above. */ }
        parser.setInput(new ByteArrayInputStream(xml), StandardCharsets.UTF_8.name());
        JSONArray items = new JSONArray();
        int event = parser.getEventType();
        JSONObject item = null;
        String currentTag = "";
        while (event != XmlPullParser.END_DOCUMENT && items.length() < 10) {
            if (event == XmlPullParser.START_TAG) {
                String name = parser.getName().toLowerCase(java.util.Locale.ROOT);
                if ("item".equals(name) || "entry".equals(name)) {
                    item = new JSONObject().put("source", source.name).put("sourceId", source.id);
                } else if (item != null) {
                    currentTag = name;
                    if ("link".equals(name) && parser.getAttributeValue(null, "href") != null) {
                        item.put("link", parser.getAttributeValue(null, "href"));
                    }
                    // Image only from the feed's own fields (lane 7): media:thumbnail /
                    // media:content / enclosure, https only, never scraped from the page.
                    if (("thumbnail".equals(name) || "content".equals(name) || "enclosure".equals(name))
                            && (!item.has("image") || item.isNull("image"))) {
                        String img = parser.getAttributeValue(null, "url");
                        String type = parser.getAttributeValue(null, "type");
                        boolean imageType = type == null || type.toLowerCase(java.util.Locale.ROOT).startsWith("image/");
                        if (img != null && imageType && safeArticleLink(img)) item.put("image", img);
                    }
                }
            } else if (event == XmlPullParser.TEXT && item != null) {
                String value = parser.getText() == null ? "" : parser.getText().trim();
                if (value.isEmpty()) { event = parser.next(); continue; }
                if ("title".equals(currentTag)) item.put("title", value);
                else if ("link".equals(currentTag) && item.optString("link").isEmpty()) item.put("link", value);
                else if ("pubdate".equals(currentTag) || "published".equals(currentTag) || "updated".equals(currentTag)) item.put("date", value);
                else if ("description".equals(currentTag) || "summary".equals(currentTag)) item.put("summary", value.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " "));
            } else if (event == XmlPullParser.END_TAG && item != null) {
                String name = parser.getName().toLowerCase(java.util.Locale.ROOT);
                if ("item".equals(name) || "entry".equals(name)) {
                    if (!item.optString("title").isEmpty() && safeArticleLink(item.optString("link")) && relevantLink(source, item.optString("link"))) {
                        // Curation fields (lane 7): parsed date + keyword competency tags,
                        // computed from the feed's own title/summary at parse time.
                        long dateMs = FeedCuration.parseDateMs(item.isNull("date") ? "" : item.optString("date"));
                        if (dateMs > 0) item.put("dateMs", dateMs);
                        JSONArray tags = new JSONArray();
                        for (String tag : FeedCuration.tagsFor(item.optString("title"),
                                item.isNull("summary") ? "" : item.optString("summary"))) tags.put(tag);
                        item.put("tags", tags);
                        items.put(item);
                    }
                    item = null;
                }
                currentTag = "";
            }
            event = parser.next();
        }
        return items;
    }

    /** Deduped, newest-first cache array. Undated items keep feed order after dated ones.
        Never throws: on any surprise the original array is returned unchanged. */
    static JSONArray curatedCache(JSONArray raw) {
        try {
            java.util.List<FeedCuration.Item> items = FeedCuration.dedup(FeedCuration.fromJsonArray(raw));
            java.util.Collections.sort(items, (x, y) -> Long.compare(y.dateMs, x.dateMs));
            JSONArray out = new JSONArray();
            java.util.Set<String> emitted = new java.util.HashSet<>();
            // Emit in ranked-by-date order by matching canonical links back to raw objects.
            for (FeedCuration.Item item : items) {
                String key = FeedCuration.canonicalLink(item.link);
                if (!emitted.add(key)) continue;
                for (int i = 0; i < raw.length(); i++) {
                    JSONObject o = raw.optJSONObject(i);
                    if (o != null && key.equals(FeedCuration.canonicalLink(
                            o.isNull("link") ? "" : o.optString("link")))) { out.put(o); break; }
                }
            }
            return out.length() == 0 ? raw : out;
        } catch (Exception e) {
            return raw;
        }
    }

    /* Relevance guard (2026-11-26): general publishers carry other sports (the Sky feed is all-sport); keep football paths only. */
    static boolean relevantLink(Source source, String link) {
        if (!("bbc".equals(source.id) || "sky".equals(source.id) || "gdn".equals(source.id))) return true;
        try {
            String path = new URL(link).getPath();
            if (path == null) return false;
            for (String part : path.toLowerCase(java.util.Locale.ROOT).split("/")) if (part.equals("football")) return true;
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    static boolean safeArticleLink(String value) {
        try {
            URL url = new URL(value);
            return "https".equalsIgnoreCase(url.getProtocol()) && url.getHost() != null && !url.getHost().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
}
