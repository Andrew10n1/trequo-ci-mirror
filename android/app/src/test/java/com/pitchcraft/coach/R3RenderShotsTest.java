package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** R3 render gate (temporary): Decide, debrief and Coach K, before/after. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class R3RenderShotsTest {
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

    private static void shoot(View root, String name) throws Exception {
        ShadowLooper.idleMainLooper();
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

    private static void shoot(MainActivity a, String name) throws Exception {
        shoot(a.getWindow().getDecorView(), name);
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
        return a;
    }

    private static List<View> collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
        return out;
    }

    private static View findText(View v, String text) {
        for (View t : collect(v, TextView.class, new ArrayList<>())) {
            CharSequence cs = ((TextView) t).getText();
            if (cs != null && cs.toString().contains(text) && t.getVisibility() == View.VISIBLE) return t;
        }
        return null;
    }

    /** Choose the first cue rows, write a reason and lock the call in, so feedback is on screen. */
    private static void lockCall(MainActivity a) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.body;
        // R3 (13 Dec 2026): the cue and option rows are BroadcastUi rows on DecisionTrainerScreen;
        // read them by their content description (", ticked" / ", your call") instead of layout
        // position, so the shot shows the real answered state.
        View guided = findText(root, "Now try it guided");
        if (guided == null) guided = findText(root, "Continue");
        if (guided != null) { guided.performClick(); ShadowLooper.idleMainLooper(); }
        View cue = null, option = null;
        for (View v : collect(root, View.class, new ArrayList<>())) {
            CharSequence d = v.getContentDescription();
            if (!(v instanceof LinearLayout) || !v.isClickable() || d == null) continue;
            String s = d.toString();
            if (cue == null && s.endsWith(", not ticked")) cue = v;
            // Option rows lead with a shirt-number TextView, then the MoveMarkView
            // (DecisionTrainerScreen chalkOptionRow).
            if (option == null && ((LinearLayout) v).getChildCount() > 1
                    && ((LinearLayout) v).getChildAt(1).getClass().getSimpleName().contains("MoveMark")) option = v;
        }
        if (cue != null) { cue.performClick(); ShadowLooper.idleMainLooper(); }
        if (option != null) { option.performClick(); ShadowLooper.idleMainLooper(); }
        for (View v : collect(root, EditText.class, new ArrayList<>())) {
            ((EditText) v).setText("I read the space behind them and the support is late, so the trigger is on.");
            break;
        }
        View lock = findText(a.body, "Lock it in");
        if (lock != null) {
            lock.performClick();
            ShadowLooper.idleMainLooper();
        }
    }

    @Test public void renderDecide() throws Exception {
        MainActivity a = activity();
        page(a, "decide");
        shoot(a, "r3-decide-10");
    }

    @Test public void renderDecideFeedback() throws Exception {
        MainActivity a = activity();
        page(a, "decide");
        lockCall(a);
        shoot(a, "r3-decide-feedback-10");
    }

    @Test public void renderDebriefEmpty() throws Exception {
        MainActivity a = activity();
        page(a, "debrief");
        shoot(a, "r3-debrief-empty-10");
    }

    @Test public void renderDebriefAfterAttempt() throws Exception {
        MainActivity a = activity();
        page(a, "decide");
        lockCall(a);
        page(a, "debrief");
        shoot(a, "r3-debrief-10");
    }

    @Test public void renderSessionDebriefEvidence() throws Exception {
        MainActivity a = activity();
        SessionDebriefView.Debrief d = new SessionDebriefView.Debrief();
        d.hasPractice = true;
        d.practiceModule = "Pressing trigger";
        d.practiceDate = "11 Dec 2026";
        d.practicePassed = "passed (AI estimate)";
        d.practiceScores = "application 7 · specificity 6 · evidence 8 · reflection 5 / 10";
        d.practiceApplication = 7;
        d.practiceSpecificity = 6;
        d.practiceEvidence = 8;
        d.practiceReflection = 5;
        d.nextStep = "Take the next decision scenario.";
        d.nextSessionLabel = "Session · 12 Dec 2026";
        a.body.removeAllViews();
        a.body.addView(SessionDebriefView.view(a, d, () -> { }));
        shoot(a, "r3-session-debrief-10");
    }

    @Test public void renderCoachCover() throws Exception {
        MainActivity a = activity();
        page(a, "coach");
        shoot(a, "r3-coach-10");
    }
}
