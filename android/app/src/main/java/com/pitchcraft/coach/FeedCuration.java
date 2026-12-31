package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Feed curation (upgrade lane 7, 12 Dec 2026): mechanical, explainable ordering of the
 * coaching feed. No model picks anything here — every score is arithmetic over fields the
 * feed itself published (title, RSS summary, date, source) plus two learner signals the
 * app already stores (weakest rubric axis, active track). The reason line shown under a
 * story is generated from the same numbers that ranked it, so it can never claim a match
 * that did not happen ("For your pressing work" only when a pressing keyword/tag matched
 * the learner context; otherwise the line says only source + age).
 *
 * <p>Images: only a URL the feed itself carried (media:thumbnail / media:content /
 * enclosure) is kept, in {@code image}. Nothing is scraped from the article page.
 * Summaries are the feed's own RSS summary, truncated by the caller as before; this class
 * never summarises or quotes article body text (it never sees it).
 *
 * <p>Pure Java except org.json shapes; no Android classes. All methods are total:
 * malformed input degrades to empty/zero, never throws.
 */
final class FeedCuration {
    private FeedCuration() {}

    /** One feed story as curation sees it. Immutable; lists are copies. */
    static final class Item {
        final String title, link, source, sourceId, summary, image, dateRaw;
        final long dateMs;              // 0 when the feed date is missing/unparseable
        final List<String> tags;        // competency tags from keyword match (may be empty)
        final int relevance;            // coaching-relevance points (see relevanceOf)
        double score;                   // filled by rank(); 0 until then
        String reason = "";             // filled by rank()

        Item(String title, String link, String source, String sourceId, String summary,
             String image, String dateRaw, long dateMs, List<String> tags, int relevance) {
            this.title = nz(title); this.link = nz(link); this.source = nz(source);
            this.sourceId = nz(sourceId); this.summary = nz(summary); this.image = nz(image);
            this.dateRaw = nz(dateRaw); this.dateMs = dateMs;
            this.tags = tags == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(tags));
            this.relevance = relevance;
        }
    }

    /** Learner context the ranker may use. Both fields may be empty (cold start). */
    static final class Context {
        final String weakAxis;      // observation|interpretation|falsification|principle|""
        final String activeTrack;   // free text: track id/title the learner is working in, or ""
        Context(String weakAxis, String activeTrack) {
            this.weakAxis = nz(weakAxis).trim().toLowerCase(Locale.ROOT);
            this.activeTrack = nz(activeTrack);
        }
        static Context none() { return new Context("", ""); }
    }

    /** Display labels for every generated string (age, reason line, tag and
        weak-axis names), supplied by the caller from string resources so a
        Deutsch reader never meets silent English under the translated feed.
        Tag/axis ids stay internal (matching, stored competency); only their
        display names are localised. Templates use %1$s/%1$d format args. */
    static final class Labels {
        final String today, justNow, minutesAgo, hoursAgo, daysAgo;
        final String forYourWork, exercises, feedFallback;
        final java.util.Locale dateLocale;
        final Map<String, String> tagNames, axisNames;

        Labels(String today, String justNow, String minutesAgo, String hoursAgo,
               String daysAgo, String forYourWork, String exercises, String feedFallback,
               java.util.Locale dateLocale,
               Map<String, String> tagNames, Map<String, String> axisNames) {
            this.today = nz(today); this.justNow = nz(justNow);
            this.minutesAgo = nz(minutesAgo); this.hoursAgo = nz(hoursAgo);
            this.daysAgo = nz(daysAgo); this.forYourWork = nz(forYourWork);
            this.exercises = nz(exercises); this.feedFallback = nz(feedFallback);
            this.dateLocale = dateLocale == null ? Locale.UK : dateLocale;
            this.tagNames = tagNames == null ? Collections.<String, String>emptyMap() : tagNames;
            this.axisNames = axisNames == null ? Collections.<String, String>emptyMap() : axisNames;
        }

        String tag(String id) {
            String name = tagNames.get(nz(id));
            return name == null ? nz(id) : name;
        }

        String axis(String id) {
            String name = axisNames.get(nz(id));
            return name == null ? nz(id) : name;
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }

    // ---- dates -----------------------------------------------------------------------

    private static final String[] DATE_PATTERNS = {
            "EEE, dd MMM yyyy HH:mm:ss Z",      // RFC 822 (Guardian/BBC/Sky/Coaches' Voice)
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm Z",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",     // Atom / YouTube
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
    };

    /** Epoch millis for a feed date string, or 0 when missing/unparseable. Never throws. */
    static long parseDateMs(String raw) {
        if (raw == null) return 0;
        String s = raw.trim();
        if (s.isEmpty()) return 0;
        // Normalise the common RFC-822 named zones SimpleDateFormat handles inconsistently.
        s = s.replaceAll("\\bGMT\\b", "+0000").replaceAll("\\bUTC\\b", "+0000")
             .replaceAll("\\bUT\\b", "+0000");
        for (String pattern : DATE_PATTERNS) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.ENGLISH);
                f.setLenient(false);
                if (pattern.endsWith("'Z'") || pattern.equals("yyyy-MM-dd HH:mm:ss")
                        || pattern.equals("yyyy-MM-dd")) {
                    f.setTimeZone(TimeZone.getTimeZone("UTC"));
                }
                return f.parse(s).getTime();
            } catch (Exception ignored) { /* try the next shape */ }
        }
        return 0;
    }

    /** "just now" / "2h ago" / "3d ago" / "12 Dec" style age, or "" when undated. */
    static String ageLabel(long dateMs, long nowMs, Labels labels) {
        if (dateMs <= 0) return "";
        long diff = nowMs - dateMs;
        if (diff < 0) return labels.today;           // feed clock slightly ahead; don't claim future
        long minutes = diff / 60000L;
        if (minutes < 2) return labels.justNow;
        if (minutes < 60) return String.format(Locale.ROOT, labels.minutesAgo, minutes);
        long hours = minutes / 60;
        if (hours < 24) return String.format(Locale.ROOT, labels.hoursAgo, hours);
        long days = hours / 24;
        if (days < 7) return String.format(Locale.ROOT, labels.daysAgo, days);
        return new SimpleDateFormat("d MMM", labels.dateLocale).format(new java.util.Date(dateMs));
    }

    // ---- topic -> competency tags -----------------------------------------------------

    /* Keyword table: competency tag -> substrings matched (lowercase) against
       title + RSS summary. Deliberately small and literal: a tag means "this word was
       in the feed text", nothing more. Order is display order. */
    private static final String[][] TOPICS = {
            {"pressing", "pressing", "counter-press", "counterpress", "gegenpress", "high press", "press trap"},
            {"build-up", "build-up", "build up", "playing out", "progression", "third man", "positional play", "possession"},
            {"defending", "defending", "low block", "compact", "back line", "rest defence", "rest defense", "defensive"},
            {"transitions", "transition", "counter-attack", "counterattack", "counter attack"},
            {"set pieces", "set piece", "set-piece", "corner", "free-kick", "free kick", "throw-in"},
            {"goalkeeping", "goalkeeper", "goalkeeping"},
            {"analysis", "data", "analytics", "expected goals", "xg", "video analysis", "scouting", "opposition"},
            {"session design", "training session", "session design", "practice design", "drill", "warm-up", "rondo"},
            {"leadership", "leadership", "communication", "culture", "dressing room", "man-management", "psychology"},
            {"youth development", "academy", "youth", "development pathway", "talent"},
            {"match management", "substitution", "in-game", "game management", "tactical tweak", "formation"},
            {"recruitment", "recruitment", "transfer", "signing"},
    };

    /** Competency tags whose keywords literally appear in title+summary. */
    static List<String> tagsFor(String title, String summary) {
        String hay = (nz(title) + " " + nz(summary)).toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String[] topic : TOPICS) {
            for (int i = 1; i < topic.length; i++) {
                if (hay.contains(topic[i])) { out.add(topic[0]); break; }
            }
        }
        return out;
    }

    /* Coaching-relevance points: how much this reads as coaching material rather than
       general football news. Source prior (Coaches' Voice is coaching education; the
       three general publishers are not) + tag hits + explicit coaching vocabulary.
       Mechanical and inspectable — the numbers are the whole claim. */
    private static final String[] COACHING_WORDS = {
            "coach", "coaching", "tactic", "training", "session", "analysis",
            "explained", "masterclass", "philosophy", "methodology", "principles",
    };

    static int relevanceOf(String sourceId, String title, String summary, List<String> tags) {
        int points = 0;
        if ("cv".equals(sourceId) || "cvv".equals(sourceId)) points += 30;
        points += Math.min(30, (tags == null ? 0 : tags.size()) * 10);
        String hay = (nz(title) + " " + nz(summary)).toLowerCase(Locale.ROOT);
        int words = 0;
        for (String w : COACHING_WORDS) if (hay.contains(w)) words++;
        points += Math.min(20, words * 4);
        return points; // 0..80
    }

    // ---- dedup ------------------------------------------------------------------------

    /** Canonical dedup key: scheme/host lowercased, tracking params + fragment + trailing
        slash stripped. Falls back to the trimmed link when it will not parse. */
    static String canonicalLink(String link) {
        String s = nz(link).trim();
        if (s.isEmpty()) return "";
        try {
            URI u = new URI(s);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            String path = u.getPath() == null ? "" : u.getPath();
            if (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
            StringBuilder q = new StringBuilder();
            if (u.getRawQuery() != null) {
                for (String part : u.getRawQuery().split("&")) {
                    String name = part.split("=", 2)[0].toLowerCase(Locale.ROOT);
                    if (name.startsWith("utm_") || name.equals("fbclid") || name.equals("gclid")
                            || name.equals("ref") || name.equals("output")) continue;
                    if (q.length() > 0) q.append('&');
                    q.append(part);
                }
            }
            return host + path + (q.length() > 0 ? "?" + q : "");
        } catch (Exception e) {
            return s.toLowerCase(Locale.ROOT);
        }
    }

    static String normalizedTitle(String title) {
        return nz(title).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Drops cross-source duplicates (same canonical link, or same normalized title),
        keeping the first occurrence — callers pass coaching sources first so the
        coaching copy wins over the general-news copy of the same story. */
    static List<Item> dedup(List<Item> items) {
        Map<String, Item> byLink = new LinkedHashMap<>();
        Set<String> titles = new LinkedHashSet<>();
        List<Item> out = new ArrayList<>();
        if (items == null) return out;
        for (Item item : items) {
            if (item == null || item.title.isEmpty() || item.link.isEmpty()) continue;
            String linkKey = canonicalLink(item.link);
            String titleKey = normalizedTitle(item.title);
            if (byLink.containsKey(linkKey)) continue;
            if (!titleKey.isEmpty() && titles.contains(titleKey)) continue;
            byLink.put(linkKey, item);
            if (!titleKey.isEmpty()) titles.add(titleKey);
            out.add(item);
        }
        return out;
    }

    // ---- ranking ------------------------------------------------------------------------

    /* Weak-axis -> tags that exercise it. Documented mapping, not inference:
       observation/interpretation are reading-the-game skills (analysis, defending shape),
       falsification is testing a claim against evidence (analysis), principle is naming
       the governing idea (any tagged topic can carry it, pressing/build-up most often). */
    private static List<String> tagsForWeakAxis(String weakAxis) {
        switch (nz(weakAxis)) {
            case "observation": return java.util.Arrays.asList("analysis", "defending", "match management");
            case "interpretation": return java.util.Arrays.asList("analysis", "build-up", "pressing");
            case "falsification": return java.util.Arrays.asList("analysis");
            case "principle": return java.util.Arrays.asList("pressing", "build-up", "transitions");
            default: return Collections.emptyList();
        }
    }

    /**
     * Ranks deduped items: score = recency (0..40, decays over 7 days; undated = 5)
     * + coaching relevance (0..80 scaled to 0..40) + weak-axis tag match (12)
     * + active-track keyword/tag match (12). Ties break newest first, then title.
     * Fills {@link Item#score} and {@link Item#reason}; returns a new sorted list.
     */
    static List<Item> rank(List<Item> items, Context ctx, long nowMs, Labels labels) {
        List<Item> out = new ArrayList<>();
        if (items != null) out.addAll(items);
        Context context = ctx == null ? Context.none() : ctx;
        List<String> weakTags = tagsForWeakAxis(context.weakAxis);
        String trackHay = context.activeTrack.toLowerCase(Locale.ROOT);
        for (Item item : out) {
            double recency;
            if (item.dateMs <= 0) recency = 5;
            else {
                double ageDays = Math.max(0, (nowMs - item.dateMs) / 86400000.0);
                recency = 40.0 * Math.max(0, 1.0 - ageDays / 7.0);
            }
            double relevance = item.relevance / 2.0; // 0..40
            String weakMatch = firstIntersection(item.tags, weakTags);
            String trackMatch = trackMatchOf(item, trackHay);
            double score = recency + relevance
                    + (weakMatch.isEmpty() ? 0 : 12)
                    + (trackMatch.isEmpty() ? 0 : 12);
            item.score = score;
            item.reason = reasonLine(item, weakMatch, trackMatch, context, nowMs, labels);
        }
        Collections.sort(out, new Comparator<Item>() {
            @Override public int compare(Item x, Item y) {
                int byScore = Double.compare(y.score, x.score);
                if (byScore != 0) return byScore;
                int byDate = Long.compare(y.dateMs, x.dateMs);
                if (byDate != 0) return byDate;
                return x.title.compareToIgnoreCase(y.title);
            }
        });
        return out;
    }

    private static String firstIntersection(List<String> tags, List<String> wanted) {
        for (String tag : tags) if (wanted.contains(tag)) return tag;
        return "";
    }

    /* Active-track match: a tag word or a >=4-char track token literally appears in the
       story's tags/title. Returns the matched tag/word for the reason line, or "". */
    private static String trackMatchOf(Item item, String trackHay) {
        if (trackHay.trim().isEmpty()) return "";
        for (String tag : item.tags) {
            for (String word : tag.split(" ")) {
                if (word.length() >= 4 && trackHay.contains(word)) return tag;
            }
        }
        String title = item.title.toLowerCase(Locale.ROOT);
        for (String token : trackHay.split("[^a-z]+")) {
            if (token.length() >= 5 && title.contains(token)) return token;
        }
        return "";
    }

    /** Explainable reason: only claims matches that actually scored. Always ends with
        source + age so provenance is visible even with no learner context. */
    static String reasonLine(Item item, String weakMatch, String trackMatch, Context ctx, long nowMs, Labels labels) {
        StringBuilder sb = new StringBuilder();
        if (!nz(trackMatch).isEmpty()) {
            sb.append(String.format(Locale.ROOT, labels.forYourWork, labels.tag(trackMatch)));
        } else if (!nz(weakMatch).isEmpty()) {
            sb.append(String.format(Locale.ROOT, labels.exercises,
                    labels.axis(ctx.weakAxis), labels.tag(weakMatch)));
        } else if (!item.tags.isEmpty()) {
            sb.append(labels.tag(item.tags.get(0)));
        }
        if (sb.length() > 0) sb.append(" · ");
        sb.append(item.source.isEmpty() ? labels.feedFallback : item.source);
        String age = ageLabel(item.dateMs, nowMs, labels);
        if (!age.isEmpty()) sb.append(" · ").append(age);
        return sb.toString();
    }

    // ---- JSON bridge (feed.items cache shape) -------------------------------------------

    /** Builds an Item from a cached feed JSONObject. Guards JSON-null explicitly:
        optString on a JSON null returns the literal "null" on Android. */
    static Item fromJson(JSONObject o) {
        if (o == null) return null;
        String title = str(o, "title"), link = str(o, "link");
        String summary = str(o, "summary"), sourceId = str(o, "sourceId");
        long dateMs = o.has("dateMs") && !o.isNull("dateMs") ? o.optLong("dateMs", 0) : 0;
        if (dateMs <= 0) dateMs = parseDateMs(str(o, "date"));
        List<String> tags = new ArrayList<>();
        JSONArray arr = o.optJSONArray("tags");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                if (!arr.isNull(i)) {
                    String t = arr.optString(i, "").trim();
                    if (!t.isEmpty()) tags.add(t);
                }
            }
        }
        if (tags.isEmpty()) tags = tagsFor(title, summary);
        return new Item(title, link, str(o, "source"), sourceId, summary,
                str(o, "image"), str(o, "date"), dateMs, tags,
                relevanceOf(sourceId, title, summary, tags));
    }

    static List<Item> fromJsonArray(JSONArray arr) {
        List<Item> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            Item item = fromJson(arr.optJSONObject(i));
            if (item != null && !item.title.isEmpty() && !item.link.isEmpty()) out.add(item);
        }
        return out;
    }

    private static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return v == null ? "" : v;
    }
}
