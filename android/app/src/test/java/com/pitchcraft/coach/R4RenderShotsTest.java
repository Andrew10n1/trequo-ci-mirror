package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import android.os.Looper;
import static org.robolectric.Shadows.shadowOf;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** R4 render gate (temporary): Match Lab, Match Simulator, Profile and nav, before/after. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class R4RenderShotsTest {
    private static final int W = 1080, H = 2280;

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView s = findScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name + "-screen");
        ScrollView s = findScroll(root);
        if (s != null && s.getChildCount() > 0) {
            View c = s.getChildAt(0);
            c.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(c.getMeasuredHeight(), 9000);
            if (h > H) {
                c.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full);
                fc.drawColor(TrequoTheme.BG);
                c.draw(fc);
                save(full, name + "-full");
            }
        }
    }

    private static void page(MainActivity a, String p) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, p);
        ShadowLooper.idleMainLooper();
    }

    private static MainActivity activity() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        for (int i = 1; i <= 9; i++) a.store.put("quiz.l4-" + i, "2/5");
        return a;
    }

    @Test public void renderMatchLab() throws Exception {
        MainActivity a = activity();
        page(a, "matchlab");
        shoot(a, "r4-matchlab-10");
    }

    @Test public void renderProfile() throws Exception {
        MainActivity a = activity();
        page(a, "profile");
        shoot(a, "r4-profile-10");
    }

    @Test public void renderNavHome() throws Exception {
        MainActivity a = activity();
        page(a, "home");
        shoot(a, "r4-home-10");
    }

    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    @Test public void renderSimulator() throws Exception {
        MainActivity a = activity();
        page(a, "home");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(exposedModel(), "highPress", "training match",
                MatchSetup.GAME_STATE_LEVEL, 20261203L, 3);
        List<SimMoment> moments = engine.moments(setup);
        new MatchSimulatorScreen(a, a.body, engine, moments,
                engine.initial(setup), () -> { },
                (state, log, decisions) -> { }).render();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(a, "r4-sim-10");
    }

    private static View byTag(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = byTag(g.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** Kick-off plus four answered calls, so the score bug and bars have non-zero state. */
    @Test public void renderSimulatorMidMatch() throws Exception {
        MainActivity a = activity();
        page(a, "home");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(exposedModel(), "highPress", "training match",
                MatchSetup.GAME_STATE_LEVEL, 20261203L, 3);
        MatchSimulatorScreen screen = new MatchSimulatorScreen(a, a.body, engine,
                engine.moments(setup), engine.initial(setup), () -> { },
                (state, log, decisions) -> { });
        screen.render();
        for (int i = 0; i < 4; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            boolean picked = false;
            for (LinearLayout c : screen.optionCards()) {
                if (c.isEnabled()) { c.performClick(); picked = true; break; }
            }
            if (!picked) break;
            View decide = byTag(a.getWindow().getDecorView(), "sim.decide");
            if (decide == null) break;
            decide.performClick();
        }
        shadowOf(Looper.getMainLooper()).idle();
        shoot(a, "r4-sim-mid-10");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderNavHomeLargeText() throws Exception {
        MainActivity a = activity();
        page(a, "home");
        shoot(a, "r4-home-13");
    }
}
