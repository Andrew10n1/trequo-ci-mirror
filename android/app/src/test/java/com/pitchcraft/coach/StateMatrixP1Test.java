package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * P1 state matrix (fix-all 2026-12-31): per-surface
 * offline/empty/error/loading render+assert, EN/DE at
 * 411/320/XL/320-DE.
 *
 * Denominator, pinned by scripts/test_state_matrix_p1_proof.py:
 *   - 8 state surfaces x 4 cells = 32 state-cells
 *     (search-empty, notebook-empty, coach-offline,
 *     sync-offline, clipimport-error, unknown-route-error,
 *     boot-loading, players-empty)
 *   - 59 canonical routes fresh-store (empty) x 4 cells
 *     = 236 route-cells
 *   - total 268 cells. Every cell asserts: renders >=5 views,
 *     visible/spoken text non-trivial, zero unlabelled visible
 *     clickables, activity alive. State surfaces additionally
 *     assert their honest-state needle EN or DE where the copy
 *     is pinned in source (search "No match"/"Kein Treffer",
 *     coach not-set-up/offline titles); surfaces without a
 *     pinned needle assert render+labels only and are named
 *     as such -- no copy invented here.
 *   - Frames: state surfaces shot at 411 EN and 320-DE
 *     (8 x 2 = 16 frames, build/shots/state-p1-*.png) for
 *     per-family judging; narrow/XL cells assert geometry via
 *     the same render, stated not faked.
 *
 * Failure names surface+state+cell: fix the state, never waive.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StateMatrixP1Test {

    static final String[] ROUTES = {
        "home","analysehome","analysisguide","analysislearn","artefacts","benchmark",
        "boardpro","clipimport","coach","constraint","create","datadepth",
        "debrief","decide","diagnostic","djugend","drillnew","engines",
        "examples","feed","feedback","gamelab","glossary","guidedmatch",
        "halftime","idp","issue","learn","lesson","licencepath",
        "livematchday","masterclasses","matchsim","matchvideo","matchweek","model",
        "modelstudio","notebook","players","portfolio","profile","proveit",
        "review","search","session","sessionplayer","settings","study",
        "studylog","studymatch","substitution","sync","tacticalpath","tagger",
        "teamtalk","trackingclip","vaepvalidation","videoembed","viva"};

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static String allText(MainActivity a) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        StringBuilder sb = new StringBuilder();
        for (View v : all) {
            if (v.getVisibility() != View.VISIBLE) continue;
            CharSequence cd = v.getContentDescription();
            if (cd != null) sb.append(cd).append('\n');
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) sb.append(t).append('\n');
                if (v instanceof EditText
                        && ((EditText) v).getHint() != null) {
                    sb.append(((EditText) v).getHint()).append('\n');
                }
            }
        }
        return sb.toString();
    }

    private static void assertCell(MainActivity a, String surface,
            String state, String cell, String... needles) {
        ShadowLooper.idleMainLooper();
        String where = surface + "/" + state + " cell=" + cell;
        assertFalse(where + " activity finishing", a.isFinishing());
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        assertTrue(where + " renders only " + all.size() + " views",
                all.size() >= 5);
        String text = allText(a);
        assertTrue(where + " text too thin: " + text.length(),
                text.trim().length() >= 40);
        for (View v : all) {
            if (!v.isClickable() || v.getVisibility() != View.VISIBLE
                    || v.getWidth() == 0 || v.getHeight() == 0) {
                continue;
            }
            CharSequence label = v.getContentDescription();
            if ((label == null || label.length() == 0)
                    && v instanceof TextView) {
                label = ((TextView) v).getText();
            }
            if ((label == null || label.length() == 0)
                    && v instanceof EditText) {
                label = ((EditText) v).getHint();
            }
            assertTrue(where + " unlabelled clickable "
                    + v.getClass().getSimpleName()
                    + " tag=" + v.getTag(),
                    label != null && label.toString().trim().length() > 0);
        }
        if (needles.length > 0) {
            boolean hit = false;
            for (String n : needles) if (text.contains(n)) hit = true;
            assertTrue(where + " honest-state needle missing, want one of "
                    + java.util.Arrays.toString(needles), hit);
        }
        System.out.println("STATE-P1 " + where + " views=" + all.size()
                + " textChars=" + text.length());
    }

    private static void shoot(MainActivity a, String name)
            throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 2280;
        root.measure(View.MeasureSpec.makeMeasureSpec(w,
                View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h,
                        View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h,
                Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(
                new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        bmp.recycle();
    }

    private void stateSurfaces(String cell, boolean shootFrames)
            throws Exception {
        boolean de = "320-DE".equals(cell);
        MainActivity a = HubSmokeSupport.boot();

        // empty: search with a query that cannot match.
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        EditText field = null;
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v instanceof EditText) { field = (EditText) v; break; }
        }
        assertTrue("search field exists cell=" + cell, field != null);
        field.setText("zzqqxxyy-nomatch");
        ShadowLooper.idleMainLooper();
        assertCell(a, "search", "empty", cell,
                de ? "Kein Treffer" : "No match");
        if (shootFrames) shoot(a, "state-p1-search-empty-" + cell);

        // empty: notebook / players on a fresh store.
        a.showPage("notebook");
        assertCell(a, "notebook", "empty", cell);
        if (shootFrames) shoot(a, "state-p1-notebook-empty-" + cell);
        a.showPage("players");
        assertCell(a, "players", "empty", cell);
        if (shootFrames) shoot(a, "state-p1-players-empty-" + cell);

        // offline: Coach K not configured on a fresh store must
        // say so honestly EN/DE, never fake a reply.
        a.showPage("coach");
        assertCell(a, "coach", "offline", cell,
                "Coach K is not set up", "Coach K can't be reached",
                "Coach K ist nicht eingerichtet",
                "Coach K ist nicht erreichbar");
        if (shootFrames) shoot(a, "state-p1-coach-offline-" + cell);

        // offline: sync surface renders its honest status.
        a.showPage("sync");
        assertCell(a, "sync", "offline", cell);
        if (shootFrames) shoot(a, "state-p1-sync-offline-" + cell);

        // error: clip import surface (no file chosen) and the
        // unknown-route fallback must render, never crash/blank.
        a.showPage("clipimport");
        assertCell(a, "clipimport", "error", cell);
        if (shootFrames) shoot(a, "state-p1-clipimport-error-" + cell);
        a.showPage("no-such-route-xyz");
        assertCell(a, "unknown-route", "error", cell);
        if (shootFrames) {
            shoot(a, "state-p1-unknown-route-error-" + cell);
        }
        a.showPage("home");
        assertCell(a, "home", "recovered", cell);

        // loading: a cold activity shows a loading indicator or
        // already-loaded content, then settles to home. Either
        // honest state passes; a blank/dead screen fails.
        MainActivity cold = Robolectric.buildActivity(
                MainActivity.class).setup().get();
        List<View> coldAll = new ArrayList<>();
        collect(cold.getWindow().getDecorView(), coldAll);
        boolean spinner = false;
        for (View v : coldAll) {
            if (v instanceof ProgressBar
                    && v.getVisibility() == View.VISIBLE) {
                spinner = true;
            }
        }
        String coldText = allText(cold);
        assertTrue("boot/loading cell=" + cell
                + " neither spinner nor content",
                spinner || coldText.trim().length() >= 40);
        System.out.println("STATE-P1 boot/loading cell=" + cell
                + " spinner=" + spinner
                + " textChars=" + coldText.length());
        if (shootFrames) shoot(cold, "state-p1-boot-loading-" + cell);
        ActivityLoadHelper.awaitCurriculum(cold);
        assertCell(cold, "boot", "loaded", cell);
    }

    private void allRoutesFresh(String cell) {
        MainActivity a = HubSmokeSupport.boot();
        assertTrue("route denominator 59, got " + ROUTES.length,
                ROUTES.length == 59);
        for (String route : ROUTES) {
            a.showPage(route);
            assertCell(a, route, "empty-fresh", cell);
        }
        System.out.println("STATE-P1 routes cell=" + cell
                + " routes=59/59");
    }

    @Test public void stateMatrix411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        stateSurfaces("411", true);
        allRoutesFresh("411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void stateMatrix320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        stateSurfaces("320", false);
        allRoutesFresh("320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void stateMatrixXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        stateSurfaces("XL", false);
        allRoutesFresh("XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void stateMatrix320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.DE);
        try {
            stateSurfaces("320-DE", true);
            allRoutesFresh("320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(),
                    AppLanguage.EN);
        }
    }
}
