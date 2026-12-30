package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * "Football world": a wide photo band in which every place is fixed to one club or person and only the photograph
 * rotates. The assignment lives in {@link ClubPhotoSpots}: the band walks the fixed order of spots, so a place always
 * shows the same subject, while that subject's own photo set advances one photo per pass and starts at a different
 * photo each day. A subject with a single photo simply keeps showing it.
 *
 * <p>Bundled photos come from {@code assets/photos/} and are used first. While a spot has no bundled photo, it falls
 * back to the free-licence Commons photos of the same subject (see {@link ClubPhotoFeed}), refreshed once a day; a spot
 * with neither is left out of the walk rather than shown empty. Motion stops when the system animation scale is off,
 * and the user can always tap to move on. Remote images come only from {@code upload.wikimedia.org} over https, at
 * most 2.5 MB each, and are cached in the app's cache directory.
 */
final class ClubPhotoStrip {

    /** Switched off under Robolectric so unit tests never touch the network. */
    static boolean networkEnabled = !"robolectric".equals(Build.FINGERPRINT);
    static final long ROTATE_MS = 6500;
    private static final int MAX_IMAGE_BYTES = 2_500_000;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "club-photos");
        t.setDaemon(true);
        return t;
    });
    private static long lastRefreshAttempt = 0;

    private ClubPhotoStrip() {
    }

    /** Builds the band, or null when there is nothing to show yet (it fills in by itself if a refresh succeeds). */
    static View create(Activity a, LinearLayout parent) {
        final File dir = new File(a.getCacheDir(), "club-photos");
        final Holder h = new Holder(a, dir);
        h.root.setVisibility(View.GONE);
        parent.addView(h.root);
        h.reload();
        if (networkEnabled) {
            long now = System.currentTimeMillis();
            if (now - lastRefreshAttempt > 30 * 60 * 1000L) {
                lastRefreshAttempt = now;
                IO.execute(() -> {
                    boolean changed = ClubPhotoFeed.refresh(new UrlConnectionHttpGet(), dir, now, new Random());
                    if (changed) new Handler(Looper.getMainLooper()).post(h::reload);
                });
            }
        }
        return h.root;
    }

    private static final class Holder {
        final Activity a;
        final File dir;
        final LinearLayout root;
        final FrameLayout band;
        final ImageView front, back;
        final TextView kicker, credit, counter;
        final Handler ui = new Handler(Looper.getMainLooper());
        List<List<ClubPhotoFeed.Photo>> pool = new ArrayList<>();
        final java.util.Set<String> bundledFiles = new java.util.HashSet<>();
        int index = -1;
        int pos = -1;
        int spotCount = 0;
        ClubPhotoFeed.Photo shownCommons;
        boolean showingFront = true;
        int token = 0;
        boolean attached = false;
        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!attached || spotCount < 1) return;
                advance(1);
                ui.postDelayed(this, ROTATE_MS);
            }
        };

        Holder(Activity activity, File cacheDir) {
            a = activity;
            dir = cacheDir;
            root = new LinearLayout(a);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setTag("home-club-photos");
            // Square exhibit grammar (redesign3): column edge
            // aligned with the plaque index, no inset strip.
            root.setPadding(0, PremiumUi.dp(a,
                    HomeExhibit.ROOM_GAP_DP), 0, 0);

            // Redesign4 wall label: head + counter on the room
            // ground, photograph clean, caption below the plate
            // like a gallery label. No counter badge or caption
            // text floating on the photo (catalogue grammar, and
            // XL caption text grew up over the image inside the
            // fixed-height band).
            // Room 04 head (redesign5): numeral in the shared
            // index column + serif room title; counter stays a
            // plain number at the row end, never a badge.
            // Hairline rule like every room head (redesign6):
            // room 04 was the only room opening without one.
            root.addView(HomeExhibit.rule(a));
            LinearLayout headRow = new LinearLayout(a);
            headRow.setOrientation(LinearLayout.HORIZONTAL);
            headRow.setGravity(Gravity.TOP);
            headRow.setTag("home-room-head");
            TextView roomNum = new TextView(a);
            roomNum.setText("04");
            roomNum.setTextSize(HomeExhibit.NUMERAL_SP);
            roomNum.setTypeface(TrequoType.headlineUpright(a));
            roomNum.setTextColor(HomeExhibit.INK_NUMERAL);
            roomNum.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            headRow.addView(roomNum, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, HomeExhibit.INDEX_NUMERAL_COL_DP), -2));
            TextView head = new TextView(a);
            head.setText(R.string.lint_a_club_photo_head);
            head.setTextSize(HomeExhibit.ROOM_TITLE_SP);
            head.setTypeface(TrequoType.headlineUpright(a));
            head.setTextColor(HomeExhibit.INK_TITLE);
            HomeExhibit.wholeWords(head);
            headRow.addView(head, new LinearLayout.LayoutParams(
                    0, -2, 1f));
            counter = new TextView(a);
            counter.setTextSize(HomeExhibit.WALL_LABEL_SP);
            counter.setTextColor(HomeExhibit.INK_LABEL);
            HomeExhibit.voice(counter);
            counter.setPadding(0, PremiumUi.dp(a,
                    HomeExhibit.counterBaselinePadDp()), 0, 0);
            counter.setGravity(Gravity.END);
            counter.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            headRow.addView(counter, new LinearLayout.LayoutParams(
                    -2, -2));
            HomeExhibit.leading(head,
                    HomeExhibit.ROOM_TITLE_SP);
            HomeExhibit.leading(counter,
                    HomeExhibit.WALL_LABEL_SP);
            headRow.setPadding(0, PremiumUi.dp(a,
                    HomeExhibit.HEAD_PAD_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP),
                    PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP));
            root.addView(headRow);

            band = new FrameLayout(a);
            // Framed plate like the hero/closing works: 10dp
            // mat on the room ground, square, no hairline box
            // stroke (redesign5).
            band.setBackgroundColor(ExhibitRoom.MAT);
            int mat = PremiumUi.dp(a, HomeExhibit.CLUB_MAT_DP);
            band.setPadding(mat, mat, mat, mat);
            back = image();
            front = image();
            back.setAlpha(0f);
            band.addView(back, new FrameLayout.LayoutParams(-1, -1));
            band.addView(front, new FrameLayout.LayoutParams(-1, -1));
            // One plate wash (redesign11): the same violet
            // wash the closing plate takes, over both
            // crossfade layers inside the mat, so the club
            // plate and the closing plate are one grade and
            // no raw hue survives a crossfade frame.
            View wash = new View(a);
            wash.setTag("home-plate-wash");
            wash.setBackgroundColor(HomeExhibit.plateWash());
            wash.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            band.addView(wash, new FrameLayout.LayoutParams(-1, -1));
            int widthDp = Math.round(a.getResources()
                    .getDisplayMetrics().widthPixels
                    / a.getResources().getDisplayMetrics().density);
            root.addView(band, new LinearLayout.LayoutParams(
                    -1, PremiumUi.dp(a,
                            HomeExhibit.clubPlateHeightDp(widthDp))));
            // Wall label under the plate: subject in the exhibit
            // serif, credit/source as its own 48dp plaque line
            // (no longer a nested clickable inside the band, so
            // TalkBack order is band, then source).
            kicker = new TextView(a);
            kicker.setTextSize(HomeExhibit.INDEX_TITLE_SP);
            kicker.setTypeface(TrequoType.headlineUpright(a));
            kicker.setTextColor(HomeExhibit.INK_TITLE);
            HomeExhibit.wholeWords(kicker);
            HomeExhibit.leading(kicker,
                    HomeExhibit.INDEX_TITLE_SP);
            kicker.setPadding(PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                    HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            root.addView(kicker);
            credit = new TextView(a);
            credit.setTextSize(HomeExhibit.WALL_LABEL_SP);
            credit.setTextColor(HomeExhibit.INK_LABEL);
            HomeExhibit.voice(credit);
            HomeExhibit.wholeWords(credit);
            credit.setMinHeight(PremiumUi.dp(a,
                    HomeExhibit.PLAQUE_MIN_DP));
            credit.setGravity(HomeExhibit.hangGravity());
            HomeExhibit.leading(credit,
                    HomeExhibit.WALL_LABEL_SP);
            credit.setPadding(PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                    HomeExhibit.PLAQUE_PAD_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP),
                    PremiumUi.dp(a, HomeExhibit.PLAQUE_PAD_DP));
            root.addView(credit);
            TextView note = new TextView(a);
            note.setText(R.string.lint_a_club_photo_note);
            note.setTextSize(HomeExhibit.WALL_LABEL_SP);
            note.setTextColor(HomeExhibit.INK_LABEL);
            HomeExhibit.voice(note);
            // Credit note visible as a quiet wall-label line,
            // whole, no drawer/accordion grammar (redesign5).
            HomeExhibit.wholeWords(note);
            HomeExhibit.leading(note,
                    HomeExhibit.WALL_LABEL_SP);
            note.setPadding(PremiumUi.dp(a,
                    HomeExhibit.COPY_COL_DP), PremiumUi.dp(a,
                    HomeExhibit.COPY_GAP_DP),
                    PremiumUi.dp(a, HomeExhibit.MEASURE_DP), 0);
            root.addView(note);

            band.setOnClickListener(v -> { advance(1); restartTimer(); });
            TrequoTheme.pressFeedback(band);
            band.setClickable(true);
            TrequoA11y.buttonRole(band);
            band.setFocusable(true);
            band.setContentDescription(band.getContext().getString(R.string.cd_club_photo_next));
            TrequoA11y.buttonRole(credit);
            credit.setContentDescription(
                    credit.getContext().getString(R.string.cd_club_photo_credit));
            credit.setOnClickListener(v -> openSource());
            credit.setFocusable(true);
            TrequoTheme.pressFeedback(credit);
            // Clickable only once a Commons photo (with a source page)
            // is actually shown; show() re-enables it then.
            credit.setClickable(false);
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { attached = true; restartTimer(); }
                @Override public void onViewDetachedFromWindow(View v) { attached = false; ui.removeCallbacks(tick); }
            });
        }

        ImageView image() {
            ImageView v = new ImageView(a);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            // Same violet/gold duotone grade as every other photo
            // surface (PhotoPanel/PhotoCard/PhotoHero), set once on
            // both crossfade layers so bundled and Commons bitmaps
            // alike land in the locked palette, never raw.
            v.setColorFilter(PaintQuality.duotoneFilter());
            v.setTag("photo-duotone");
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            return v;
        }

        void reload() {
            pool = ClubPhotoFeed.loadCached(dir);
            bundledFiles.clear();
            for (ClubPhotoSpots.Spot spot : ClubPhotoSpots.SPOTS) {
                for (String name : spot.photos) {
                    if (!bundledFiles.contains(name) && assetExists(ClubPhotoSpots.assetPath(name))) bundledFiles.add(name);
                }
            }
            int count = 0;
            for (ClubPhotoSpots.Spot spot : ClubPhotoSpots.SPOTS) if (setSize(spot) > 0) count++;
            spotCount = count;
            if (spotCount == 0) { root.setVisibility(View.GONE); return; }
            root.setVisibility(View.VISIBLE);
            if (index < 0) { pos = -1; advance(1); }
            restartTimer();
        }

        /**
         * Bundled photos of this spot that may ship: present in the APK AND
         * licence-verified in PhotoLicence. UNVERIFIED files are never shown;
         * the spot falls back to free-licence Commons photos of the subject.
         */
        List<String> bundledOf(ClubPhotoSpots.Spot spot) {
            List<String> out = new ArrayList<>();
            for (String name : spot.photos) {
                if (bundledFiles.contains(name) && PhotoLicence.shippable(name)) out.add(name);
            }
            return out;
        }

        /** Fallback: the cached free-licence photos of the same subject, empty when the subject is not in the feed. */
        List<ClubPhotoFeed.Photo> commonsOf(ClubPhotoSpots.Spot spot) {
            List<ClubPhotoFeed.Photo> out = new ArrayList<>();
            if (spot.commonsTopic.isEmpty()) return out;
            for (List<ClubPhotoFeed.Photo> list : pool) {
                for (ClubPhotoFeed.Photo p : list) if (spot.commonsTopic.equals(p.topic)) out.add(p);
            }
            return out;
        }

        /** How many photos this spot can rotate through right now; 0 means the place is left out. */
        int setSize(ClubPhotoSpots.Spot spot) {
            List<String> files = bundledOf(spot);
            return files.isEmpty() ? commonsOf(spot).size() : files.size();
        }

        boolean assetExists(String path) {
            try (InputStream in = a.getAssets().open(path)) {
                return in != null;
            } catch (IOException | RuntimeException e) {
                return false;
            }
        }

        boolean motionAllowed() {
            try {
                return Settings.Global.getFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
            } catch (RuntimeException e) {
                return true;
            }
        }

        void restartTimer() {
            ui.removeCallbacks(tick);
            if (attached && spotCount > 1 && motionAllowed()) ui.postDelayed(tick, ROTATE_MS);
        }

        void advance(int step) {
            if (spotCount == 0) return;
            long day = System.currentTimeMillis() / 86_400_000L;
            for (int tries = 0; tries < ClubPhotoSpots.SPOTS.length; tries++) {
                pos += step;
                ClubPhotoSpots.Spot spot = ClubPhotoSpots.SPOTS[Math.floorMod(pos, ClubPhotoSpots.SPOTS.length)];
                int visit = Math.floorDiv(pos, ClubPhotoSpots.SPOTS.length);
                List<String> files = bundledOf(spot);
                List<ClubPhotoFeed.Photo> commons = files.isEmpty() ? commonsOf(spot) : new ArrayList<>();
                int size = files.isEmpty() ? commons.size() : files.size();
                if (size == 0) continue;
                int pick = (int) Math.floorMod(day + visit, (long) size);
                index = pos;
                shownCommons = files.isEmpty() ? commons.get(pick) : null;
                boolean germanCredit = "de".equals(
                        Locale.getDefault().getLanguage());
                String creditLine = shownCommons != null ? shownCommons.credit()
                        : germanCredit ? "Foto f\u00FCr Trequo bereitgestellt"
                                : "Photo supplied for Trequo";
                if (!spot.note.isEmpty()) creditLine = spot.note + "  ·  " + creditLine;
                kicker.setText(spot.label);
                credit.setText(creditLine);
                credit.setContentDescription(shownCommons != null
                        ? (germanCredit ? "Quelle: " : "Source: ")
                                + shownCommons.credit()
                                + (germanCredit
                                        ? ". \u00D6ffnet die Wikimedia-Commons-Seite."
                                        : ". Opens the Wikimedia Commons page.")
                        : germanCredit
                                ? "Foto f\u00FCr Trequo bereitgestellt. Keine Verbindung zum gezeigten Verein oder zur gezeigten Person."
                                : "Photo supplied for Trequo. Not affiliated with the club or the person shown.");
                counter.setText(counter.getContext().getString(R.string.ui_two_parts_slash,
                        String.valueOf(pick + 1), String.valueOf(size)));
                band.setContentDescription((germanCredit ? "Foto von " : "Photo of ")
                        + spot.subject + ". " + creditLine
                        + (germanCredit
                                ? " Doppelt tippen f\u00FCr das n\u00E4chste Foto."
                                : " Double tap for the next photo."));
                credit.setClickable(shownCommons != null);
                final String file = files.isEmpty() ? null : files.get(pick);
                final ClubPhotoFeed.Photo commonsPhoto = shownCommons;
                final int my = ++token;
                IO.execute(() -> {
                    final Bitmap bmp = file != null
                            ? loadAsset(a, ClubPhotoSpots.assetPath(file))
                            : loadBitmap(a, dir, commonsPhoto.imageUrl);
                    if (bmp == null) return;
                    ui.post(() -> {
                        if (my != token) return;
                        ImageView in = showingFront ? back : front, out = showingFront ? front : back;
                        in.setImageBitmap(bmp);
                        if (motionAllowed()) {
                            in.animate().alpha(1f).setDuration(MotionTokens.SWEEP_MS).start();
                            out.animate().alpha(0f).setDuration(MotionTokens.SWEEP_MS).start();
                        } else {
                            in.setAlpha(1f);
                            out.setAlpha(0f);
                        }
                        showingFront = !showingFront;
                    });
                });
                return;
            }
        }

        void openSource() {
            if (shownCommons == null) return;
            String url = shownCommons.pageUrl;
            if (!ClubPhotoFeed.hostIs(url, ClubPhotoFeed.API_HOST)) return;
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (RuntimeException ignored) {
                // no browser available: the credit text still names the author and licence
            }
        }
    }

    /** A photo bundled in the APK; null when the file is missing or unreadable, so the place simply falls back. */
    static Bitmap loadAsset(Context c, String path) {
        try (InputStream in = c.getAssets().open(path)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            int sample = PhotoDecode.sampleSize(o.outWidth, o.outHeight,
                    PhotoDecode.BAND_W, PhotoDecode.BAND_H);
            try (InputStream again = c.getAssets().open(path)) {
                BitmapFactory.Options real = new BitmapFactory.Options();
                real.inSampleSize = sample;
                return BitmapFactory.decodeStream(again, null, real);
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Disk-cached, host-checked, size-capped image fetch. Returns null on any failure. */
    static Bitmap loadBitmap(Context c, File dir, String url) {
        if (!ClubPhotoFeed.hostIs(url, ClubPhotoFeed.IMAGE_HOST)) return null;
        // Audit C-22: 32-bit hashCode collisions served the wrong photo
        // forever. SHA-256 of the URL is the cache key.
        File f = new File(dir, "img-" + sha256Hex(url) + ".jpg");
        try {
            if (!f.isFile()) {
                if (!dir.isDirectory() && !dir.mkdirs()) return null;
                byte[] bytes = download(url);
                if (bytes == null) return null;
                File tmp = new File(dir, f.getName() + ".part");
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) { out.write(bytes); }
                if (!tmp.renameTo(f)) { tmp.delete(); return null; }
                trimCache(dir, 40);
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int sample = PhotoDecode.sampleSize(o.outWidth, o.outHeight,
                    PhotoDecode.BAND_W, PhotoDecode.BAND_H);
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
            if (b == null) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
            return b;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }

    private static byte[] download(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setRequestProperty("User-Agent", UrlConnectionHttpGet.USER_AGENT);
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            // a redirect to another host would have been followed by HttpURLConnection only within the same protocol; re-check the final host
            if (!ClubPhotoFeed.hostIs(conn.getURL().toString(), ClubPhotoFeed.IMAGE_HOST)) return null;
            String type = conn.getContentType();
            if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("image/jpeg")) return null;
            try (InputStream in = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_IMAGE_BYTES) return null;
                }
                return out.toByteArray();
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void trimCache(File dir, int keep) {
        File[] files = dir.listFiles((d, n) -> n.startsWith("img-"));
        if (files == null || files.length <= keep) return;
        java.util.Arrays.sort(files, (x, y) -> Long.compare(x.lastModified(), y.lastModified()));
        for (int i = 0; i < files.length - keep; i++) {
            //noinspection ResultOfMethodCallIgnored
            files[i].delete();
        }
    }
}
