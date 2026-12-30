package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders real screens with Robolectric native graphics and writes PNGs to build/shots. Pixels are for human inspection; no assertions on appearance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenshotsTest {
    private static final int W = 1080, H = 2280;

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = findScroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        settle();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name + "-screen");
        ScrollView s = findScroll(root);
        if (s != null && s.getChildCount() > 0) {
            View c = s.getChildAt(0);
            c.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(c.getMeasuredHeight(), 9000);
            if (h > H) {
                c.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full); fc.drawColor(TrequoTheme.BG); c.draw(fc);
                save(full, name + "-full");
            }
        }
    }

    private static void page(MainActivity a, String p) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, p); settle();
    }

    /** Bounded idle. An indeterminate ProgressBar animates on frame callbacks forever, so idling
        the main looper "until empty" never returns while any activity still on its loading screen
        has its spinner attached — which is what hung this class in suite runs while the same test
        passed alone. Settle a fixed window of frames instead, enough for queued UI callbacks. */
    private static void settle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250));
    }

    private static void lesson(MainActivity a, String id, int step, int scene) throws Exception {
        Method open = MainActivity.class.getDeclaredMethod("openLesson", String.class); open.setAccessible(true);
        open.invoke(a, id); settle();
        Field st = MainActivity.class.getDeclaredField("lessonStep"); st.setAccessible(true); st.setInt(a, step);
        Field sc = MainActivity.class.getDeclaredField("sceneIndex"); sc.setAccessible(true); sc.setInt(a, scene);
        page(a, "lesson");
    }

    @Test public void renderKeyScreens() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        for (String p : new String[]{"home", "learn", "analyse", "create", "profile"}) { page(a, p); shoot(a, "hub-" + p); }
        lesson(a, "f-01", 0, 2); shoot(a, "lesson-f-01-scene3");
        lesson(a, "f-13", 0, 0); shoot(a, "lesson-f-13-scene1");
        lesson(a, "a-10", 0, 2); shoot(a, "lesson-a-10-scene3");
        lesson(a, "b-03", 0, 0); shoot(a, "lesson-b-03-scene1");
        lesson(a, "p-60", 0, 0); shoot(a, "lesson-p-60-scene1");
        lesson(a, "f-13", 3, 0); shoot(a, "lesson-f-13-quiz");
        lesson(a, "f-13", 1, 0); shoot(a, "lesson-f-13-decide");
        lesson(a, "f-13", 2, 0); shoot(a, "lesson-f-13-critique");
    }

    @Test public void renderLessonChrome() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        lesson(a, "f-01", 1, 0); shoot(a, "chrome-f-01-decide");
        lesson(a, "f-01", 2, 0); shoot(a, "chrome-f-01-critique");
        lesson(a, "f-01", 3, 0); shoot(a, "chrome-f-01-quiz");
        lesson(a, "f-13", 1, 0); shoot(a, "chrome-f-13-decide");
        lesson(a, "a-10", 2, 0); shoot(a, "chrome-a-10-critique");
    }

    @Test public void renderStudyAndPalettes() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        page(a, "learn"); a.body.removeAllViews(); StudyResourcesPanel.addAll(a); shoot(a, "study-resources");
        try {
            for (AccentPalette p : AccentPalette.ALL) {
                TrequoTheme.setAccent(new StoreKeyValue(a.store), p.id);
                TrequoTheme.applyAccentTheme(a);
                page(a, "settings"); shoot(a, "palette-" + p.id + "-settings");
                page(a, "decision"); shoot(a, "palette-" + p.id + "-native-controls");
                page(a, "home"); shoot(a, "palette-" + p.id + "-home");
                AnimatedSceneView.forcedProgress = 0.30f;
                lesson(a, "l4-49", 0, 3);
                shoot(a, "palette-" + p.id + "-tactical-scene");
                AnimatedSceneView.forcedProgress = -1f;
            }
    
        } finally {
            AnimatedSceneView.forcedProgress = -1f;
            TrequoTheme.resetAccent(new StoreKeyValue(a.store));
            TrequoTheme.applyAccentTheme(a);
        }
    }

    @Test public void renderGoalkeeperAnimationFrames() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        float[] progress = {0f, 0.15f, 0.30f, 1f};
        try {
            for (String id : new String[]{"l4-48", "l4-49"}) {
                for (int scene = 0; scene < 4; scene++) {
                    for (float p : progress) {
                        AnimatedSceneView.forcedProgress = p;
                        lesson(a, id, 0, scene);
                        shoot(a, "scene-" + id + "-s" + scene + "-p" + Math.round(p * 100));
                    }
                }
            }
        } finally {
            AnimatedSceneView.forcedProgress = -1f;
        }
    }

    @Test public void renderRecallCard() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("quiz.l4-31", "2/5"); a.store.put("quiz.l4-159", "3/5"); a.store.put("quiz.l2-3", "5/5");
        page(a, "learn"); shoot(a, "learn-with-recall");
    }

    @Test public void renderL7TextFixes() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Object[][] c = {{"l7-12",0},{"l7-15",0},{"l7-17",0},{"l7-17",3},{"l7-18",2},{"l7-19",0},{"l7-21",2},{"l7-22",2},{"l7-23",2},{"l7-24",1},{"l6-1",1},{"l4-28",0}};
        for (Object[] x : c) { lesson(a, (String) x[0], 0, (Integer) x[1]); shoot(a, "fix-" + x[0] + "-s" + x[1]); }
    }

    @Test public void renderLabelScenes() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Object[][] c = {{"l6-43",2},{"l6-40",0},{"l6-41",2},{"l6-38",0},{"l7-21",2},{"l7-17",3}};
        for (Object[] x : c) { lesson(a, (String) x[0], 0, (Integer) x[1]); shoot(a, "label-" + x[0] + "-s" + x[1]); }
    }

    @Test public void renderPathFixes() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Object[][] c = {{"l6-9",2},{"l6-9",3},{"l7-16",1},{"l3-8",3},{"l6-6",3},{"l4-5",3},{"l2-14",0},{"l2-15",1},{"l6-8",3},{"l4-6",3}};
        try {
            for (Object[] x : c) { AnimatedSceneView.forcedProgress = 0f; lesson(a, (String) x[0], 0, (Integer) x[1]); shoot(a, "pathfix-" + x[0] + "-s" + x[1]); }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }

    private static AnimatedSceneView findAnim(View v) {
        if (v instanceof AnimatedSceneView) return (AnimatedSceneView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { AnimatedSceneView r = findAnim(g.getChildAt(i)); if (r != null) return r; } }
        return null;
    }

    private static void shootScene(MainActivity a, String name) throws Exception {
        settle();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        AnimatedSceneView v = findAnim(root);
        if (v == null || v.getWidth() == 0) return;
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        save(b, name + "-scene");
    }

    private static void ballSheet(String tag) throws Exception {
        ballSheet(tag, new Object[][]{{"l6-1",2},{"l1-2",3},{"l1-4",1},{"l3-6",3},{"l3-2",0},{"l4-41",1},{"l4-48",3},{"l4-49",3},{"l4-28",3},{"l4-31",2},{"l4-40",3}});
    }

    private static void ballSheet(String tag, Object[][] c) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (Object[] x : c) for (float p : new float[]{0f, 0.5f, 1f}) for (boolean on : new boolean[]{false, true}) {
                AnimatedSceneView.ballOffsetEnabled = on; AnimatedSceneView.forcedProgress = p;
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shootScene(a, "ball2-" + tag + "-" + (on ? "after" : "before") + "-" + x[0] + "-s" + x[1] + "-p" + Math.round(p * 100));
            }
        } finally { AnimatedSceneView.ballOffsetEnabled = true; AnimatedSceneView.forcedProgress = -1f; }
    }

    @Test public void renderBallSheetMulti() throws Exception {
        ballSheet("m10", new Object[][]{{"l3-25",1},{"l4-22",0},{"l4-22",2},{"l3-17",0},{"l4-10",3},{"l2-4",2},{"l3-18",0},{"l4-31",0},{"l4-32",3},{"l4-33",3},{"l4-45",0},{"l4-46",1},{"l4-47",2},{"l4-35",0},{"l4-37",2},{"l4-38",1},{"l4-39",0},{"l4-42",1},{"l4-43",2},{"l4-44",1}});
    }

    private static final Object[][] LABEL_SET = {{"l4-31",0},{"l4-32",3},{"l4-33",3},{"l4-45",0},{"l4-52",2},{"l4-29",0},{"l4-30",0},{"l4-30",3},{"l4-31",1},{"l4-31",3},{"l4-32",2},{"l4-28",3}};

    private static final Object[][] V2_SET = {{"l4-32",3},{"l4-33",3},{"l4-52",3},{"l4-29",0},{"l4-30",3},{"l4-31",3},{"l4-50",2},{"l4-53",0}};

    @Test public void renderV2Frames() throws Exception { ballSheet("v2", V2_SET); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderV2Frames13() throws Exception { ballSheet("v213", V2_SET); }

    @Test public void renderAll16() throws Exception { ballSheet("all16", new Object[][]{{"l4-27",0},{"l4-27",1},{"l4-27",2},{"l4-27",3},{"l4-28",0},{"l4-28",1},{"l4-28",2},{"l4-28",3},{"l4-29",0},{"l4-29",1},{"l4-29",2},{"l4-29",3},{"l4-30",0},{"l4-30",1},{"l4-30",2},{"l4-30",3},{"l4-31",0},{"l4-31",1},{"l4-31",2},{"l4-31",3},{"l4-32",0},{"l4-32",1},{"l4-32",2},{"l4-32",3},{"l4-33",0},{"l4-33",1},{"l4-33",2},{"l4-33",3},{"l4-34",0},{"l4-34",1},{"l4-34",2},{"l4-34",3},{"l4-50",0},{"l4-50",1},{"l4-50",2},{"l4-51",0},{"l4-51",1},{"l4-51",2},{"l4-52",0},{"l4-52",1},{"l4-52",2},{"l4-52",3},{"l4-53",0},{"l4-53",1},{"l4-53",2},{"l4-54",0},{"l4-54",1},{"l4-54",2},{"l4-54",3},{"l4-55",0},{"l4-55",1},{"l4-55",2},{"l4-56",0},{"l4-56",1},{"l4-56",2},{"l4-57",0},{"l4-57",1},{"l4-57",2},{"l4-57",3}}); }

    @Test public void renderABall() throws Exception { ballSheet("aball", new Object[][]{{"l4-45",0},{"l4-45",1},{"l4-45",2},{"l4-45",3},{"l4-45",4},{"l4-46",0},{"l4-46",1},{"l4-46",2},{"l4-46",3},{"l4-46",4},{"l4-47",0},{"l4-47",1},{"l4-47",2},{"l4-47",3},{"l4-47",4},{"l4-48",0},{"l4-48",1},{"l4-48",2},{"l4-48",3},{"l4-48",4},{"l4-49",0},{"l4-49",1},{"l4-49",2},{"l4-49",3},{"l4-49",4},{"l4-81",0},{"l4-81",1},{"l4-81",2},{"l4-81",3},{"l4-81",4},{"l4-82",0},{"l4-82",1},{"l4-82",2},{"l4-82",3},{"l4-82",4},{"l4-83",0},{"l4-83",1},{"l4-83",2},{"l4-83",3},{"l4-83",4},{"l4-84",0},{"l4-84",1},{"l4-84",2},{"l4-84",3},{"l4-84",4},{"l4-85",0},{"l4-85",1},{"l4-85",2},{"l4-85",3},{"l4-85",4},{"l4-86",0},{"l4-86",1},{"l4-86",2},{"l4-86",3},{"l4-86",4},{"l4-87",0},{"l4-87",1},{"l4-87",2},{"l4-87",3},{"l4-87",4},{"l4-88",0},{"l4-88",1},{"l4-88",2},{"l4-88",3},{"l4-88",4}}); }

    @Test public void renderDiagFit() throws Exception { ballSheet("dfit", new Object[][]{{"l4-84",0},{"l4-84",2},{"l4-82",3},{"l4-86",2}}); }

    private static void diagSheet(String tag, Object[][] c) throws Exception { diagSheetP(tag, c, 0.5f); }

    private static void diagSheetP(String tag, Object[][] c, float p) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (Object[] x : c) {
                AnimatedSceneView.forcedProgress = p;
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shootScene(a, "ball2-" + tag + "-" + x[0] + "-s" + x[1]);
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }

    private static final Object[][] DIAG_ALL = {{"l5-1",0},{"l5-1",1},{"l5-1",2},{"l5-1",3},{"l5-1",4},{"l5-2",0},{"l5-2",1},{"l5-2",2},{"l5-2",3},{"l5-2",4},{"l8-1",0},{"l8-1",1},{"l8-1",2},{"l8-1",3},{"l8-1",4},{"l8-2",0},{"l8-2",1},{"l8-2",2},{"l8-2",3},{"l8-2",4},{"l5-3",0},{"l5-3",1},{"l5-3",2},{"l5-3",3},{"l5-3",4},{"l5-4",0},{"l5-4",1},{"l5-4",2},{"l5-4",4},{"l5-5",0},{"l5-5",1},{"l5-5",2},{"l5-5",4},{"l5-6",0},{"l5-6",1},{"l5-6",2},{"l5-6",4},{"l5-7",0},{"l5-7",1},{"l5-7",2},{"l5-7",4},{"l8-3",0},{"l8-3",1},{"l8-3",2},{"l8-3",3},{"l8-3",4},{"l7-5",0},{"l7-5",1},{"l2-24",1},{"l2-24",4},{"l4-60",0},{"l4-60",1},{"l4-60",2},{"l4-60",4},{"l4-61",0},{"l4-61",1},{"l4-61",2},{"l4-61",4},{"l4-62",0},{"l4-62",1},{"l4-62",2},{"l4-62",4},{"l4-63",0},{"l4-63",1},{"l4-63",2},{"l4-63",4},{"l4-64",0},{"l4-64",1},{"l4-64",2},{"l4-64",4},{"l4-65",0},{"l4-65",1},{"l4-65",2},{"l4-65",4},{"l4-66",0},{"l4-66",1},{"l4-66",2},{"l4-66",4},{"l4-67",0},{"l4-67",1},{"l4-67",2},{"l4-67",4},{"l4-68",0},{"l4-68",1},{"l4-68",2},{"l4-68",4},{"l4-69",0},{"l4-69",1},{"l4-69",2},{"l4-69",4},{"l4-70",0},{"l4-70",1},{"l4-70",2},{"l4-70",4},{"l4-71",0},{"l4-71",1},{"l4-71",2},{"l4-71",4},{"l4-72",0},{"l4-72",1},{"l4-72",2},{"l4-72",4},{"l4-73",0},{"l4-73",1},{"l4-73",2},{"l4-73",4},{"l4-74",0},{"l4-74",1},{"l4-74",2},{"l4-74",4},{"l4-75",0},{"l4-75",1},{"l4-75",2},{"l4-75",4},{"l4-76",0},{"l4-76",1},{"l4-76",2},{"l4-76",4},{"l4-77",0},{"l4-77",1},{"l4-77",2},{"l4-77",4},{"l4-78",4},{"l4-79",0},{"l4-79",4},{"l4-80",0},{"l4-80",1},{"l4-80",2},{"l4-80",4},{"l4-82",3},{"l4-84",0},{"l4-84",2},{"l4-86",2},{"l4-89",0},{"l4-89",1},{"l4-91",1},{"l4-95",0},{"l4-96",0},{"l4-96",1},{"l4-99",0},{"l4-99",1},{"l4-99",2},{"l4-99",4},{"l4-100",0},{"l4-100",1},{"l4-100",2},{"l4-101",0},{"l4-101",1},{"l4-101",2},{"l4-101",4},{"l4-102",0},{"l4-102",1},{"l4-102",2},{"l4-102",3},{"l4-102",4},{"l4-103",0},{"l4-103",1},{"l4-103",2},{"l4-103",3},{"l4-103",4},{"l4-104",0},{"l4-104",4},{"l4-104",5},{"l4-104",4},{"l4-105",1},{"l4-105",4},{"l4-106",0},{"l4-106",1},{"l4-106",2},{"l4-106",4},{"l4-107",0},{"l4-107",1},{"l4-107",3},{"l4-108",2},{"l4-108",3},{"l4-108",4},{"l4-109",0},{"l4-109",5},{"l4-109",4},{"l4-110",0},{"l4-110",1},{"l4-110",2},{"l4-110",3},{"l4-110",4},{"l4-111",0},{"l4-111",1},{"l4-111",2},{"l4-111",3},{"l4-111",4},{"l4-112",0},{"l4-112",1},{"l4-112",2},{"l4-112",3},{"l4-112",4},{"l4-113",0},{"l4-113",1},{"l4-113",2},{"l4-113",3},{"l4-113",4},{"l4-115",3},{"l4-116",1},{"l4-120",3},{"l4-121",3},{"l4-123",0},{"l4-123",1},{"l4-123",2},{"l4-124",0},{"l4-125",0},{"l4-125",3},{"l4-126",0},{"l4-126",1},{"l4-126",2},{"l4-126",3},{"l4-144",4},{"l4-147",4},{"l4-149",3},{"l4-149",4},{"l4-150",1},{"l4-151",0},{"l4-151",1},{"l4-151",4},{"l4-152",3},{"l4-153",0},{"l4-153",1},{"l4-153",2},{"l4-153",3},{"l4-153",4},{"l4-154",3},{"l4-155",0},{"l4-155",1},{"l4-155",3},{"l4-155",4},{"l4-156",1},{"l4-156",2},{"l4-156",3},{"l4-156",4},{"l4-157",1},{"l4-157",2},{"l4-157",4},{"l4-158",0},{"l4-158",3},{"l4-158",4},{"l4-159",3},{"l4-160",1},{"l4-161",1},{"l4-161",2},{"l4-162",1},{"l4-162",4},{"l4-163",0},{"l4-163",1},{"l4-163",2},{"l4-163",4},{"l4-164",0},{"l4-164",1},{"l4-164",2},{"l4-164",4},{"l4-165",0},{"l4-165",1},{"l4-165",2},{"l4-165",4},{"l4-166",0},{"l4-166",1},{"l4-166",2},{"l4-166",4},{"l4-167",0},{"l4-167",1},{"l4-167",2},{"l4-167",4},{"l4-168",0},{"l4-168",1},{"l4-168",2},{"l4-169",0},{"l4-169",1},{"l4-170",0},{"l4-170",1},{"l4-170",4},{"l4-171",2},{"l4-171",4},{"l4-172",1},{"l4-172",2},{"l4-173",0},{"l4-174",0},{"l4-175",1},{"l4-175",2},{"l4-175",4},{"l4-176",1},{"l4-176",2}};

    @Test public void renderDiagAll() throws Exception { diagSheet("dall", DIAG_ALL); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderDiagAll13() throws Exception { diagSheet("dall13", DIAG_ALL); }

    private static final Object[][] EDGELESS = {{"l5-6",0},{"l4-102",2},{"l4-105",1},{"l4-106",0},{"l4-106",1},{"l4-106",2},{"l4-107",1},{"l4-110",1},{"l4-113",3},{"l4-166",1}};

    @Test public void renderDiagEnd() throws Exception { diagSheetP("dend", DIAG_ALL, 0.999f); }
    @Test public void renderDiagStart() throws Exception { diagSheetP("dstart", DIAG_ALL, 0.001f); }
    private static final Object[][] TACT = {{"l4-88",2},{"l4-47",2}};
    @Test public void renderTact() throws Exception { for (float p : new float[]{0f, .1f, .2f, .3f, .4f, .5f, .6f, .7f, .8f, .9f, 1f}) diagSheetP("tact" + (int) (p * 100), TACT, p); }
    @Test public void renderDip() throws Exception {
        Object[][] c = {{"l4-29",3,0.0f},{"l4-29",2,0.86f},{"l4-30",0,0.0f},{"l4-27",3,1.0f},{"l4-33",1,1.0f},{"l4-31",2,0.47f},{"l4-33",2,1.0f},{"l4-52",0,0.0f},{"l4-27",1,0.0f},{"l4-30",3,0.11f},{"l4-32",0,0.0f},{"l4-32",2,1.0f},{"l4-27",0,1.0f},{"l4-28",0,1.0f},{"l4-28",2,0.0f}};
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (Object[] x : c) {
                AnimatedSceneView.forcedProgress = (Float) x[2];
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shootScene(a, "ball2-dip-" + x[0] + "-s" + x[1]);
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }
    @Test public void renderCrowd3() throws Exception {
        Object[][] c = {{"l4-29",2,0f},{"l4-29",2,.86f},{"l4-29",2,1f},{"l4-28",2,0f},{"l4-28",2,.5f},{"l4-28",2,1f},{"l4-52",0,0f},{"l4-52",0,1f}};
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (Object[] x : c) {
                AnimatedSceneView.forcedProgress = (Float) x[2];
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shootScene(a, "ball2-crowd3-" + x[0] + "-s" + x[1] + "-p" + (int) ((Float) x[2] * 100));
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }
    private static final Object[][] LT = {{"l7-4",2,.5f},{"l7-4",3,.5f}};
    private void ltRender(String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (Object[] x : LT) {
                AnimatedSceneView.forcedProgress = (Float) x[2];
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shootScene(a, "ball2-" + tag + "-" + x[0] + "-s" + x[1]);
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }
    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
    public void renderLT10() throws Exception { ltRender("lt10"); }
    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderLT13() throws Exception { ltRender("lt13"); }
    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2.0f)
    public void renderLT20() throws Exception { ltRender("lt20"); }
    private static void nodeAudit(String tag) throws Exception {
        AnimatedSceneView.nodeTextAudit = new java.util.ArrayList<>();
        try { diagSheetP("nta" + tag, DIAG_ALL, 0.5f); }
        finally {
            java.util.List<float[]> r = AnimatedSceneView.nodeTextAudit; AnimatedSceneView.nodeTextAudit = null;
            int wrapped = 0, fallback = 0, overBudget = 0, smaller = 0, subUnder10 = 0, subUnder10Old = 0, subs = 0; float maxFill = 0, minSub = 1e9f;
            for (float[] a : r) {
                if (a[0] == 1) { wrapped++; maxFill = Math.max(maxFill, a[1] / a[2]); if (a[1] > a[2] * .83f) overBudget++; } else fallback++;
                if (a[3] < a[5] * .999f || (a[4] > 0 && a[4] < a[6] * .999f)) smaller++;
                if (a[4] > 0) { minSub = Math.min(minSub, a[4]); subs++; if (a[4] < 29.5f) subUnder10++; if (a[6] < 29.5f) subUnder10Old++; }
            }
            try (java.io.FileWriter w = new java.io.FileWriter("build/node-audit-" + tag + ".txt")) {
                w.write("records=" + r.size() + " wrapped=" + wrapped + " fallback(old layout)=" + fallback + " overBudget=" + overBudget + " smallerThanOld=" + smaller + " maxBlockFill=" + maxFill + " minSubPx=" + minSub + " subs=" + subs + " subUnder10dp(after)=" + subUnder10 + " subUnder10dp(old)=" + subUnder10Old + "\n");
            }
            org.junit.Assert.assertEquals("a wrapped node layout exceeds its height budget", 0, overBudget);
            org.junit.Assert.assertEquals("node text smaller than the old fitted size", 0, smaller);
        }
    }
    @Test public void nodeTextAudit10() throws Exception { nodeAudit("10"); }
    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void nodeTextAudit13() throws Exception { nodeAudit("13"); }
    @Test public void renderEdgeless() throws Exception { diagSheet("edgeless", EDGELESS); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderEdgeless13() throws Exception { diagSheet("edgeless13", EDGELESS); }

    /** Regression: a diagram scene with no edges must still draw its nodes (green titles), not an empty panel. */
    @Test public void edgelessDiagramDrawsNodes() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            int checked = 0;
            for (Object[] x : EDGELESS) {
                // Legacy lessons that no longer ship are not in the asset; only shipped scenes are checked.
                if (a.curriculum.lesson((String) x[0]) == null) continue;
                checked++;
                AnimatedSceneView.forcedProgress = 0.5f;
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                settle();
                View root = a.getWindow().getDecorView();
                root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, W, H);
                AnimatedSceneView v = findAnim(root);
                org.junit.Assert.assertNotNull(x[0] + " s" + x[1], v);
                Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
                v.draw(new Canvas(b));
                // Node-title ink is lavender cream on violet now (strip cells
                // for pitch+diagram scenes, diagram surface otherwise); the old
                // green-title proxy died with the flat violet board (build #59:
                // l5-6 s0 green px=0 while its strip titles drew). Count title
                // ink in the lower part of the stage, where strip/diagram
                // titles sit, so pitch chalk lines cannot pass this alone.
                // l4-111 s2 left EDGELESS: it no longer ships a diagram.
                // Scan where titles actually sit: inside the authored
                // node boxes for a diagram-only scene (l4-105 s1 nodes
                // span y8-48 of 64, titles centred ~43% height -- the
                // old lower-40% scan missed them entirely, ink=0 in
                // build #67 while titles drew cream), or the lower
                // strip region for pitch+diagram scenes. Pitch chalk
                // outside node boxes/strip still cannot pass this.
                org.json.JSONObject sceneJson = a.curriculum.lesson((String) x[0])
                        .optJSONArray("scenes").optJSONObject((Integer) x[1]);
                org.json.JSONArray nodes = sceneJson.optJSONObject("diagram") == null
                        ? null : sceneJson.optJSONObject("diagram").optJSONArray("nodes");
                boolean pitchStrip = sceneJson.optJSONObject("anim") != null;
                int ink = 0;
                for (int yy = 0; yy < b.getHeight(); yy += 2) for (int xx = 0; xx < b.getWidth(); xx += 2) {
                    boolean inRegion = pitchStrip ? yy >= b.getHeight() * 3 / 5 : false;
                    if (!pitchStrip && nodes != null) {
                        for (int n = 0; n < nodes.length() && !inRegion; n++) {
                            org.json.JSONObject nd = nodes.optJSONObject(n);
                            if (nd == null) continue;
                            inRegion = xx >= nd.optDouble("x") / 100.0 * b.getWidth()
                                    && xx <= (nd.optDouble("x") + nd.optDouble("w")) / 100.0 * b.getWidth()
                                    && yy >= nd.optDouble("y") / 64.0 * b.getHeight()
                                    && yy <= (nd.optDouble("y") + nd.optDouble("h")) / 64.0 * b.getHeight();
                        }
                    }
                    if (!inRegion) continue;
                    int c = b.getPixel(xx, yy);
                    if (Color.red(c) > 180 && Color.green(c) > 165 && Color.blue(c) > 200
                            && Color.blue(c) >= Color.red(c)) ink++;
                }
                org.junit.Assert.assertTrue(x[0] + " s" + x[1] + " drew no node titles (title-ink px=" + ink + ")", ink > 150);
            }
            org.junit.Assert.assertTrue("at least one shipped edgeless scene is checked", checked >= 1);
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }

    /** Scenes whose out-of-bounds players or balls were fixed in content/scene-pitch.json, rendered at 390 dp (3x) for review. */
    private static final Object[][] BOUNDS_FIXED = {{"a-03",2},{"a-08",2},{"a-25",1},{"a-28",0},{"a-29",2},{"a-31",1},{"b-01",0},{"b-07",1},{"b-08",0},{"f-13",2},{"f-14",2},{"f-15",2},{"f-40",0}};

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
    public void renderBoundsFixedScenes390() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        final int w = 1170, h = 2532;
        try {
            for (Object[] x : BOUNDS_FIXED) for (float p : new float[]{0.02f, 0.5f, 0.98f}) {
                AnimatedSceneView.forcedProgress = p;
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                settle();
                View root = a.getWindow().getDecorView();
                root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, w, h);
                AnimatedSceneView v = findAnim(root);
                org.junit.Assert.assertNotNull(x[0] + " s" + x[1], v);
                Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
                v.draw(new Canvas(b));
                save(b, "bounds390-" + x[0] + "-s" + x[1] + "-p" + Math.round(p * 100));
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }

    @Test public void renderReadFix() throws Exception { ballSheet("rfix", new Object[][]{{"l4-27",3},{"l4-28",3}}); }

    @Test public void renderAB() throws Exception { ballSheet("ab", new Object[][]{{"l4-81",3},{"l4-82",0},{"l4-82",1},{"l4-82",2},{"l4-83",1},{"l4-85",0},{"l4-85",1},{"l4-86",0},{"l4-87",4},{"l4-88",3},{"l4-47",0},{"l4-47",1},{"l4-47",2},{"l4-47",4},{"l4-49",0},{"l4-48",2},{"l4-46",2},{"l4-45",3}}); }

    @Test public void renderLabel1x() throws Exception { ballSheet("lab10", LABEL_SET); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderLabel13() throws Exception { ballSheet("lab13", LABEL_SET); }

    @Test public void renderR2Scenes() throws Exception {
        ballSheet("r2", new Object[][]{{"l4-52",2},{"l4-52",3},{"l4-53",0},{"l4-50",2},{"l3-17",1},{"l4-188",0},{"l4-188",1},{"l2-4",2},{"l4-29",3},{"l4-30",1}});
    }

    @Test public void renderBallSheet1x() throws Exception { ballSheet("x10"); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void renderBallSheet13() throws Exception { ballSheet("x13"); }

    @Test public void renderBallOffsetBeforeAfter() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Object[][] c = {{"l3-2",0},{"l4-37",2},{"l4-39",0},{"l4-40",3},{"l4-48",0},{"l4-48",3},{"l4-49",3},{"l4-35",0},{"l4-41",1}};
        try {
            for (Object[] x : c) for (float p : new float[]{0f, 0.5f}) for (boolean on : new boolean[]{false, true}) {
                AnimatedSceneView.ballOffsetEnabled = on; AnimatedSceneView.forcedProgress = p;
                lesson(a, (String) x[0], 0, (Integer) x[1]);
                shoot(a, "ball-" + (on ? "after" : "before") + "-" + x[0] + "-s" + x[1] + "-p" + Math.round(p * 100));
            }
        } finally { AnimatedSceneView.ballOffsetEnabled = true; AnimatedSceneView.forcedProgress = -1f; }
    }

    @Test public void renderMiniGoals() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        try {
            for (String id : new String[]{"l4-28", "l4-31"}) for (int sc = 0; sc < 4; sc++) {
                AnimatedSceneView.forcedProgress = 1f; lesson(a, id, 0, sc); shoot(a, "mini-" + id + "-s" + sc);
            }
        } finally { AnimatedSceneView.forcedProgress = -1f; }
    }

    /** The debrief's "What will you change tomorrow?" adjustment rows, rendered from today's
        evidence so the four adjust buttons and the Done button are on screen together. */
    @Test public void renderDebriefAdjustRows() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        java.util.List<DebriefPlan.Observation> obs = new java.util.ArrayList<>();
        obs.add(new DebriefPlan.Observation("retrieval", "l4-31", "Pressing traps", false));
        obs.add(new DebriefPlan.Observation("decision", "l4-31", "Pressing traps", false));
        obs.add(new DebriefPlan.Observation("quiz", "f-13", "Rest defence", true));
        DebriefPlan.Debrief d = DebriefPlan.build(obs, java.util.Collections.singletonList("l4-31"));
        a.body.removeAllViews();
        DebriefPlanView.render(a, a.body, d, "", false, null);
        ShadowLooper.idleMainLooper();
        shoot(a, "debrief-adjust-rows");
    }
}
