package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dependency-free still loader for YouTube thumbnails (Lane 2, 3 Dec 2026). The app has no
 * image-loading dependency, so this is a small one: background thread, {@code HttpURLConnection},
 * an in-memory LRU cache of 24 stills.
 *
 * Only the two YouTube thumbnail hosts over https are ever fetched
 * ({@code i.ytimg.com}, {@code img.youtube.com}); anything else is refused without a
 * request. A failed fetch leaves the placeholder in place — a card never shows a broken
 * image, it just shows its teams and competition on the dark surface. The loaded bitmap
 * is only applied when the view still wants that URL (the view is tagged with it), so a
 * slow fetch cannot land on the wrong card.
 *
 * <p>Every accepted still carries the shared violet/gold duotone grade
 * ({@link PaintQuality#duotoneFilter()}), set on the view before any bitmap
 * lands so a remote thumbnail never flashes raw inside the locked palette.
 * The tag stays the URL (the stale-fetch guard), so unlike bundled photo
 * surfaces these views are not tagged {@code "photo-duotone"}.
 */
final class ThumbnailLoader {
    private static final int MAX_CACHE = 24;
    /** A thumbnail is tens of KB; anything past this is not a thumbnail. */
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int MAX_REDIRECTS = 3;
    /** Views waiting on an in-flight fetch, by URL (dedupe: one thread per URL). */
    private static final Map<String, List<WeakReference<ImageView>>> IN_FLIGHT = new HashMap<>();
    private static final Map<String, Bitmap> CACHE = new LinkedHashMap<String, Bitmap>(MAX_CACHE, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> entry) {
            return size() > MAX_CACHE;
        }
    };

    private ThumbnailLoader() {
    }

    /** Fetch {@code url} into {@code view} when it is a YouTube thumbnail URL; otherwise do nothing. */
    static void load(final ImageView view, final String url) {
        if (view == null || !isThumbnailUrl(url)) return;
        view.setTag(url);
        // Grade first: cache hit and async landing alike draw through
        // the shared duotone, and a recycled view keeps the grade.
        view.setColorFilter(PaintQuality.duotoneFilter());
        synchronized (CACHE) {
            Bitmap hit = CACHE.get(url);
            if (hit != null) {
                view.setImageBitmap(hit);
                return;
            }
        }
        synchronized (IN_FLIGHT) {
            List<WeakReference<ImageView>> waiting = IN_FLIGHT.get(url);
            if (waiting != null) {
                waiting.add(new WeakReference<>(view));
                return;
            }
            waiting = new ArrayList<>();
            waiting.add(new WeakReference<>(view));
            IN_FLIGHT.put(url, waiting);
        }
        new Thread(() -> {
            Bitmap bmp = null;
            List<WeakReference<ImageView>> waiting;
            try {
                bmp = fetch(url);
            } finally {
                // Always clear the in-flight slot, even on Error, or every
                // later load of this URL would queue behind a dead fetch.
                synchronized (IN_FLIGHT) {
                    waiting = IN_FLIGHT.remove(url);
                }
            }
            if (bmp == null || waiting == null) return;
            final Bitmap result = bmp;
            synchronized (CACHE) {
                CACHE.put(url, bmp);
            }
            for (WeakReference<ImageView> ref : waiting) {
                ImageView target = ref.get();
                if (target == null) continue;
                target.post(() -> {
                    if (url.equals(target.getTag())) target.setImageBitmap(result);
                });
            }
        }).start();
    }

    private static boolean isThumbnailUrl(String url) {
        if (url == null || !url.startsWith("https://")) return false;
        String host = hostOf(url);
        return "i.ytimg.com".equals(host) || "img.youtube.com".equals(host);
    }

    private static String hostOf(String url) {
        try {
            return new URL(url).getHost().toLowerCase(java.util.Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }

    private static Bitmap fetch(String url) {
        // Follow redirects manually, re-validating the host allowlist on
        // every hop: setInstanceFollowRedirects(true) let an allowlisted
        // host redirect the fetch (and the unbounded decode) anywhere.
        // img.youtube.com legitimately redirects to i.ytimg.com, which
        // stays allowed. The body is byte-capped and the decode is
        // bounds-checked + sampled (audit C-08), so a hostile/huge image
        // cannot OOM the process via decode.
        String current = url;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!isThumbnailUrl(current)) return null;
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(current).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setInstanceFollowRedirects(false);
                int code = c.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == HttpURLConnection.HTTP_SEE_OTHER
                        || code == 307 || code == 308) {
                    String location = c.getHeaderField("Location");
                    if (location == null) return null;
                    current = new URL(new URL(current), location).toString();
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) return null;
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int read;
                    while ((read = in.read(buf)) > 0) {
                        out.write(buf, 0, read);
                        if (out.size() > MAX_BYTES) return null;
                    }
                    byte[] bytes = out.toByteArray();
                    // Audit C-08: a byte cap does not bound pixels. Decode
                    // bounds first and sample to card size; reject absurd
                    // declared dimensions outright.
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                            || bounds.outWidth > 8192 || bounds.outHeight > 8192) return null;
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = PhotoDecode.sampleSize(
                            bounds.outWidth, bounds.outHeight, 1280, 720);
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                }
            } catch (Exception e) {
                return null;
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return null;
    }

    /** Test-only: seeds the cache so load() resolves without a fetch. */
    static void putCacheForTests(String url, Bitmap bmp) {
        synchronized (CACHE) {
            CACHE.put(url, bmp);
        }
    }

    /** Test-only: empties the cache. */
    static synchronized void clearCacheForTests() {
        synchronized (CACHE) {
            CACHE.clear();
        }
        synchronized (IN_FLIGHT) {
            IN_FLIGHT.clear();
        }
    }
}
