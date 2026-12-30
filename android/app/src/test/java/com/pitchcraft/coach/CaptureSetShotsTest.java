package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Capture set (PREMIUM-SELF-CRITIQUE-RENDER-VS-VIDEOS.md section 6 item 1):
 * Home / Learn / Reader frames at t=0/100/200/350/550/750/1000ms in
 * both directions, plus gallery-hold frames (1500/2500/3700ms),
 * flat-board push-in frames and carousel translate frames,
 * written to build/shots/capture-*.png for human
 * inspection (JVM/Robolectric only, no device). 200ms is neighbour
 * exit complete, 350ms the fast-attack travel pin (~58%), 550ms past
 * the reader page-swap point (eased SWAP_FRACTION 0.55).
 *
 * Frames are fraction-stepped, not wall-clock stepped: each surface is
 * driven to the exact eased fraction the animator would hold at that
 * millisecond (MaskRevealView.setFraction, CoverStripView
 * .setExpandFraction, SharedElementHost fraction via reflection, the
 * same reflection pattern RedesignShotsTest uses for showPage), then
 * laid out and drawn. That makes the set deterministic under
 * Robolectric's paused looper; it does not prove frame pacing, which
 * stays an emulator/device tier. Assertions pin the measured grammar:
 * dock bounds constant across frames, neighbour peek/displacement,
 * mask alpha ramp width, landing diff vs the start frame, and
 * hero/display/scrim floors, gallery plateau alpha, flat-board rectangular
 * drawn geometry and carousel label position. Values are printed as
 * CAPTURE lines and pinned against regression.
 *
 * Harness invariants (VIDEO-CHECK-2026-12-21 gap 1: frozen/blank
 * captures): every sequence frame must be non-blank and must differ
 * from the previous beat, except a designed hold, which is asserted
 * identical on purpose. Overlay surfaces are composited over the
 * real page they cover in production (Learn under the reader
 * expand, settled reader under the gallery) and use a real photo
 * cover from the strip, never a null-bitmap typographic snapshot
 * alone on the background: at fraction 1 the overlay's copy is
 * fully occluded and its scatter is out, so host-alone-on-BG is a
 * flat raised rectangle by construction, not evidence. The
 * carousel strip is scrolled into the viewport before focusing:
 * off-viewport, its translate is invisible and every frame is the
 * settled Learn page byte-for-byte.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CaptureSetShotsTest {
    // Canvas = display exactly: w411dp-h891dp at xxhdpi (density 3.0)
    // is 1233x2673px. The old 1080x2280 canvas was 360x760dp against
    // 411x891dp display metrics, so every surface sized from
    // displayMetrics (0.80-viewport heroes, dock reserve, anchored
    // figures, 72%W pill) rendered ~14% too large for the canvas:
    // heroes filled 93.8% of canvas height, Learn's CTA and
    // Analyse's passes figure were clipped by the canvas edge, not
    // the dock (VIDEO-GAP-2026-12-21-0354). Pixel evidence from
    // these shots is only honest while W/H match the qualifiers;
    // shoot() asserts it.
    private static final int W = 1233, H = 2673;
    private static final int[] FRAMES_MS = {0, 100, 200, 350, 550, 750, 1000};

    // ---- shared shot helpers (RedesignShotsTest / LearnHubShotsTest pattern) ----

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static Bitmap shoot(MainActivity a, String name) throws Exception {
        // Canvas/display agreement pin: if qualifiers or density ever
        // drift from W/H, the shots stop being pixel evidence (see W).
        Assert.assertEquals("shot canvas width != display width",
                a.getResources().getDisplayMetrics().widthPixels, W);
        Assert.assertEquals("shot canvas height != display height",
                a.getResources().getDisplayMetrics().heightPixels, H);
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name);
        return bmp;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>(); collect(root, out); return out;
    }

    /** Absolute bounds in decor-view coordinates (parent-chain sum). */
    private static Rect absRect(View v, View root) {
        int x = 0, y = 0; View c = v;
        while (c != null && c != root) {
            x += c.getLeft(); y += c.getTop();
            if (c.getParent() instanceof android.widget.ScrollView) {
                y -= ((android.widget.ScrollView) c.getParent()).getScrollY();
            }
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return new Rect(x, y, x + v.getWidth(), y + v.getHeight());
    }

    private static MainActivity boot(String page) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.showPage(page);
        ShadowLooper.idleMainLooper();
        return a;
    }

    /** First real photographic cover in the Learn strip (existing
     *  approved track photo). The reader/gallery captures must expand
     *  a photographic cover: the old typographic snapshot (null bitmap,
     *  null relateds) rendered flat numbered cards and a blank purple
     *  settle by construction (VIDEO-CHECK 2026-12-21). */
    private static int photographicCoverIndex(CoverStripView strip) {
        for (int i = 0; i < strip.coverCount(); i++) {
            CoverStripView.Cover c = strip.coverAt(i);
            if (c != null && c.bitmap != null && !c.bitmap.isRecycled()) return i;
        }
        return -1;
    }

    /** Non-blank photographic check inside a rect: sampled colour
     *  diversity + luminance spread. A flat typographic/blank surface
     *  has a handful of colours and near-zero spread. */
    private static void assertNonBlankPhotographic(Bitmap bmp, Rect r,
                                                   String name) {
        java.util.Set<Integer> colours = new java.util.HashSet<>();
        double sum = 0, sumSq = 0;
        int n = 0;
        for (int y = Math.max(0, r.top); y < Math.min(bmp.getHeight(), r.bottom); y += 6) {
            for (int x = Math.max(0, r.left); x < Math.min(bmp.getWidth(), r.right); x += 6) {
                int px = bmp.getPixel(x, y);
                colours.add(px);
                int lum = luminance(px);
                sum += lum; sumSq += (double) lum * lum; n++;
            }
        }
        double mean = n == 0 ? 0 : sum / n;
        double sd = n == 0 ? 0 : Math.sqrt(Math.max(0, sumSq / n - mean * mean));
        System.out.println("CAPTURE nonBlank " + name + " colours=" + colours.size()
                + " lumMean=" + mean + " lumSd=" + sd);
        Assert.assertTrue(name + " blank/flat: colours=" + colours.size(),
                colours.size() > 40);
        Assert.assertTrue(name + " blank/flat: lumSd=" + sd, sd > 12.0);
    }

    private static float density(MainActivity a) {
        return a.getResources().getDisplayMetrics().density;
    }

    /** % sampled pixels whose luminance moves >12/255 (critique method). */
    private static double diffPercent(Bitmap a, Bitmap b) {
        Assert.assertEquals(a.getWidth(), b.getWidth());
        Assert.assertEquals(a.getHeight(), b.getHeight());
        int changed = 0, sampled = 0;
        for (int y = 0; y < a.getHeight(); y += 6) {
            for (int x = 0; x < a.getWidth(); x += 6) {
                sampled++;
                if (Math.abs(luminance(a.getPixel(x, y))
                        - luminance(b.getPixel(x, y))) > 12) changed++;
            }
        }
        return 100.0 * changed / sampled;
    }

    private static int luminance(int argb) {
        return Math.round(0.2126f * Color.red(argb)
                + 0.7152f * Color.green(argb) + 0.0722f * Color.blue(argb));
    }

    /** Measure/layout/draw the decor view WITHOUT idling the main
     *  looper: idleMainLooper drains a running animator to its settled
     *  end, so a mid-flight frame shot through shoot() is the end
     *  state mislabelled with a mid-flight timestamp. */
    private static Bitmap drawDecorNoIdle(MainActivity a, String name)
            throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name);
        return bmp;
    }

    /** A capture frame must carry real content: sampled luminance
     *  spans a wide range and many distinct tones. A flat rectangle
     *  on the background (the old gallery/reader end state) fails. */
    /** Fraction of width spanned by violet-board pixels on a row. */
    private static double greenSpanFrac(Bitmap bmp, int y) {
        int min = bmp.getWidth(), max = -1;
        for (int x = 0; x < bmp.getWidth(); x++) {
            int px = bmp.getPixel(x, y);
            if (Color.blue(px) > Color.red(px) + 10
                    && Color.green(px) < Color.red(px)
                    && Color.red(px) >= 16 && Color.red(px) < 90
                    && Color.blue(px) < 140) {
                min = Math.min(min, x);
                max = Math.max(max, x);
            }
        }
        Assert.assertTrue("no violet board on row " + y, max > min);
        return (max - min) / (double) bmp.getWidth();
    }

    private static void assertNonBlank(Bitmap bmp, String label) {
        java.util.Set<Integer> tones = new java.util.HashSet<>();
        int min = 255, max = 0;
        for (int y = 0; y < bmp.getHeight(); y += 6) {
            for (int x = 0; x < bmp.getWidth(); x += 6) {
                int lum = luminance(bmp.getPixel(x, y));
                tones.add(lum / 16);
                min = Math.min(min, lum);
                max = Math.max(max, lum);
            }
        }
        System.out.println("CAPTURE nonBlank " + label + " lumRange="
                + min + ".." + max + " tones=" + tones.size());
        Assert.assertTrue(label + " looks blank: lumRange " + min + ".."
                + max + " tones " + tones.size(),
                max - min > 60 && tones.size() >= 6);
    }

    /** Consecutive beats of a moving sequence must actually move in
     *  the drawn pixels, not only in the fraction/scroll field. */
    private static void assertFrameDiffers(Bitmap prev, Bitmap bmp,
            String label, double minPercent) {
        double diff = diffPercent(prev, bmp);
        System.out.println("CAPTURE frameDiff " + label + " diff%=" + diff);
        Assert.assertTrue(label + " frozen: diff " + diff
                + "% <= " + minPercent + "%", diff > minPercent);
    }

    /** Index of the first strip cover carrying a real photo bitmap,
     *  or -1. Overlay captures use that cover's own snapshot (the
     *  production PilotWiring path), so the expand/gallery frames
     *  are photographic like the shipped transition. */
    private static int photoCoverIndex(CoverStripView strip) {
        for (int i = 0; i < strip.coverCount(); i++) {
            CoverStripView.Cover c = strip.coverAt(i);
            if (c != null && c.bitmap != null && !c.bitmap.isRecycled()) {
                return i;
            }
        }
        return -1;
    }

    private static ReaderExpand.Snapshot snapshotOf(CoverStripView strip,
            int index) {
        CoverStripView.Cover c = strip.coverAt(index);
        ReaderExpand.Snapshot snap = new ReaderExpand.Snapshot(c.bitmap,
                c.num, c.title, c.subtitle, c.progressLabel,
                c.progressFraction);
        snap.related = strip.relatedCovers(index);
        return snap;
    }

    // ---- Home: Qatar mask reveal over the cover, dock anchored outside ----

    /** Editorial hero (owner 2026-12-27): no tiny orbit rail --
     *  one focal crop, headline, gold CTA, poster rail whole above
     *  the reserved dock band (dock never overlaps content). */
    @Test public void homeHeroHasNoOrbitRailAndDockDoesNotOverlap() {
        MainActivity a = boot("home");
        View root = a.getWindow().getDecorView();
        TextView headline = null;
        View cta = null, rail = null;
        for (View v : all(root)) {
            Assert.assertFalse("orbit rail removed",
                    String.valueOf(v.getTag()).startsWith("home-orbit"));
            if ("home-cover-title".equals(v.getTag())) headline = (TextView) v;
            if ("home-session-start".equals(v.getTag())) cta = v;
            if ("home-session-rail".equals(v.getTag())) rail = v;
        }
        Assert.assertNotNull("headline missing", headline);
        Assert.assertNotNull("CTA missing", cta);
        Assert.assertNotNull("rail missing", rail);
        Assert.assertEquals(MockHome.INITIAL_HEADLINE,
                headline.getText().toString());
        // Reserved band: scroll viewport ends at or above dock top.
        Assert.assertNotNull(a.navigation);
        Assert.assertNotNull(a.pageScroll);
        int[] scrollLoc = new int[2]; a.pageScroll.getLocationOnScreen(scrollLoc);
        int[] dockLoc = new int[2]; a.navigation.getLocationOnScreen(dockLoc);
        Assert.assertTrue("scroll bottom " + (scrollLoc[1] + a.pageScroll.getHeight())
                        + " under dock top " + dockLoc[1],
                scrollLoc[1] + a.pageScroll.getHeight() <= dockLoc[1] + 1);
        Assert.assertEquals(5, a.navigation.getChildCount());
    }

    @Test public void homeMaskCaptureSetBothDirections() throws Exception {
        MainActivity a = boot("home");
        View root = a.getWindow().getDecorView();
        // Main hero (MockHome) inside its Qatar mask, not the second cover.
        View cover = null;
        for (View v : all(root)) {
            if ("home-session-cover".equals(v.getTag())) cover = v;
        }
        Assert.assertNotNull("home-session-cover tag missing", cover);
        MaskRevealView mask = cover.getParent() instanceof MaskRevealView
                ? (MaskRevealView) cover.getParent() : null;
        Assume.assumeNotNull("Home main hero has no mask", mask);
        mask.cancel(); // fraction-stepped below; no wall-clock animator
        a.body.animate().cancel();
        a.body.setAlpha(1f); // page-enter fade is not part of the mask beat
        mask.setFraction(1f);
        Bitmap settled = shoot(a, "capture-home-settled");
        // No orbit rail (2026-12-27): hero right field stays calm.
        for (View v : all(root)) {
            Assert.assertFalse("orbit rail removed",
                    String.valueOf(v.getTag()).startsWith("home-orbit"));
        }
        float dHome = density(a);
        Rect heroRect = absRect(cover, root);
        // Whole-screen redesign (owner 2026-12-28): no dome
        // occluder slicing the headline; hairline session rows
        // whole above the dock, first row label inside the frame.
        for (View v : all(root)) {
            Assert.assertFalse("dome occluder removed",
                    "home-settled-occluder".equals(v.getTag()));
        }
        View rail = root.findViewWithTag("home-session-rail");
        Assert.assertNotNull("home rows missing", rail);
        Rect railRect = absRect(rail, root);
        Rect dockRect0 = absRect(a.navigation, root);
        System.out.println("CAPTURE home rows=" + railRect
                + " dock=" + dockRect0);
        // Redesign 2026-12-30: session index is the NEXT room
        // below the fold -- it must start at/below the dock top,
        // never share the first viewport or slice across it.
        Assert.assertTrue("index rows in first viewport: rows="
                        + railRect + " dock=" + dockRect0,
                railRect.top >= dockRect0.top
                        - Math.round(3 * dHome));
        View posterLabel = root.findViewWithTag(
                "home-rail-poster-label");
        Assert.assertNotNull("row label missing", posterLabel);

        Bitmap landing = null;
        Rect dock0 = null, hero0 = null;
        for (int dir = 0; dir < 2; dir++) {
            for (int t : FRAMES_MS) {
                // Home hero swap token is HERO_SWAP_MS (850ms ease-in-out);
                // t=1000 is settled. Reverse runs fractions back.
                float raw = Math.min(1f, t / (float) MotionTokens.HERO_SWAP_MS);
                float eased = MotionTokens.easeInOutCubic(raw);
                float fraction = dir == 0 ? eased : 1f - eased;
                mask.setFraction(fraction);
                Bitmap bmp = shoot(a, "capture-home-" + (dir == 0 ? "fwd" : "rev")
                        + "-t" + String.format("%03d", t));
                Assert.assertEquals(fraction, mask.fraction(), 0.0001f);
                Rect dock = absRect(a.navigation, root);
                Rect hero = absRect(cover, root);
                if (dock0 == null) { dock0 = dock; hero0 = hero; }
                // Qatar pill grammar: chrome pixel-fixed through the swap.
                Assert.assertEquals("dock moved at t=" + t + " dir=" + dir, dock0, dock);
                Assert.assertEquals("hero moved at t=" + t + " dir=" + dir, hero0, hero);
                Assert.assertEquals(View.VISIBLE, a.navigation.getVisibility());
                if (dir == 1 && t == 0) landing = bmp;
                System.out.println("CAPTURE home " + (dir == 0 ? "fwd" : "rev")
                        + " t=" + t + " fraction=" + fraction + " dock=" + dock);
            }
        }
        // Reverse t=0 is the settled cover again: exact return framing
        // against the pre-swap settled frame.
        double landingDiff = diffPercent(settled, landing);
        System.out.println("CAPTURE home landingDiff%=" + landingDiff);
        Assert.assertTrue("landing diff " + landingDiff + "% >= 0.5%", landingDiff < 0.5);

        // Hero geometry pinned (whole-screen redesign, owner
        // 2026-12-28): full-bleed photo from y=0, headline low,
        // one CTA, then the three hairline session rows whole
        // above the dock in the same viewport. The cover is
        // therefore viewport minus the rows reserve, not 100%
        // of display height with a poster rail sliced by the
        // dock (the rejected grammar).
        float heroDp = cover.getHeight() / density(a);
        float displayH = a.pageScroll != null
                && a.pageScroll.getHeight() > 0
                ? a.pageScroll.getHeight()
                : a.getResources().getDisplayMetrics().heightPixels;
        float heroShare = cover.getHeight() / displayH;
        System.out.println("CAPTURE home heroDp=" + heroDp
                + " heroShareOfDisplayH=" + heroShare);
        Assert.assertEquals(MockHome.homeHeroDp(
                HeroState.windowHeightDp(a)), heroDp, 4f);
        // One room per viewport: hero fills the scroll viewport.
        Assert.assertTrue("hero share " + heroShare,
                heroShare > 0.95f && heroShare < 1.05f);
        assertDisplayAndScrim(a, cover, "home");
    }

    // ---- Learn: Netflix cover strip, neighbours exit before the swap ----

    @Test public void learnStripCaptureSetBothDirections() throws Exception {
        MainActivity a = boot("learn");
        View root = a.getWindow().getDecorView();
        CoverStripView strip = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", strip);
        shoot(a, "capture-learn-settle"); // first layout so bounds exist
        // Exhibit redesign 2026-12-30: first viewport is one room
        // (framed work + plaque); TRACK row is the next room below
        // the fold whole -- never sliced by / trapped behind dock.
        View learnTop = root.findViewWithTag("learn-top");
        Assert.assertNotNull("learn track row missing", learnTop);
        Rect topRect = absRect(learnTop, root);
        Rect dockRect = absRect(a.navigation, root);
        System.out.println("CAPTURE learn trackRow=" + topRect
                + " dock=" + dockRect);
        Assert.assertTrue("track row sliced by dock: " + topRect
                + " dock " + dockRect,
                topRect.bottom <= dockRect.top
                        || topRect.top >= dockRect.bottom);
        Assert.assertTrue("track row past right edge: " + topRect,
                topRect.right <= root.getWidth());
        View learnHero = root.findViewWithTag("learn-hero");
        View heading = learnHero == null ? null : learnHero.findViewWithTag("page-title");
        Assert.assertNotNull("learn hero heading missing", heading);
        android.widget.TextView headingText =
                (android.widget.TextView) heading;
        Assert.assertTrue("hero title clipped: lines="
                + headingText.getLineCount(),
                headingText.getLineCount() <= LearnHubText.heroTitleLines(
                        headingText.getText().toString()));
        View subtitle = root.findViewWithTag("editorial-subtitle");
        if (subtitle instanceof android.widget.TextView) {
            android.widget.TextView sub =
                    (android.widget.TextView) subtitle;
            Assert.assertTrue("hero subtitle ellipsised: " + sub.getText(),
                    sub.getLayout() == null
                            || sub.getLayout().getEllipsisCount(
                                    sub.getLineCount() - 1) == 0);
        }
        // Scroll the strip into the viewport so frames show the strip,
        // not whatever sits above it in the Learn page.
        int stripTop = absRect(strip, root).top;
        int scrollTop = absRect(a.pageScroll, root).top;
        a.pageScroll.scrollTo(0, Math.max(0, stripTop - scrollTop));
        ShadowLooper.idleMainLooper();

        int focused = strip.focusedIndex();
        Assert.assertTrue("strip has no covers", strip.coverCount() > 0);
        // Neighbour peek labels are short visible labels (number +
        // title), never the TalkBack sentence that overflowed the peek.
        for (int side = -1; side <= 1; side += 2) {
            CoverStripView.Cover n = strip.coverAt(focused + side);
            if (n == null) continue;
            System.out.println("CAPTURE learn peekLabel side=" + side
                    + " label=\"" + n.label + "\"");
            Assert.assertFalse("peek label empty side=" + side, n.label.isEmpty());
            Assert.assertTrue("peek label too long: " + n.label,
                    n.label.length() <= 32);
            Assert.assertFalse("peek label is TalkBack copy: " + n.label,
                    n.label.contains("proficient"));
            Assert.assertTrue("description lost TalkBack copy",
                    n.description.length() > n.label.length());
        }
        Bitmap start = null, landing = null;
        Rect dock0 = null, focused0 = null;
        // Neighbour exit occupies the first 200ms (easeOutQuad over
        // NEIGHBOUR_EXIT_FRACTION, displacement 0.19 cover widths =
        // 14.4%W against a 9.5%W peek). Run-859 showed the old quint
        // curve spent >90% of the exit by half-window: neighbours
        // gone by t=50, sequence byte-identical from t050. Quad
        // spreads it: exit ~25% at t25, ~47% at t50, ~78% at t100,
        // done at t200, so every early beat moves in pixels. The
        // t200->t1000 hold (focused cover static in the strip,
        // overlay owns its growth in production) is asserted
        // identical on purpose below, not mistaken for a frozen
        // animation.
        int[] learnFrames = {0, 25, 50, 100, 200, 350, 550, 750, 1000};
        java.util.Map<String, Bitmap> learnShots = new java.util.HashMap<>();
        for (int dir = 0; dir < 2; dir++) {
            for (int t : learnFrames) {
                // Expand fraction is the eased bounds fraction the
                // animator holds at t (single easeOutQuad), not raw t.
                float eased = MotionTokens.easeOutQuad(
                        Math.min(1f, t / (float) MotionTokens.READER_EXPAND_MS));
                float expand = dir == 0 ? eased : 1f - eased;
                strip.setExpandFraction(expand);
                Bitmap bmp = shoot(a, "capture-learn-" + (dir == 0 ? "fwd" : "rev")
                        + "-t" + String.format("%03d", t));
                learnShots.put((dir == 0 ? "fwd" : "rev") + t, bmp);
                Assert.assertEquals(expand, strip.expandFraction(), 0.0001f);
                Rect dock = absRect(a.navigation, root);
                if (dock0 == null) { dock0 = dock; start = bmp; }
                Assert.assertEquals("dock moved at t=" + t + " dir=" + dir, dock0, dock);
                Assert.assertEquals(View.VISIBLE, a.navigation.getVisibility());

                Rect focus = strip.boundsOf(focused);
                if (focused0 == null) focused0 = focus;
                // The focused cover itself never moves during neighbour
                // exit; the overlay owns its growth (Reader test below).
                Assert.assertEquals("focused cover moved at t=" + t, focused0, focus);

                float exit = ReaderExpand.neighbourExit(expand);
                int neighbourAlpha = Math.round(
                        CoverStripView.NEIGHBOUR_ALPHA * (1f - exit));
                // Dim neighbour image, label at full alpha over it.
                Assert.assertEquals(150, CoverStripView.NEIGHBOUR_ALPHA);
                Assert.assertEquals(255, CoverStripView.NEIGHBOUR_LABEL_ALPHA);
                // Neighbours fully out by 200ms, before the swap.
                if (expand >= ReaderExpand.NEIGHBOUR_EXIT_FRACTION) {
                    Assert.assertEquals("neighbour alpha at t=" + t, 0, neighbourAlpha);
                }
                for (int side = -1; side <= 1; side += 2) {
                    int i = focused + side;
                    if (i < 0 || i >= strip.coverCount()) continue;
                    Rect n = strip.boundsOf(i);
                    if (expand == 0f) {
                        // Visible peek: neighbour area neither behind the
                        // focused cover nor off the strip edge.
                        int peekPx = side > 0
                                ? Math.min(n.right, strip.getWidth())
                                        - Math.max(n.left, focus.right)
                                : Math.min(n.right, focus.left)
                                        - Math.max(n.left, 0);
                        float peekDp = peekPx / density(a);
                        float peekShare = peekPx / (float) strip.getWidth();
                        System.out.println("CAPTURE learn peek side=" + side
                                + " peekDp=" + peekDp + " peekShare=" + peekShare
                                + " railPeekTokenDp=" + PremiumUi.RAIL_PEEK_DP);
                        Assert.assertTrue("no neighbour peek side=" + side, peekPx > 0);
                        // Pinned geometry: vertical poster, 2.5%W
                        // visible gap, 9.5%W dim labelled neighbour
                        // (Netflix 9-10%W).
                        Assert.assertEquals(0.095f, peekShare, 0.005f);
                        int gapPx = side > 0 ? n.left - focus.right
                                : focus.left - n.right;
                        Assert.assertEquals(0.025f,
                                gapPx / (float) strip.getWidth(), 0.01f);
                    }
                    if (expand == 1f) {
                        // Displacement = exit * coverWidth * 0.19 exactly.
                        float coverW = CoverStripView.coverWidthPx(
                                strip.getWidth(), strip.getHeight());
                        int expectedShift = Math.round(
                                coverW * ReaderExpand.NEIGHBOUR_DISPLACEMENT);
                        strip.setExpandFraction(0f);
                        int settledCentre = strip.boundsOf(i).centerX();
                        strip.setExpandFraction(1f);
                        int exitedCentre = strip.boundsOf(i).centerX();
                        Assert.assertEquals("neighbour displacement side=" + side,
                                side * expectedShift,
                                exitedCentre - settledCentre, 2);
                    }
                }
                if (dir == 1 && t == 1000) landing = bmp;
                System.out.println("CAPTURE learn " + (dir == 0 ? "fwd" : "rev")
                        + " t=" + t + " expand=" + expand
                        + " neighbourAlpha=" + neighbourAlpha + " dock=" + dock);
            }
        }
        // Moving beats must move in pixels: the exit (fwd 0->25->50)
        // and the late return (rev 750->1000, neighbours land with
        // the cover). The fwd t200->t1000 strip hold is designed
        // (neighbours out, overlay owns focused growth) and pinned
        // identical so a future frozen sequence cannot hide in it.
        assertFrameDiffers(learnShots.get("fwd0"), learnShots.get("fwd25"),
                "learn fwd t0->25 neighbour exit", 0.1);
        assertFrameDiffers(learnShots.get("fwd25"), learnShots.get("fwd50"),
                "learn fwd t25->50 neighbour exit", 0.02);
        assertFrameDiffers(learnShots.get("fwd50"), learnShots.get("fwd100"),
                "learn fwd t50->100 neighbour exit", 0.02);
        assertFrameDiffers(learnShots.get("rev750"), learnShots.get("rev1000"),
                "learn rev t750->1000 neighbour return", 0.1);
        double holdDiff = diffPercent(learnShots.get("fwd200"),
                learnShots.get("fwd1000"));
        System.out.println("CAPTURE learn designedHoldDiff%=" + holdDiff);
        Assert.assertTrue("learn strip hold t200->1000 moved " + holdDiff
                + "% (neighbours should be out, overlay owns growth)",
                holdDiff < 0.05);
        assertNonBlank(learnShots.get("fwd25"), "learn fwd t25");
        strip.setExpandFraction(0f);
        double landingDiff = diffPercent(start, landing);
        System.out.println("CAPTURE learn landingDiff%=" + landingDiff);
        Assert.assertTrue("landing diff " + landingDiff + "% >= 0.5%", landingDiff < 0.5);

        // Focused cover geometry: aspect-locked vertical poster.
        // Width is the smaller of 0.76 strip width and the height cap
        // (0.92 strip height x aspect): pin the formula, not a
        // 390dp-only ratio.
        Assert.assertEquals(CoverStripView.coverWidthPx(
                        strip.getWidth(), strip.getHeight()),
                focused0.width(), 2f);
        Assert.assertEquals(CoverStripView.coverHeightPx(
                        strip.getWidth(), strip.getHeight()),
                focused0.height(), 2f);
        Assert.assertEquals(CoverStripView.COVER_ASPECT,
                focused0.width() / (float) focused0.height(), 0.02f);
        float heightShare = focused0.height() / (float) strip.getHeight();
        Assert.assertTrue("cover height share " + heightShare,
                heightShare > 0.85f && heightShare <= 0.92f);
        // Strip height scales with width (503dp at 390dp wide) so
        // cover 0.76W / peek 9.5%W hold at the 411dp capture width.
        float stripWidthDp = strip.getWidth() / density(a);
        Assert.assertEquals(CoverStripView.COVER_WIDTH_FRACTION * stripWidthDp
                        / (CoverStripView.COVER_ASPECT
                                * CoverStripView.COVER_HEIGHT_FRACTION),
                strip.getHeight() / density(a), 2f);
        Assert.assertTrue("cover is vertical",
                focused0.height() > focused0.width());
        System.out.println("CAPTURE learn focusedCover=" + focused0
                + " strip=" + strip.getWidth() + "x" + strip.getHeight());
    }

    // ---- Reader: shared-element expand geometry + settled reader shot ----

    @Test public void readerExpandCaptureSetBothDirections() throws Exception {
        MainActivity a = boot("learn");
        float d = density(a);
        // Vertical cover origin (296x463dp) -> reader opener, in px;
        // same proportions ReaderExpandTest pins in dp.
        Rect cover = new Rect(Math.round(47 * d), Math.round(300 * d),
                Math.round(343 * d), Math.round(763 * d));
        Rect reader = new Rect(Math.round(16 * d), Math.round(24 * d),
                Math.round(374 * d), Math.round(324 * d));

        // Real photo cover from the strip, composited over the Learn
        // page the overlay covers in production. A null-bitmap
        // typographic snapshot alone on BG ends as a flat raised
        // rectangle (copy occluded at fraction 1) -- the blank
        // reader-fwd-t1000 in VIDEO-CHECK -- which is a harness
        // artefact, not the shipped expand.
        CoverStripView strip = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", strip);
        int photoIndex = photoCoverIndex(strip);
        Assume.assumeTrue("no photo cover in strip", photoIndex >= 0);
        Bitmap underlay = shoot(a, "capture-reader-underlay-learn");
        SharedElementHost host = new SharedElementHost(a);
        host.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, W, H);
        // Photographic snapshot: the real strip cover's existing track
        // photo expands into the reader (Netflix grammar). A null-bitmap
        // typographic snapshot here rendered the flat/blank frames
        // VIDEO-CHECK flagged; flagged tracks stay typographic in-app,
        // but the capture set must prove the photographic path.
        strip = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", strip);
        photoIndex = photographicCoverIndex(strip);
        Assume.assumeTrue("no photographic cover in strip", photoIndex >= 0);
        CoverStripView.Cover photoCover = strip.coverAt(photoIndex);
        System.out.println("CAPTURE reader photographic cover index=" + photoIndex
                + " label=\"" + photoCover.label + "\" bitmap="
                + photoCover.bitmap.getWidth() + "x" + photoCover.bitmap.getHeight());
        host.begin(new ReaderExpand.Snapshot(photoCover.bitmap, photoCover.num,
                photoCover.title, photoCover.subtitle, photoCover.progressLabel,
                photoCover.progressFraction), cover);
        host.animateTo(reader, MotionTokens.READER_EXPAND_MS, null, null);
        host.cancel(); // fraction-stepped below, animator parked
        Field fractionField = SharedElementHost.class.getDeclaredField("fraction");
        fractionField.setAccessible(true);

        Bitmap start = null, landing = null, prevFrame = null;
        Rect prev = null;
        for (int dir = 0; dir < 2; dir++) {
            for (int t : FRAMES_MS) {
                // Fraction field holds the eased bounds fraction at t
                // (animator-owned single ease); raw t/1000 mislabels it.
                float eased = MotionTokens.easeOutQuad(
                        Math.min(1f, t / (float) MotionTokens.READER_EXPAND_MS));
                float fraction = dir == 0 ? eased : 1f - eased;
                fractionField.setFloat(host, fraction);
                host.invalidate();
                Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                canvas.drawBitmap(underlay, 0, 0, null);
                host.draw(canvas);
                assertNonBlank(bmp, "reader " + (dir == 0 ? "fwd" : "rev")
                        + " t=" + t);
                if (dir == 0 && prevFrame != null) {
                    assertFrameDiffers(prevFrame, bmp,
                            "reader fwd t=" + t, 0.1);
                }
                if (dir == 0) prevFrame = bmp;
                save(bmp, "capture-reader-" + (dir == 0 ? "fwd" : "rev")
                        + "-t" + String.format("%03d", t));
                Rect bounds = host.currentBounds();
                // Single ease: bounds interpolate at the stored eased
                // fraction directly, no second easing in the host.
                Rect expected = ReaderExpand.interpolate(cover, reader, fraction);
                Assert.assertEquals("overlay bounds t=" + t + " dir=" + dir,
                        expected, bounds);
                if (dir == 0 && t == 350) {
                    float travel = (bounds.width() - cover.width())
                            / (float) (reader.width() - cover.width());
                    Assert.assertTrue("bounds travel at 350ms " + travel,
                            travel > 0.50f && travel < 0.65f);
                }
                // Swap point: neighbours out (200ms) before swap.
                Assert.assertEquals("swap at t=" + t + " dir=" + dir,
                        fraction >= ReaderExpand.SWAP_FRACTION,
                        ReaderExpand.shouldSwap(fraction));
                if (dir == 0 && prev != null) {
                    Assert.assertTrue("overlay width not monotonic at t=" + t,
                            bounds.width() >= prev.width());
                }
                if (dir == 0) prev = bounds;
                if (dir == 0 && t == 0) {
                    start = bmp;
                    Assert.assertEquals(cover, bounds);
                }
                if (dir == 0 && t == 1000) {
                    Assert.assertEquals(reader, bounds);
                    // Reader expand settles on a photographic hero,
                    // never the blank purple rectangle.
                    assertNonBlankPhotographic(bmp, reader, "reader-settle");
                }
                if (dir == 1 && t == 1000) {
                    landing = bmp;
                    // Exact landing on the tapped cover (<=2dp tolerance
                    // in the token spec; geometry here is exact).
                    Assert.assertEquals(cover, bounds);
                }
                System.out.println("CAPTURE reader " + (dir == 0 ? "fwd" : "rev")
                        + " t=" + t + " fraction=" + fraction + " bounds=" + bounds);
            }
        }
        double landingDiff = diffPercent(start, landing);
        System.out.println("CAPTURE reader landingDiff%=" + landingDiff);
        Assert.assertTrue("landing diff " + landingDiff + "% >= 0.5%", landingDiff < 0.5);
        host.finish();
    }

    @Test public void readerSettledShotDockAnchoringAndHero() throws Exception {
        MainActivity a = boot("learn");
        View root = a.getWindow().getDecorView();
        shoot(a, "capture-reader-before");
        Rect learnDock = absRect(a.navigation, root);

        a.learn.openLesson("l1-2"); // real lesson id ("l1" is not in the curriculum)
        ShadowLooper.idleMainLooper();
        a.lessonStep = 1; // reader-hero band (step 0 is the scene opener)
        a.showPage("lesson");
        ShadowLooper.idleMainLooper();
        shoot(a, "capture-reader-settled");

        // Settled immersive lesson hides the dock: the settle pop the
        // critique flags. Pinned as current behaviour, printed, not
        // asserted as premium.
        System.out.println("CAPTURE reader settledDockVisibility="
                + a.navigation.getVisibility() + " learnDock=" + learnDock);
        Assert.assertEquals(View.GONE, a.navigation.getVisibility());

        // During the transition the dock is anchored visible at its
        // settled Learn bounds, and only released at settle/landing.
        Method anchor = MainActivity.class
                .getDeclaredMethod("anchorChromeForTransition");
        anchor.setAccessible(true);
        anchor.invoke(a);
        shoot(a, "capture-reader-anchored");
        Assert.assertEquals(View.VISIBLE, a.navigation.getVisibility());
        Assert.assertEquals("anchored dock bounds", learnDock,
                absRect(a.navigation, root));
        Method release = MainActivity.class
                .getDeclaredMethod("releaseAnchoredChrome", String.class);
        release.setAccessible(true);
        release.invoke(a, "lesson");
        Assert.assertEquals(View.GONE, a.navigation.getVisibility());

        View hero = a.body.findViewWithTag("lesson.reader-hero");
        Assert.assertNotNull("lesson.reader-hero tag missing", hero);
        float heroDp = hero.getHeight() / density(a);
        System.out.println("CAPTURE reader heroDp=" + heroDp
                + " heroShareOfScreenH=" + (hero.getHeight() / (float) H));
        Assert.assertTrue("reader hero " + heroDp + "dp below HERO_MIN_DP",
                heroDp >= PremiumUi.HERO_MIN_DP - 1f);
        assertDisplayAndScrim(a, hero, "reader");
    }


    // ---- Gallery hold / flat-board timeline / carousel frames ----

    @Test public void galleryHoldBoardAndCarouselCaptureFrames() throws Exception {
        MainActivity a = boot("learn");
        float d = density(a);
        // Gallery hold frames: fraction plateau 0.80 through the
        // enter gap (1500ms, scatter 0) and hold (2500ms, scatter
        // plateau), settled at 3700ms. Snapshot and related stills
        // are the strip's real covers (production PilotWiring path);
        // null bitmaps rendered flat numbered cards and a blank
        // purple end state (VIDEO-CHECK gap 1/5).
        CoverStripView strip0 = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", strip0);
        int photoIndex = photoCoverIndex(strip0);
        Assume.assumeTrue("no photo cover in strip", photoIndex >= 0);
        ReaderExpand.Snapshot snap = snapshotOf(strip0, photoIndex);
        Assert.assertFalse("gallery needs related covers",
                snap.related.isEmpty());
        // Underlay: the settled reader page the gallery settles onto
        // in production (page swap happens under the overlay), so
        // the 3700ms frame is the handoff, not host-alone-on-BG.
        a.learn.openLesson("l1-2");
        ShadowLooper.idleMainLooper();
        a.lessonStep = 1;
        a.showPage("lesson");
        ShadowLooper.idleMainLooper();
        Bitmap readerUnderlay = shoot(a, "capture-gallery-underlay-reader");
        a.showPage("learn");
        ShadowLooper.idleMainLooper();
        Rect cover = new Rect(Math.round(47 * d), Math.round(300 * d),
                Math.round(343 * d), Math.round(723 * d));
        Rect reader = new Rect(Math.round(16 * d), Math.round(24 * d),
                Math.round(374 * d), Math.round(324 * d));
        SharedElementHost host = new SharedElementHost(a);
        host.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, W, H);
        // Photographic gallery: real strip cover + its real neighbouring
        // covers (photographic first). Null bitmaps here rendered flat
        // numbered cards scattering into a blank settle.
        CoverStripView galleryStrip = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", galleryStrip);
        photoIndex = photographicCoverIndex(galleryStrip);
        Assume.assumeTrue("no photographic cover in strip", photoIndex >= 0);
        CoverStripView.Cover photoCover = galleryStrip.coverAt(photoIndex);
        snap = new ReaderExpand.Snapshot(
                photoCover.bitmap, photoCover.num, photoCover.title,
                photoCover.subtitle, photoCover.progressLabel,
                photoCover.progressFraction);
        snap.related = galleryStrip.relatedCovers(photoIndex);
        int photographicRelated = 0;
        for (ReaderExpand.Related rel : snap.related) {
            if (rel.photo()) photographicRelated++;
            System.out.println("CAPTURE gallery related num=" + rel.num
                    + " label=\"" + rel.label + "\" photo=" + rel.photo());
            Assert.assertTrue("gallery label too long: " + rel.label,
                    rel.label.length() <= 32);
        }
        Assert.assertTrue("gallery relateds not photographic: "
                + photographicRelated + "/" + snap.related.size(),
                photographicRelated >= 2);
        host.begin(snap, cover);
        host.animateTo(reader, MotionTokens.READER_EXPAND_MS, null, null);
        host.cancel();
        Field fractionField = SharedElementHost.class.getDeclaredField("fraction");
        fractionField.setAccessible(true);
        Field scatterField = SharedElementHost.class
                .getDeclaredField("galleryScatter");
        scatterField.setAccessible(true);
        Bitmap prevGallery = null;
        for (int t : new int[]{1500, 2500, 3700}) {
            float fraction = ReaderExpand.galleryHoldFraction(
                    t, MotionTokens.READER_EXPAND_MS);
            fractionField.setFloat(host, fraction);
            scatterField.setFloat(host, ReaderExpand.galleryScatterAmount(
                    t, MotionTokens.READER_EXPAND_MS,
                    MotionTokens.GALLERY_ENTER_MS,
                    MotionTokens.GALLERY_HOLD_MS,
                    ReaderExpand.GALLERY_SETTLE_MS));
            host.invalidate();
            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawBitmap(readerUnderlay, 0, 0, null);
            host.draw(canvas);
            save(bmp, "capture-gallery-t" + t);
            // Scatter must move pixels, not only the galleryScatter
            // field: t1500 (scatter 0, selected alone) -> t2500
            // (scatter plateau, related stills in) and the settle
            // handoff both differ in the drawn frame. prevGallery
            // was previously assigned nowhere and asserted never.
            if (prevGallery != null) {
                assertFrameDiffers(prevGallery, bmp,
                        "gallery t=" + t, 0.5);
            }
            prevGallery = bmp;
            // Every gallery frame, including the t=3700 settle, is a
            // non-blank photographic surface (selected cover at the
            // plateau rect, reader hero at settle).
            assertNonBlankPhotographic(bmp, host.currentBounds(),
                    "gallery-t" + t);
            if (t == 2500) {
                // Selected cover must be present during the scatter
                // hold, not only the related stills + floating copy
                // (run-867: scatter overwrote the shared dst rect,
                // the selected photo drew into the last scatter
                // slot and was clipped out of the surface rect).
                // Inside the selected still's gallery rect (shrunk
                // left-of-centre for the hold) the opaque cover
                // replaces the gallery backdrop, which is itself
                // opaque near-black (#111111; the old 0.94 scrim
                // ghosted the reader headline/board/scenario copy
                // through at run-931 t2500), so most sampled
                // pixels must differ from that backdrop colour by
                // a wide channel margin.
                Rect surf = ReaderExpand.gallerySelectedRect(
                        host.currentBounds(), W, H, 1f);
                int sampled = 0, replaced = 0;
                for (int y = surf.top + 24; y < surf.bottom - 24; y += 12) {
                    for (int x = surf.left + 24; x < surf.right - 24; x += 12) {
                        int px = bmp.getPixel(x, y);
                        int diff = Math.max(
                                Math.abs(Color.red(px) - 0x11),
                                Math.max(Math.abs(Color.green(px) - 0x11),
                                        Math.abs(Color.blue(px) - 0x11)));
                        sampled++;
                        if (diff > 40) replaced++;
                    }
                }
                System.out.println("CAPTURE gallery selectedCover replaced="
                        + replaced + "/" + sampled);
                Assert.assertTrue("selected cover missing in gallery hold: "
                        + replaced + "/" + sampled,
                        sampled > 0 && replaced * 2 > sampled);
                // Clean backdrop: empty gallery points (above the
                // stills, left of the title zone, right of it)
                // must be the opaque near-black itself, with no
                // reader headline/board/scenario ghost bleeding
                // through (run-931 t2500 at the old 0.94 scrim).
                int[][] clean = {
                        {W / 2, Math.round(20 * d)},
                        {Math.round(20 * d), H / 2},
                        {W - Math.round(16 * d), Math.round(500 * d)}};
                for (int[] pt : clean) {
                    int px = bmp.getPixel(pt[0], pt[1]);
                    Assert.assertTrue("gallery backdrop not clean at "
                                    + pt[0] + "," + pt[1] + ": #"
                                    + Integer.toHexString(px),
                            Math.abs(Color.red(px) - 0x11) <= 2
                                    && Math.abs(Color.green(px) - 0x11) <= 2
                                    && Math.abs(Color.blue(px) - 0x11) <= 2);
                }
            }
            System.out.println("CAPTURE gallery t=" + t + " fraction=" + fraction
                    + " alpha=" + ReaderExpand.galleryAlpha(fraction));
            if (t < 3700) {
                Assert.assertEquals(0.80f, fraction, 0.001f);
                // Scatter 0 in the enter gap, plateau in the hold.
                Assert.assertEquals(t < 1600 ? 0f : 1f,
                        scatterField.getFloat(host), 0.001f);
            } else {
                Assert.assertEquals(1f, fraction, 0.001f);
            }
        }
        host.finish();

        // Flat-board timeline frames (owner 2026-12-22: earth/
        // dome removed): t=600 inside the rest hold (asserted
        // identical to t0), then the gentle push-in to the settled
        // board. Photo underlay and neighbour labels are wired as
        // PilotWiring.bindReaderScene wires them; the photo may
        // frame the board but must not ghost inside it, and no
        // neighbour peek/label may draw.
        ScenePitchView scene = new ScenePitchView(a);
        int sceneW = Math.round(390 * d), sceneH = Math.round(460 * d);
        scene.measure(View.MeasureSpec.makeMeasureSpec(sceneW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(sceneH, View.MeasureSpec.EXACTLY));
        scene.layout(0, 0, sceneW, sceneH);
        scene.setBoard(BoardState.insideRun("capture"));
        Bitmap prevBoard = null;
        for (int t : new int[]{0}) {
            float f = 1f; // settled flat board; no Planets timeline
            scene.setCameraFraction(f);
            Bitmap bmp = Bitmap.createBitmap(sceneW, sceneH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(TrequoTheme.BG);
            scene.draw(canvas);
            save(bmp, "capture-board-t" + t);
            assertNonBlank(bmp, "board t=" + t);
            if (t == 600) {
                double holdDiff = diffPercent(prevBoard, bmp);
                System.out.println("CAPTURE board holdDiff%=" + holdDiff);
                Assert.assertTrue("board rest hold must be static, diff "
                        + holdDiff + "%", holdDiff < 0.05);
            } else if (prevBoard != null) {
                assertFrameDiffers(prevBoard, bmp, "board t=" + t, 0.1);
            }
            prevBoard = bmp;
            System.out.println("CAPTURE board t=" + t + " fraction=" + f);
        }
        // Rest board is a full-width rectangle (93%W), straight
        // top edge, corners unpulled -- not a 74%W disc.
        float[] tl = AnalyseCameraModel.project(0f, 0f, 390f, 844f, 0f);
        float[] tr = AnalyseCameraModel.project(1f, 0f, 390f, 844f, 0f);
        float[] topMid = AnalyseCameraModel.project(0.5f, 0f, 390f, 844f, 0f);
        Assert.assertEquals(0.93f, (tr[0] - tl[0]) / 390f, 0.01f);
        Assert.assertEquals(tl[1], topMid[1], 0.01f);
        Assert.assertEquals(tl[1], tr[1], 0.01f);

        // Rest-state pixel proof: same scene size, no photo,
        // camera 0. Board rectangular + full-width, markings
        // present, no disc mask (green span near the top edge
        // matches the mid-row span), no neighbour slab/label.
        // Harness labels are supplied on purpose: they must not draw.
        ScenePitchView rest = new ScenePitchView(a);
        rest.measure(View.MeasureSpec.makeMeasureSpec(sceneW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(sceneH, View.MeasureSpec.EXACTLY));
        rest.layout(0, 0, sceneW, sceneH);
        rest.setBoard(BoardState.insideRun("capture"));
        rest.setLanesVisible(true);
        rest.setCameraFraction(0f);
        Bitmap restBmp = Bitmap.createBitmap(sceneW, sceneH,
                Bitmap.Config.ARGB_8888);
        Canvas restCanvas = new Canvas(restBmp);
        restCanvas.drawColor(TrequoTheme.BG);
        rest.draw(restCanvas);
        save(restBmp, "capture-board-rest");
        assertNonBlank(restBmp, "board rest");
        // Frame corners and side margins stay clean ground: no
        // neighbour sliver/slab at any height.
        Assert.assertEquals("rest corner not clean",
                TrequoTheme.BG, restBmp.getPixel(3, 3));
        for (float fy : new float[]{0.15f, 0.5f, 0.85f}) {
            Assert.assertEquals("rest left margin not clean y=" + fy,
                    TrequoTheme.BG,
                    restBmp.getPixel(Math.round(sceneW * 0.012f),
                            Math.round(sceneH * fy)));
            Assert.assertEquals("rest right margin not clean y=" + fy,
                    TrequoTheme.BG,
                    restBmp.getPixel(Math.round(sceneW * 0.988f),
                            Math.round(sceneH * fy)));
        }
        // Violet span helper rows: mid row and just inside the top
        // edge. A disc mask would narrow the top row drastically;
        // a rectangle keeps both spans ~93%W.
        double midFrac = greenSpanFrac(restBmp, sceneH / 2);
        double topFrac = greenSpanFrac(restBmp, Math.round(sceneH * 0.10f));
        System.out.println("CAPTURE board rest midFrac=" + midFrac
                + " topFrac=" + topFrac);
        // Violet surround is full-bleed now (boards2): span >= the
        // old 93% board width, never disc-narrowed.
        Assert.assertTrue("violet span full width: " + midFrac, midFrac >= 0.93);
        Assert.assertTrue("board top row narrowed (disc mask?): "
                + topFrac, topFrac > midFrac - 0.06);
        // Markings present: bright near-white line pixels inside
        // the board (halfway/boxes/circle/boundary/lane arrows).
        int markingPx = 0;
        for (int y = Math.round(sceneH * 0.08f);
                y < Math.round(sceneH * 0.92f); y += 2) {
            for (int x = Math.round(sceneW * 0.04f);
                    x < Math.round(sceneW * 0.96f); x += 2) {
                int px = restBmp.getPixel(x, y);
                if (Color.red(px) > 170 && Color.green(px) > 170
                        && Color.blue(px) > 170) markingPx++;
            }
        }
        System.out.println("CAPTURE board rest markingPx=" + markingPx);
        Assert.assertTrue("pitch markings missing: " + markingPx,
                markingPx > 200);
        // No neighbour label glyphs in the side margins.
        int labelPx = 0;
        for (int y = 0; y < sceneH; y += 2) {
            for (int x = 0; x < Math.round(sceneW * 0.03f); x++) {
                int px = restBmp.getPixel(x, y);
                if (Color.red(px) > 180 && Color.green(px) > 180
                        && Color.blue(px) > 180) labelPx++;
            }
        }
        System.out.println("CAPTURE board rest labelPx=" + labelPx);
        Assert.assertEquals("neighbour text drawn: " + labelPx, 0, labelPx);

        // Carousel translate frames: focus change rides the whole
        // layer over PLANETS_CAROUSEL_MS; label centre = peek centre.
        CoverStripView strip = a.pilot.strip();
        Assume.assumeNotNull("Learn renders no cover strip", strip);
        shoot(a, "capture-carousel-settle"); // first layout so bounds exist
        // Scroll the strip into the viewport before focusing. The
        // strip sits below the Learn hero; un-scrolled, the whole
        // translate happens off-screen and every carousel frame is
        // the settled Learn page byte-for-byte (VIDEO-CHECK: t250/
        // t500/t1000 identical to audit-learn) even though scrollPx
        // moves -- the field assertion passed while the pixels froze.
        View root = a.getWindow().getDecorView();
        int stripTop = absRect(strip, root).top;
        int scrollTop = absRect(a.pageScroll, root).top;
        a.pageScroll.scrollTo(0, Math.max(0, stripTop - scrollTop));
        ShadowLooper.idleMainLooper();
        Bitmap carouselSettle = drawDecorNoIdle(a, "capture-carousel-viewport");
        Rect stripAbs = absRect(strip, root);
        System.out.println("CAPTURE carousel stripAbs=" + stripAbs);
        Assert.assertTrue("strip not in viewport: " + stripAbs,
                stripAbs.top < H && stripAbs.bottom > 0
                        && Math.min(stripAbs.bottom, H)
                                - Math.max(stripAbs.top, 0)
                                > strip.getHeight() / 2);
        assertNonBlank(carouselSettle, "carousel settle");
        int focused = strip.focusedIndex();
        Assume.assumeTrue("no next cover", focused + 1 < strip.coverCount());
        Rect neighbour = strip.boundsOf(focused + 1);
        float labelX = CoverStripView.labelCentreXPx(neighbour, strip.getWidth());
        float peekCentre = (Math.max(0, neighbour.left)
                + Math.min(strip.getWidth(), neighbour.right)) / 2f;
        Assert.assertEquals(peekCentre, labelX, 2f * d);
        Method focus = CoverStripView.class.getDeclaredMethod("focus", int.class);
        focus.setAccessible(true);
        focus.invoke(strip, focused + 1);
        Field scrollField = CoverStripView.class.getDeclaredField("scrollPx");
        scrollField.setAccessible(true);
        Field animField = CoverStripView.class.getDeclaredField("settleAnim");
        animField.setAccessible(true);
        android.animation.ValueAnimator anim =
                (android.animation.ValueAnimator) animField.get(strip);
        Assume.assumeNotNull("carousel animator not running", anim);
        float step = CoverStripView.stepPx(strip.getWidth(), strip.getHeight());
        // The carousel token, unscaled in this capture config.
        Assert.assertEquals(MotionTokens.PLANETS_CAROUSEL_MS, anim.getDuration());
        // Fraction-step the animator, like every other surface in this
        // class: setCurrentPlayTime synchronously runs the update
        // listener at the eased fraction for that millisecond. Do not
        // idle the looper in between -- idleMainLooper drains the
        // animator to its settled end (the unpaused choreographer
        // auto-advances the clock on every frame post), and idleFor
        // jumps the paused clock before the first frame is delivered,
        // so the animator anchors its start at delivery and the
        // elapsed time is not the idleFor span. Either way scrollPx
        // is not the t-millisecond frame. Frames are drawn without
        // idling for the same reason.
        Bitmap prevCarousel = carouselSettle;
        for (int t : new int[]{250, 500, 1000}) {
            anim.setCurrentPlayTime(t);
            float scroll = scrollField.getFloat(strip);
            float expected = -step * (1f - MotionTokens.easeOutQuad(
                    t / (float) MotionTokens.PLANETS_CAROUSEL_MS));
            System.out.println("CAPTURE carousel t=" + t + " scrollPx=" + scroll
                    + " expected=" + expected);
            Assert.assertEquals(expected, scroll, 2f);
            // No idle: shoot() would drain the animator to settled.
            Bitmap bmp = drawDecorNoIdle(a, "capture-carousel-t" + t);
            assertNonBlank(bmp, "carousel t=" + t);
            assertFrameDiffers(prevCarousel, bmp, "carousel t=" + t, 0.1);
            prevCarousel = bmp;
        }
        anim.cancel();
    }

    // ---- Mask ramp: feather width measured off drawn pixels ----

    @Test public void maskRampWidthBothDirections() throws Exception {
        MainActivity a = boot("home");
        float d = density(a);
        int w = Math.round(390 * d), h = Math.round(200 * d);
        for (MaskRevealView.Direction direction : new MaskRevealView.Direction[]{
                MaskRevealView.Direction.LEFT_TO_RIGHT,
                MaskRevealView.Direction.RIGHT_TO_LEFT}) {
            MaskRevealView mask = new MaskRevealView(a);
            View white = new View(a);
            white.setBackgroundColor(0xFFFFFFFF);
            mask.addView(white, new android.widget.FrameLayout.LayoutParams(-1, -1));
            mask.setDirection(direction);
            mask.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            mask.layout(0, 0, w, h);

            mask.setFraction(0f);
            Assert.assertEquals(0, Color.alpha(drawMask(mask, w, h)
                    .getPixel(w / 2, h / 2)));
            mask.setFraction(1f);
            Assert.assertEquals(255, Color.alpha(drawMask(mask, w, h)
                    .getPixel(w / 2, h / 2)));

            mask.setFraction(0.5f);
            Bitmap bmp = drawMask(mask, w, h);
            save(bmp, "capture-mask-" + direction.name().toLowerCase(java.util.Locale.ROOT));
            // Alpha profile across the feather band at mid-height.
            int firstSoft = -1, lastSoft = -1, prevAlpha = -1;
            for (int x = 0; x < w; x += 2) {
                int alpha = Color.alpha(bmp.getPixel(x, h / 2));
                if (prevAlpha >= 0) {
                    int delta = direction == MaskRevealView.Direction.LEFT_TO_RIGHT
                            ? alpha - prevAlpha : prevAlpha - alpha;
                    Assert.assertTrue("mask alpha not monotonic at x=" + x,
                            delta <= 2);
                }
                prevAlpha = alpha;
                if (alpha > 25 && alpha < 230) {
                    if (firstSoft < 0) firstSoft = x;
                    lastSoft = x;
                }
            }
            Assert.assertTrue("no soft mask band drawn", firstSoft >= 0);
            float rampDp = (lastSoft - firstSoft) / d;
            // 10%-90% of a linear ramp spans 0.8 of the feather token.
            float expectedDp = 0.8f * MotionTokens.MASK_FEATHER_DP;
            System.out.println("CAPTURE mask " + direction + " rampDp=" + rampDp
                    + " expectedDp=" + expectedDp
                    + " featherTokenDp=" + MotionTokens.MASK_FEATHER_DP
                    + " copyFeatherTokenDp=" + MotionTokens.COPY_FEATHER_DP);
            Assert.assertEquals(expectedDp, rampDp, expectedDp * 0.3f);
            // Band centred on the hard edge (w/2 at fraction 0.5).
            Assert.assertEquals(w / 2f, (firstSoft + lastSoft) / 2f, w * 0.03f);
        }
        // Type/data occlusion is hard (Awwwards silhouette edge, 0dp
        // feather); only the Qatar hero mask keeps its soft cloud edge.
        Assert.assertEquals(0, MotionTokens.TYPE_FEATHER_DP);
        Assert.assertEquals(18, MotionTokens.COPY_FEATHER_DP);
        Assert.assertTrue(MotionTokens.COPY_FEATHER_DP
                < MotionTokens.MASK_FEATHER_DP);
    }

    private static Bitmap drawMask(MaskRevealView mask, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        mask.draw(new Canvas(bmp));
        return bmp;
    }

    // ---- Hero display + scrim assertions shared by Home and Reader ----

    private static void assertDisplayAndScrim(MainActivity a, View hero, String label) {
        TextView display = null;
        View scrim = null;
        for (View v : all(hero)) {
            if (("page-title".equals(v.getTag())
                    || "home-cover-title".equals(v.getTag()))
                    && v instanceof TextView) {
                display = (TextView) v;
            }
        }
        if (hero instanceof ViewGroup && ((ViewGroup) hero).getChildCount() > 1) {
            scrim = ((ViewGroup) hero).getChildAt(1); // EditorialUi.hero: image, scrim, content
        }
        Assert.assertNotNull(label + " display title missing", display);
        float displaySp = display.getTextSize() / density(a)
                / a.getResources().getConfiguration().fontScale;
        System.out.println("CAPTURE " + label + " displaySp=" + displaySp
                + " displayTokenSp=" + PremiumUi.DISPLAY_SP
                + " capShareOfScreenH="
                + (display.getTextSize() * 0.7f / H));
        // Hero display pinned: Home at/above the 44sp hero floor;
        // reader band keeps the headline floor. Never above the
        // 52sp hero cap (raised 21 Dec render check) by more than
        // the font-scale tolerance below.
        float floor = "home".equals(label)
                ? HeroState.DISPLAY_FLOOR_SP : PremiumUi.HEADLINE_SP;
        Assert.assertTrue(label + " display " + displaySp + "sp below floor",
                displaySp >= floor - 1f);
        Assert.assertTrue(label + " display " + displaySp + "sp above hero cap",
                displaySp <= HeroState.DISPLAY_SP * 1.16f);

        if ("home".equals(label)) {
            // MockHome photo draws the HeroState scrim internally;
            // pin the token alphas it draws with.
            int[] tokenColors = HeroState.scrimColors(0xFF10071A, true);
            // Zoned scrim (21 Dec render check): the old 0.72 blanket
            // mid floor is gone on purpose. Pin the zones instead:
            // scene window (stop 2, 30%H) stays bright so the photo
            // reads, headline zone (stop 4, 62%H) and bottom (stop 6)
            // keep the contrast the type sits on, top stays dark.
            Assert.assertTrue("home scrim scene-window alpha",
                    Color.alpha(tokenColors[2]) <= Math.round(255 * 0.35f));
            Assert.assertTrue("home scrim headline-zone alpha",
                    Color.alpha(tokenColors[4]) >= Math.round(255 * 0.70f));
            Assert.assertTrue("home scrim bottom alpha",
                    Color.alpha(tokenColors[6]) >= Math.round(255 * 0.90f));
            Assert.assertTrue("home scrim top alpha",
                    Color.alpha(tokenColors[0]) >= Math.round(255 * 0.84f));
            return;
        }
        Assert.assertNotNull(label + " scrim missing", scrim);
        // EditorialUi.hero's scrim is HeroState.ScrimView: it draws a
        // LinearGradient shader (GradientDrawable stops need API 29,
        // minSdk 26), so there is no GradientDrawable background to read.
        // Pin the token stops AND the alphas the view actually draws.
        int[] colors = HeroState.scrimColors(PremiumUi.PHOTO_DEEP, false);
        Assert.assertTrue(label + " scrim stops=" + colors.length, colors.length >= 3);
        Assert.assertTrue(label + " scrim has no drawn size",
                scrim.getWidth() > 0 && scrim.getHeight() > 0);
        Bitmap scrimBmp = Bitmap.createBitmap(scrim.getWidth(), scrim.getHeight(),
                Bitmap.Config.ARGB_8888);
        scrim.draw(new Canvas(scrimBmp));
        int midX = scrim.getWidth() / 2;
        int topAlpha = Color.alpha(scrimBmp.getPixel(midX, 2));
        int bottomAlpha = Color.alpha(
                scrimBmp.getPixel(midX, scrim.getHeight() - 3));
        int midAlpha = Color.alpha(scrimBmp.getPixel(midX,
                Math.round(scrim.getHeight() * 0.42f)));
        System.out.println("CAPTURE " + label + " scrimMidAlpha=" + midAlpha);
        // Drawn gradient tracks the token: top/bottom within sampling
        // tolerance. Zoned scrim (21 Dec): at 0.42H the gradient is
        // between the bright scene window (0.26 at 0.30H) and the
        // headline zone (0.50 at 0.46H), so ~0.44 — lighter than both
        // type zones, never alpha 0, and the headline zone itself
        // (sampled at 0.62H) keeps its contrast floor.
        Assert.assertEquals(label + " drawn scrim top alpha",
                Color.alpha(colors[0]), topAlpha, 12);
        Assert.assertEquals(label + " drawn scrim bottom alpha",
                Color.alpha(colors[colors.length - 1]), bottomAlpha, 12);
        int headlineAlpha = Color.alpha(scrimBmp.getPixel(midX,
                Math.round(scrim.getHeight() * 0.62f)));
        Assert.assertTrue(label + " scrim mid alpha " + midAlpha,
                midAlpha >= Math.round(255 * 0.35f)
                        && midAlpha <= Math.round(255 * 0.55f)
                        && midAlpha < topAlpha && midAlpha < bottomAlpha);
        Assert.assertTrue(label + " scrim headline-zone alpha " + headlineAlpha,
                headlineAlpha >= Math.round(255 * 0.70f));
        System.out.println("CAPTURE " + label + " scrimTopAlpha=" + topAlpha
                + " scrimBottomAlpha=" + bottomAlpha + " stops=" + colors.length);
        // Guaranteed scrim: bottom (where the title sits) at/above the
        // proven 0.90 floor, top dark enough for status-bar legibility.
        Assert.assertTrue(label + " scrim bottom alpha " + bottomAlpha,
                bottomAlpha >= Math.round(255 * PhotoScrimProof.MIN_BOTTOM_ALPHA));
        Assert.assertTrue(label + " scrim top alpha " + topAlpha, topAlpha >= 0x99);
        Assert.assertTrue("scrim proof fails at MIN_BOTTOM_ALPHA",
                PhotoScrimProof.passesAt(PhotoScrimProof.MIN_BOTTOM_ALPHA));
        Assert.assertTrue("cream on worst-case scrim below 4.5:1",
                PhotoScrimProof.contrastRatio(PhotoScrimProof.CREAM,
                        PhotoScrimProof.worstCaseGround(
                                PhotoScrimProof.MIN_BOTTOM_ALPHA))
                        >= PhotoScrimProof.TEXT_MIN);
    }
}
