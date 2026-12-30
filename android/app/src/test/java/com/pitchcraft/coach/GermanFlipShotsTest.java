package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** German-flip evidence: DE renders must show the German lesson/quiz itself. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GermanFlipShotsTest {

    @Before
    public void setup() {
        Context app = RuntimeEnvironment.getApplication();
        for (String key : new String[]{
                Settings.Global.ANIMATOR_DURATION_SCALE,
                Settings.Global.WINDOW_ANIMATION_SCALE,
                Settings.Global.TRANSITION_ANIMATION_SCALE}) {
            Settings.Global.putFloat(app.getContentResolver(), key, 0f);
        }
        AppLanguage.set(app, AppLanguage.DE);
    }

    private static MainActivity boot() {
        return boot("de");
    }

    private static MainActivity boot(String language) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        Assert.assertEquals(language,
                a.getResources().getConfiguration().getLocales().get(0).getLanguage());
        return a;
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void dumpTexts(MainActivity a, String name) {
        java.util.List<View> all = new java.util.ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v.getVisibility() != View.VISIBLE) continue;
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.length() > 0)
                    System.out.println("GF-TEXT " + name + " | " + t.toString().replace("\n", " / "));
            }
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.length() > 0)
                System.out.println("GF-DESC " + name + " | " + cd.toString().replace("\n", " / "));
        }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        for (int pass = 0; pass < 2; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            ShadowLooper.idleMainLooper();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        System.out.println("GF-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
        dumpTexts(a, name);
    }

    private static void lesson(MainActivity a, String id, int step, String name) throws Exception {
        Assert.assertNotNull(id + " missing", a.curriculum.lesson(id));
        a.learn.openLesson(id);
        ShadowLooper.idleMainLooper();
        a.lessonStep = step;
        if (step == 3) { a.quizComplete = false; a.quizIndex = 0; a.quizRight = 0; a.quizAnswered = false; }
        a.showPage("lesson");
        ShadowLooper.idleMainLooper();
        Assert.assertNull(name + " unavailable poster",
                a.body.findViewWithTag("lesson-unavailable-poster"));
        shoot(a, name);
    }

    private static String visibleTexts(MainActivity a) {
        java.util.List<View> all = new java.util.ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        StringBuilder sb = new StringBuilder();
        for (View v : all) {
            if (v.getVisibility() != View.VISIBLE) continue;
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) sb.append(t).append('\n');
            }
        }
        return sb.toString();
    }

    @Test
    public void de320ReaderQuizLearnCreate() throws Exception {
        MainActivity a = boot();
        lesson(a, "l4-102", 1, "gf-320de-reader-l4-102");
        String reader = visibleTexts(a);
        Assert.assertTrue("DE reader title", reader.contains(
                "Ohne Fleiß kein Preis: Ziele, Einsatz und Kondition"));
        Assert.assertFalse("EN reader title leak", reader.contains(
                "Goals, Effort and Fitness for Young Players"));
        Assert.assertTrue("DE scenario cap", reader.contains(
                "Ein Kind kehrt nach drei Wochen Pause zurück"));
        Assert.assertFalse("EN scenario cap leak", reader.contains(
                "A child returns after three weeks off"));
        lesson(a, "l4-102", 2, "gf-320de-study-l4-102");
        String study = visibleTexts(a);
        Assert.assertTrue("DE critique heading", study.contains(
                "Wie schwer ist ein bisschen schwer?"));
        Assert.assertTrue("DE practical task", study.contains(
                "Baue einen Slalom- und Balanceparcours auf"));
        Assert.assertFalse("EN practical task leak", study.contains(
                "Set up a slalom and balance circuit"));
        lesson(a, "l4-102", 3, "gf-320de-quiz-l4-102");
        String quiz = visibleTexts(a);
        Assert.assertTrue("DE quiz stem", quiz.contains(
                "Was sagt das Buch über Ziele für junge Spieler?"));
        Assert.assertFalse("EN quiz stem leak", quiz.contains(
                "What does the book say about goals"));
        a.showPage("learn"); ShadowLooper.idleMainLooper();
        shoot(a, "gf-320de-learn");
        a.showPage("create"); ShadowLooper.idleMainLooper();
        shoot(a, "gf-320de-create");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void de411Reader() throws Exception {
        MainActivity a = boot();
        lesson(a, "l5-1", 1, "gf-411de-reader-l5-1");
        String reader = visibleTexts(a);
        Assert.assertTrue("DE 411 title", reader.contains(
                "Zugehörigkeit zuerst: Der Trainer als Gestalter der Kultur"));
        Assert.assertTrue("DE 411 scenario cap", reader.contains(
                "Zwei stille Wochen: neue Gruppe"));
        Assert.assertFalse("EN 411 scenario leak", reader.contains(
                "Two silent weeks"));
        lesson(a, "l5-1", 3, "gf-411de-quiz-l5-1");
        String quiz = visibleTexts(a);
        Assert.assertTrue("DE 411 quiz stem", quiz.contains(
                "Was schreibt die Lektion Coyles frühen Kapiteln"));
        Assert.assertFalse("EN 411 quiz leak", quiz.contains(
                "What does the lesson attribute to Coyle"));
    }

    /** Default English choice is unchanged by the overlay: EN title,
     *  scenario and quiz stay primary, no German body leaks in. */
    @Test
    public void en320ReaderQuizUnchanged() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = boot("en");
        lesson(a, "l4-102", 1, "gf-320en-reader-l4-102");
        String reader = visibleTexts(a);
        Assert.assertTrue("EN reader title", reader.contains(
                "Goals, Effort and Fitness for Young Players"));
        Assert.assertTrue("EN scenario cap", reader.contains(
                "A child returns after three weeks off"));
        Assert.assertFalse("DE body leak into EN", reader.contains(
                "Ziele, Einsatz und Kondition"));
        lesson(a, "l4-102", 3, "gf-320en-quiz-l4-102");
        String quiz = visibleTexts(a);
        Assert.assertTrue("EN quiz stem", quiz.contains(
                "What does the book say about goals for young players?"));
        Assert.assertFalse("DE quiz leak into EN", quiz.contains(
                "Was sagt das Buch über Ziele"));
    }
}
