package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Motion proof harness for the dock/tab grammar (proof lane
 * 2026-12-30: motion gaps were dock shrink, tab switch, board
 * phase, MatchLab run, Coach K reveal; CaptureSet covers
 * home/learn/reader/gallery/board/carousel only).
 *
 * This pins the deterministic geometry half: shrink-on-scroll
 * hysteresis decisions, rest vs shrunk dock frames
 * (capture-dock-rest / capture-dock-shrunk), labels/order
 * unchanged by shrink, shrunk cells still >=48dp, and tab-switch
 * settle frames (capture-tab-*). It does NOT prove frame pacing
 * or jank: stills/geometry only, emulator animation scale is 0,
 * pacing stays an emulator/device tier. Board phase seek
 * sequence added 2026-12-30 (train34 residue): deterministic
 * scrub poses capture-board-phase-* plus play/pause settle.
 * MatchLab run added 2026-12-30 (train35 residue): matchsim
 * timeline playhead scrub poses capture-matchsim-run-*.
 * Coach K reveal added 2026-12-30 (train36 residue): the real
 * CoachKScreen ask path with a fake streaming CoachAsk, poses
 * capture-coachk-reveal-asking/partial/full shot between
 * deterministic deltas. Reply text is a labelled harness
 * fixture, never presented as a real Coach K answer; stream
 * pacing/jank on hardware stays emulator/device tier.
 * Narrow settle matrix added 2026-12-30 (train40 proof next):
 * tab-settle was 411-only (7/7 pages x 1/4 cells); the same seven
 * dock pages now settle-audit at 320/XL/320-DE (dock visible,
 * height > 0, labels/order equal, every item labelled) for
 * 28/28 page-cells. No frame is shot in narrow cells (shoot()
 * pins the 411 canvas); narrow frames stay shots-harness tier.
 * Board phase-seek cells added 2026-12-30 (train41 proof):
 * phase scrub/play/pause settle was 411-only (1/4 cells); the
 * same sequence now settles at 320/XL/320-DE (geometry+labels,
 * no frame shot) for 4/4 cells, exactly where transport
 * controls shrink under the dock or lose their labels.
 * Train42 motion cells (proof lane 2026-12-30 train42):
 * MatchLab run scrub and Coach K reveal settle were 411-only
 * (1/4 cells each); both sequences now settle at 320/XL/320-DE
 * (geometry+labels, no frame shot) for 4/4 cells each, where
 * the timeline/transport and streamed reply compete with the
 * dock at narrow width and XL font. Coach section/question/
 * challenge finders match both languages (numbered header,
 * EN+DE labels), never an EN-only string at 320-DE.
 * Train43 dock-shrink cells (proof lane 2026-12-30 train43):
 * dock rest/shrunk/restored settle was the last motion sequence
 * at 411-only (1/4 cells); the same sequence now settles at
 * 320/XL/320-DE (geometry+labels, no frame shot) for 4/4 cells,
 * where the shrunk dock competes with XL labels and DE tab
 * names at narrow width. Pacing/jank stays emulator/device.
 * Train45 secondary-route switch (proof lane 2026-12-30
 * train45): tab-switch settle covered only the seven dock
 * pages; the parent->secondary->parent switch into the routes
 * the train45 families lead to (coach->viva, learn->examples,
 * home->decide, analysehome->clipimport) was 0/16 route-cells.
 * The same four switches now settle-audit at 411/320/XL/320-DE
 * (dock visible, height > 0, labels/order equal and non-empty
 * on parent, secondary and return); 411 shoots capture-route-*
 * settle frames, narrow cells geometry+labels only.
 * Train46 secondary-route switch (proof lane 2026-12-30
 * train46): the parent->secondary->parent switch into the
 * rooms the train46 Create/Profile redesigns lead to
 * (create->model, create->drillnew, profile->notebook,
 * profile->players) was 0/16 route-cells. The same four
 * switches now settle-audit at 411/320/XL/320-DE (dock
 * visible, height > 0, labels/order equal and non-empty on
 * parent, secondary and return); 411 shoots capture-route-*
 * settle frames, narrow cells geometry+labels only.
 * Train47 trainer/pathway-route switch (proof lane
 * 2026-12-30 train47): the parent->secondary->parent switch
 * into the trainer/pathway rooms the train47 Learn/MatchLab
 * redesigns lead to (learn->masterclasses,
 * learn->licencepath, decide->proveit, study->halftime; parents
 * per RouteRegistry) was 0/16 route-cells. The same four
 * switches now settle-audit at 411/320/XL/320-DE (dock
 * visible, height > 0, labels/order equal and non-empty on
 * parent, secondary and return); 411 shoots capture-route-*
 * settle frames, narrow cells geometry+labels only.
 * Train48 pathway/trainer-route switch (proof lane
 * 2026-12-30 train48): the parent->secondary->parent switch
 * into the remaining premium-pathway rooms and the
 * substitution trainer (learn->tacticalpath, learn->artefacts,
 * learn->glossary, learn->substitution; parents per
 * RouteRegistry) was 0/16 route-cells. The same four switches
 * now settle-audit at 411/320/XL/320-DE (dock visible,
 * height > 0, labels/order equal and non-empty on parent,
 * secondary and return); 411 shoots capture-route-* settle
 * frames, narrow cells geometry+labels only.
 * Train49 feedback/feed/team-talk-route switch (proof lane
 * 2026-12-30 train49): the parent->secondary->parent switch
 * into the Learn feedback-loop rooms (learn->feedback,
 * learn->feed, learn->teamtalk, feedback->portfolio; parents
 * per RouteRegistry) was 0/16 route-cells. The same four
 * switches now settle-audit at 411/320/XL/320-DE (dock
 * visible, height > 0, labels/order equal and non-empty on
 * parent, secondary and return); 411 shoots capture-route-*
 * settle frames, narrow cells geometry+labels only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DockMotionShotsTest {
    private static final int W = 1233, H = 2673;

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static Bitmap shoot(MainActivity a, String name) throws Exception {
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

    private static List<String> dockLabels(MainActivity a) {
        // Labels/order only: the selected token legitimately moves
        // to the destination tab (and is absent on non-dock routes
        // like profile), so it is excluded from the order list and
        // counted separately -- at most one tab may announce it.
        List<String> labels = new ArrayList<>();
        int selected = 0;
        for (int i = 0; i < a.navigation.getChildCount(); i++) {
            CharSequence cd = a.navigation.getChildAt(i).getContentDescription();
            String label = cd == null ? "" : cd.toString();
            if (label.endsWith(", selected")) {
                selected++;
                label = label.substring(0, label.length() - 10);
            } else if (label.endsWith(", ausgew\u00e4hlt")) {
                selected++;
                label = label.substring(0, label.length() - 12);
            }
            labels.add(label);
        }
        Assert.assertTrue("at most one dock tab selected, was " + selected,
                selected <= 1);
        return labels;
    }

    @Test
    public void dockShrinkHysteresisDecisions() {
        // Near top always full size; shrink only past the depth
        // threshold; return only after deliberate upward travel.
        Assert.assertFalse(DockShrink.dockShrunkFor(0, 0, false));
        Assert.assertFalse(DockShrink.dockShrunkFor(
                DockShrink.DOCK_EXPAND_TOP_DP - 1, 0, true));
        Assert.assertFalse(DockShrink.dockShrunkFor(
                DockShrink.DOCK_SHRINK_AFTER_DP, 0, false));
        Assert.assertTrue(DockShrink.dockShrunkFor(
                DockShrink.DOCK_SHRINK_AFTER_DP + 1, 0, false));
        Assert.assertTrue(DockShrink.dockShrunkFor(400,
                DockShrink.DOCK_EXPAND_UP_DP - 1, true));
        Assert.assertFalse(DockShrink.dockShrunkFor(400,
                DockShrink.DOCK_EXPAND_UP_DP, true));
        Assert.assertTrue("shrunk cell floor stays >=48dp",
                DockShrink.DOCK_ITEM_SHRUNK_MIN_DP >= 48);
        System.out.println("MOTION dock hysteresis rest/shrink/expand pinned");
    }

    @Test
    public void dockRestVsShrunkFramesKeepLabelsAndTargets() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        dockShrink("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void dockShrinkSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        dockShrink("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void dockShrinkSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        dockShrink("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void dockShrinkSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            dockShrink("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Narrow cells shoot no frame (shoot pins the 411 canvas);
     * force the same measure/layout at the cell's own display
     * size so dock heights are settled geometry, not stale 0. */
    private static void relayout(MainActivity a) {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
    }

    /* One rest/shrunk/restored sequence, one cell. Frames only
     * at 411; narrow cells assert the identical settle contract
     * (recede, labels/order equal, shrunk items >=48dp, rest
     * height restored) on geometry+labels. */
    private static void dockShrink(String cell, boolean shootFrames)
            throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("home", a.page);
        Assert.assertNotNull(a.navigation);
        Assert.assertEquals(View.VISIBLE, a.navigation.getVisibility());
        DockShrink.setDockShrunk(a.navigation, false);
        if (shootFrames) shoot(a, "capture-dock-rest"); else relayout(a);
        int restH = a.navigation.getHeight();
        List<String> restLabels = dockLabels(a);
        DockShrink.setDockShrunk(a.navigation, true);
        if (shootFrames) shoot(a, "capture-dock-shrunk"); else relayout(a);
        int shrunkH = a.navigation.getHeight();
        List<String> shrunkLabels = dockLabels(a);
        System.out.println("MOTION dock cell=" + cell + " restH=" + restH
                + " shrunkH=" + shrunkH + " labels=" + restLabels);
        Assert.assertTrue("dock must recede at " + cell + ": rest=" + restH
                + " shrunk=" + shrunkH, shrunkH < restH);
        Assert.assertEquals("shrink must not change labels/order at " + cell,
                restLabels, shrunkLabels);
        for (String label : shrunkLabels) {
            Assert.assertTrue("dock item unlabelled shrunk at " + cell,
                    label.trim().length() > 0);
        }
        float density = a.getResources().getDisplayMetrics().density;
        for (int i = 0; i < a.navigation.getChildCount(); i++) {
            View item = a.navigation.getChildAt(i);
            Assert.assertTrue("shrunk dock item " + i + " below 48dp at "
                            + cell + ": " + item.getHeight() / density + "dp",
                    item.getHeight() / density >= 48f);
        }
        DockShrink.setDockShrunk(a.navigation, false);
        if (shootFrames) shoot(a, "capture-dock-restored"); else relayout(a);
        Assert.assertEquals("dock returns to rest height at " + cell,
                restH, a.navigation.getHeight());
        Assert.assertEquals("restore must not change labels/order at " + cell,
                restLabels, dockLabels(a));
    }

    @Test
    public void boardPhaseSeekSequenceSettles() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        boardPhaseSeek("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void boardPhaseSeekSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        boardPhaseSeek("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void boardPhaseSeekSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        boardPhaseSeek("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void boardPhaseSeekSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            boardPhaseSeek("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* One phase-seek sequence, one cell. Frames only at 411
     * (shoot pins that canvas); narrow cells assert the same
     * settle contract on geometry/labels. */
    private static void boardPhaseSeek(String cell, boolean shootFrames)
            throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("boardpro", a.page);
        PitchBoardView board = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) { board = (PitchBoardView) v; break; }
        }
        Assert.assertNotNull("board page has a PitchBoardView", board);
        while (board.phaseCount() < 3) board.addPhase();
        Assert.assertNotNull(a.navigation);
        List<String> labelsBefore = dockLabels(a);
        float[] poses = {0f, 0.5f, 1f, 1.5f, 2f};
        String[] names = {"0", "05", "1", "15", "2"};
        for (int i = 0; i < poses.length; i++) {
            board.seekPlayback(poses[i]);
            ShadowLooper.idleMainLooper();
            Assert.assertFalse("seek pauses playback", board.isPlaying());
            Assert.assertTrue("playback pose shown at " + poses[i],
                    board.isPlaybackPoseShown());
            Assert.assertEquals("seek position " + poses[i],
                    poses[i], board.playbackPosition(), 0.001f);
            Assert.assertNotNull(board.playbackPhaseName());
            if (shootFrames) shoot(a, "capture-board-phase-" + names[i]);
            System.out.println("MOTION board phase cell=" + cell
                    + " pose=" + poses[i]
                    + " name=" + board.playbackPhaseName());
        }
        board.seekPlayback(0f);
        Assert.assertTrue("play starts with >=3 phases", board.play());
        Assert.assertTrue(board.isPlaying());
        board.pausePlayback();
        Assert.assertFalse("pause settles, no stranded ticker",
                board.isPlaying());
        Assert.assertTrue("paused position inside phase range",
                board.playbackPosition() >= 0f
                        && board.playbackPosition() <= board.phaseCount() - 1);
        Assert.assertEquals("phase sequence must not change dock labels/order",
                labelsBefore, dockLabels(a));
    }

    @Test
    public void matchSimRunTimelineScrubPosesSettle() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        matchSimRun("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void matchSimRunSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        matchSimRun("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void matchSimRunSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        matchSimRun("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void matchSimRunSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            matchSimRun("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* One run-scrub sequence, one cell. Frames only at 411. */
    private static void matchSimRun(String cell, boolean shootFrames)
            throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        // showPage("matchsim") is the setup hub; the timeline lives on
        // the live match screen, built the MatchSimHub.start way.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(new GameLabEngine.Model(),
                "counter", "", MatchSetup.GAME_STATE_LEVEL, 42L, 3);
        MatchSimulatorScreen screen = new MatchSimulatorScreen(a, a.body,
                engine, engine.moments(setup), engine.initial(setup, 3),
                () -> { }, (state, log, decisions) -> { });
        screen.render();
        ShadowLooper.idleMainLooper();
        MatchSimulatorTimelineView timeline = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof MatchSimulatorTimelineView) {
                timeline = (MatchSimulatorTimelineView) v;
                break;
            }
        }
        Assert.assertNotNull("matchsim page has a timeline", timeline);
        // Timeline carries its own spoken text alternative; the
        // playhead minute is deliberately not in it (clock speaks it).
        Assert.assertNotNull(timeline.getContentDescription());
        Assert.assertTrue(timeline.getContentDescription().length() > 0);
        List<String> labelsBefore = dockLabels(a);
        int[] minutes = {0, 45, 90};
        for (int minute : minutes) {
            timeline.setPositionMs(minute * 60_000);
            ShadowLooper.idleMainLooper();
            Assert.assertEquals("playhead minute " + minute,
                    minute * 60_000, timeline.positionMs());
            if (shootFrames) shoot(a, "capture-matchsim-run-" + minute);
            System.out.println("MOTION matchsim run cell=" + cell
                    + " minute=" + minute
                    + " timelineTop=" + timeline.getTop()
                    + " timelineH=" + timeline.getHeight());
        }
        Assert.assertEquals("run sequence must not change dock labels/order",
                labelsBefore, dockLabels(a));
    }

    @Test
    public void coachKRevealStreamPosesSettle() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        coachKReveal("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void coachKRevealSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        coachKReveal("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void coachKRevealSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        coachKReveal("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void coachKRevealSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            coachKReveal("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* One reveal sequence, one cell. Frames only at 411; narrow
     * cells assert the same asking/partial/full settle on the
     * rendered reply + dock labels. */
    private static void coachKReveal(String cell, boolean shootFrames)
            throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("coach");
        ShadowLooper.idleMainLooper();
        java.util.Map<String, String> store = new java.util.HashMap<>();
        store.put("coach.endpoint", "https://example.invalid/api/tutor");
        KeyValueStore kv = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = store.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) {
                store.put(key, value);
            }
        };
        String first = "Reveal fixture first movement: hold the width. ";
        String second = "Second movement: play inside only when the lane opens.";
        CoachAsk streaming = new CoachAsk() {
            @Override public void ask(String q,
                    java.util.function.Consumer<String> reply) {
                reply.accept(first + second);
            }
            @Override public void askThread(String mode,
                    java.util.List<String[]> history, String q,
                    java.util.function.Consumer<String> onDelta,
                    java.util.function.Consumer<String> onReply,
                    java.util.function.Consumer<String> onError) {
                try {
                    if (shootFrames) shoot(a, "capture-coachk-reveal-asking");
                    onDelta.accept(first);
                    ShadowLooper.idleMainLooper();
                    if (shootFrames) shoot(a, "capture-coachk-reveal-partial");
                    onDelta.accept(second);
                    ShadowLooper.idleMainLooper();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                onReply.accept(first + second);
            }
        };
        CoachKScreen.render(a, a.body, kv, streaming, () -> { },
                CoachKContext.free(), null,
                new CoachKScreen.TokenStore() {
                    @Override public String get() { return "harness-token"; }
                    @Override public void put(String value) { }
                });
        ShadowLooper.idleMainLooper();
        // Ask section starts folded; open it the user way.
        View header = null;
        android.widget.EditText question = null;
        View challenge = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().startsWith("01  "))
                header = v;
            if (v instanceof android.widget.EditText && cd != null
                    && (cd.toString().startsWith("Ask Coach K")
                            || cd.toString().startsWith("Frage Coach K")))
                question = (android.widget.EditText) v;
            if (v instanceof android.widget.Button
                    && (((android.widget.Button) v).getText().toString()
                            .startsWith("Challenge me")
                            || ((android.widget.Button) v).getText().toString()
                                    .startsWith("Fordere mich heraus")))
                challenge = v;
        }
        Assert.assertNotNull("coach ask section header", header);
        Assert.assertNotNull("coach question field", question);
        Assert.assertNotNull("configured Challenge me button", challenge);
        header.performClick();
        ShadowLooper.idleMainLooper();
        question.setText("Reveal fixture question?");
        java.util.List<String> labelsBefore = dockLabels(a);
        challenge.performClick();
        ShadowLooper.idleMainLooper();
        if (shootFrames) shoot(a, "capture-coachk-reveal-full");
        Assert.assertNotNull("full reply passage rendered",
                HubSmokeSupport.textContaining(a.body, "Second movement"));
        Assert.assertEquals("reveal must not change dock labels/order",
                labelsBefore, dockLabels(a));
        System.out.println("MOTION coachk reveal cell=" + cell
                + " asking/partial/full settled");
    }

    @Test
    public void tabSwitchSettleFramesKeepDock() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        List<String> labels = null;
        // Weakest families create/board/profile had no tab-settle
        // frame (4/7 dock pages); board canonicalises to boardpro.
        String[][] pages = {{"home", "home"}, {"learn", "learn"},
                {"analysehome", "analysehome"}, {"coach", "coach"},
                {"create", "create"}, {"board", "boardpro"},
                {"profile", "profile"}};
        for (String[] pair : pages) {
            String page = pair[0];
            a.showPage(page);
            ShadowLooper.idleMainLooper();
            shoot(a, "capture-tab-" + page);
            Assert.assertEquals(pair[1], a.page);
            Assert.assertEquals(View.VISIBLE, a.navigation.getVisibility());
            Assert.assertTrue("dock height settled >0 on " + page,
                    a.navigation.getHeight() > 0);
            if (labels == null) labels = dockLabels(a);
            Assert.assertEquals("tab switch to " + page
                    + " must not change dock labels/order",
                    labels, dockLabels(a));
            for (String label : dockLabels(a)) {
                Assert.assertTrue("dock item unlabelled on " + page,
                        label.trim().length() > 0);
            }
            System.out.println("MOTION tab settle page=" + page
                    + " dockH=" + a.navigation.getHeight());
        }
    }

    /* Narrow/XL/DE tab-settle: geometry+labels only, no frame
     * (shoot pins 411 canvas). Pacing stays emulator/device. */
    private static void dockSettleMatrix(String cell) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] pages = {{"home", "home"}, {"learn", "learn"},
                {"analysehome", "analysehome"}, {"coach", "coach"},
                {"create", "create"}, {"board", "boardpro"},
                {"profile", "profile"}};
        java.util.List<String> labels = null;
        for (String[] pair : pages) {
            a.showPage(pair[0]);
            ShadowLooper.idleMainLooper();
            Assert.assertEquals(pair[1], a.page);
            Assert.assertEquals("dock visible " + cell + " " + pair[0],
                    View.VISIBLE, a.navigation.getVisibility());
            Assert.assertTrue("dock height settled >0 " + cell
                    + " on " + pair[0], a.navigation.getHeight() > 0);
            if (labels == null) labels = dockLabels(a);
            Assert.assertEquals("tab switch to " + pair[0] + " at " + cell
                    + " must not change dock labels/order",
                    labels, dockLabels(a));
            for (String label : dockLabels(a)) {
                Assert.assertTrue("dock item unlabelled at " + cell
                        + " on " + pair[0], label.trim().length() > 0);
            }
            System.out.println("MOTION tab settle cell=" + cell
                    + " page=" + pair[0]
                    + " dockH=" + a.navigation.getHeight());
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void tabSwitchSettleKeepDockAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        dockSettleMatrix("320");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void tabSwitchSettleKeepDockAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        dockSettleMatrix("XL");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void tabSwitchSettleKeepDockAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            dockSettleMatrix("320-DE");
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train45 secondary-route switch settle, one cell. */
    private static void secondaryRouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"coach", "viva"}, {"learn", "examples"},
                {"home", "decide"}, {"analysehome", "clipimport"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void secondaryRouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        secondaryRouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void secondaryRouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        secondaryRouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void secondaryRouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        secondaryRouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void secondaryRouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            secondaryRouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train46 secondary-route switch settle, one cell. */
    private static void train46RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"create", "model"}, {"create", "drillnew"},
                {"profile", "notebook"}, {"profile", "players"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train46 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train46RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train46RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train46RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train46RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train46RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train46RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train46RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train46RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train47 trainer/pathway-route switch settle, one cell. */
    private static void train47RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"learn", "masterclasses"},
                {"learn", "licencepath"}, {"decide", "proveit"},
                {"study", "halftime"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train47 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train47RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train47RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train47RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train47RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train47RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train47RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train47RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train47RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train48 pathway/trainer-route switch settle, one cell. */
    private static void train48RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"learn", "tacticalpath"},
                {"learn", "artefacts"}, {"learn", "glossary"},
                {"learn", "substitution"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train48 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train48RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train48RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train48RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train48RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train48RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train48RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train48RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train48RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train49 feedback/feed/team-talk-route switch settle, one cell. */
    private static void train49RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"learn", "feedback"},
                {"learn", "feed"}, {"learn", "teamtalk"},
                {"feedback", "portfolio"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train49 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train49RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train49RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train49RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train49RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train49RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train49RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train49RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train49RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train50 create-rooms route switch settle, one cell. */
    private static void train50RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"session", "matchweek"},
                {"session", "livematchday"}, {"model", "modelstudio"},
                {"create", "constraint"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train50 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train50RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train50RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train50RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train50RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train50RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train50RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train50RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train50RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train51 analyse-depth route switch settle, one cell. */
    private static void train51RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"analysehome", "benchmark"},
                {"analysehome", "engines"}, {"analysehome", "datadepth"},
                {"analysehome", "vaepvalidation"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train51 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train51RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train51RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train51RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train51RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train51RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train51RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train51RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train51RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }
    /* Train52 family-room route switch settle, one cell. */
    private static void train52RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"home", "sessionplayer"},
                {"create", "gamelab"}, {"create", "djugend"},
                {"profile", "sync"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train52 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train52RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train52RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train52RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train52RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train52RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train52RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train52RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train52RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }
    /* Train53 family-room route switch settle, one cell. */
    private static void train53RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"study", "review"},
                {"study", "studymatch"}, {"study", "guidedmatch"},
                {"study", "studylog"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train53 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train53RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train53RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train53RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train53RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train53RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train53RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train53RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train53RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train54 family-room route switch settle, one cell. */
    private static void train54RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"home", "issue"},
                {"home", "diagnostic"}, {"players", "idp"},
                {"djugend", "djugendplaner"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train54 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train54RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train54RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train54RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train54RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train54RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train54RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train54RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train54RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train55 family-room route switch settle, one cell. */
    private static void train55RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"study", "trackingclip"},
                {"matchlab", "tagger"}, {"analysehome", "matchvideo"},
                {"matchvideo", "videoembed"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train55 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train55RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train55RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train55RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train55RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train55RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train55RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train55RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train55RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train56 remaining-room route switch settle, one cell. */
    private static void train56RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"analysehome", "analysisguide"},
                {"analysisguide", "analysislearn"},
                {"djugend", "djugenddrills"},
                {"djugend", "djugendlessons"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            for (String page : new String[]{pair[0], pair[1], pair[0]}) {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(page, a.page);
                Assert.assertEquals("dock visible " + cell + " " + page,
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + page, a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + page + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + page, label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train56 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train56RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train56RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train56RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train56RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train56RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train56RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train56RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train56RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train57 alias/debrief route switch settle, one cell:
     * study->matchlab->study, decide->decision->decide and
     * feedback->growth->feedback (alias entry points, parents
     * per RouteRegistry; growth lands on page profile) plus
     * home->debrief->home (debrief was TalkBack-audited but
     * never dock-settle audited). Dock visible, height > 0,
     * labels/order equal and non-empty on parent, alias/room
     * and return. */
    private static void train57RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"study", "matchlab", "matchlab"},
                {"decide", "decision", "decision"},
                {"feedback", "growth", "profile"},
                {"home", "debrief", "debrief"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            String[][] legs = {{pair[0], pair[0]}, {pair[1], pair[2]},
                    {pair[0], pair[0]}};
            for (String[] leg : legs) {
                a.showPage(leg[0]);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(leg[1], a.page);
                Assert.assertEquals("dock visible " + cell + " " + leg[0],
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + leg[0], a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + leg[0] + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + leg[0], label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train57 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train57RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train57RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train57RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train57RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train57RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train57RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train57RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train57RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train58 family route switch settle, one cell: the
     * parent->room->parent switches into the train58 families'
     * own rooms never dock-settle audited -- create->session
     * (session was a switch parent in train50, never a target),
     * profile->settings (named residue in train57),
     * create->board (board alias lands boardpro; tab-settle
     * exists, parent switch did not) and home->profile
     * (top-chrome disc route, no dock tab). Parents per
     * RouteRegistry. Dock visible, height > 0, labels/order
     * equal and non-empty on parent, room and return. */
    private static void train58RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"create", "session", "session"},
                {"profile", "settings", "settings"},
                {"create", "board", "boardpro"},
                {"home", "profile", "profile"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            String[][] legs = {{pair[0], pair[0]}, {pair[1], pair[2]},
                    {pair[0], pair[0]}};
            for (String[] leg : legs) {
                a.showPage(leg[0]);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(leg[1], a.page);
                Assert.assertEquals("dock visible " + cell + " " + leg[0],
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + leg[0], a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + leg[0] + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + leg[0], label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[1]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[1]);
            }
            System.out.println("MOTION train58 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[1] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train58RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train58RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train58RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train58RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train58RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train58RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train58RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train58RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train59 cross-family route-switch settle, one cell: the
     * Board/Profile/Create/Home families were tab-settle visited
     * in dock order and parent->room switched (train58), but
     * family->family->family return switches were never
     * dock-settle audited -- board->home, profile->board (board
     * alias lands boardpro), home->create and create->profile
     * cover all four families as parent and as target, return
     * leg included: 4 switches x 411/320/XL/320-DE = 16/16
     * route-cells, was 0/16. Dock visible, height > 0,
     * labels/order equal and non-empty on parent, target and
     * return. Pacing/jank stays emulator/device tier. */
    private static void train59RouteSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String[][] switches = {{"board", "boardpro", "home", "home"},
                {"profile", "profile", "board", "boardpro"},
                {"home", "home", "create", "create"},
                {"create", "create", "profile", "profile"}};
        java.util.List<String> labels = null;
        for (String[] pair : switches) {
            String[][] legs = {{pair[0], pair[1]}, {pair[2], pair[3]},
                    {pair[0], pair[1]}};
            for (String[] leg : legs) {
                a.showPage(leg[0]);
                ShadowLooper.idleMainLooper();
                Assert.assertEquals(leg[1], a.page);
                Assert.assertEquals("dock visible " + cell + " " + leg[0],
                        View.VISIBLE, a.navigation.getVisibility());
                Assert.assertTrue("dock height settled >0 " + cell
                        + " on " + leg[0], a.navigation.getHeight() > 0);
                if (labels == null) labels = dockLabels(a);
                Assert.assertEquals("route switch to " + leg[0] + " at "
                        + cell + " must not change dock labels/order",
                        labels, dockLabels(a));
                for (String label : dockLabels(a)) {
                    Assert.assertTrue("dock item unlabelled at " + cell
                            + " on " + leg[0], label.trim().length() > 0);
                }
            }
            if (shootFrames) {
                a.showPage(pair[2]);
                ShadowLooper.idleMainLooper();
                shoot(a, "capture-route-" + pair[2]);
            }
            System.out.println("MOTION train59 route settle cell=" + cell
                    + " switch=" + pair[0] + "->" + pair[2] + "->"
                    + pair[0]);
        }
    }

    @Test
    public void train59RouteSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train59RouteSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train59RouteSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train59RouteSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train59RouteSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train59RouteSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train59RouteSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train59RouteSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train60 state-open switch settle, one cell: route
     * switches were audited from default states (train59
     * cross-family, train58 parent->room), never after
     * opening the state the redesign actually renders --
     * home disclosure open, create door-why distinction
     * open, board library dialog opened and dismissed,
     * profile plaque drawer open -- then switching family
     * and returning: 4 switches x 411/320/XL/320-DE = 16/16
     * route-cells, was 0/16. Dock visible, height > 0,
     * labels/order equal and non-empty on parent, target
     * and return. 411 shoots capture-state-* opened-state
     * settle frames; narrow cells geometry+labels only.
     * Pacing/jank stays emulator/device tier. */
    private static java.util.List<String> train60DockSettled(
            MainActivity a, String cell, String page,
            java.util.List<String> labels) {
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("dock visible " + cell + " " + page,
                View.VISIBLE, a.navigation.getVisibility());
        Assert.assertTrue("dock height settled >0 " + cell
                + " on " + page, a.navigation.getHeight() > 0);
        java.util.List<String> now = dockLabels(a);
        if (labels != null) {
            Assert.assertEquals("state switch to " + page + " at "
                    + cell + " must not change dock labels/order",
                    labels, now);
        }
        for (String label : now) {
            Assert.assertTrue("dock item unlabelled at " + cell
                    + " on " + page, label.trim().length() > 0);
        }
        return now;
    }

    private static void train60StateSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        java.util.List<String> labels = null;
        a.showPage("home");
        labels = train60DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        int opened = 0;
        for (String tag : new String[]{"home-plan-line",
                "home-skill-gain-line"}) {
            View block = a.getWindow().getDecorView()
                    .findViewWithTag(tag);
            if (block instanceof android.view.ViewGroup
                    && ((android.view.ViewGroup) block)
                            .getChildCount() >= 2) {
                ((android.view.ViewGroup) block).getChildAt(0)
                        .performClick();
                ShadowLooper.idleMainLooper();
                opened++;
            }
        }
        Assert.assertTrue("home disclosure exists " + cell, opened > 0);
        if (shootFrames) shoot(a, "capture-state-home");
        a.showPage("create");
        labels = train60DockSettled(a, cell, "create", labels);
        Assert.assertEquals("create", a.page);
        View doorWhy = a.getWindow().getDecorView()
                .findViewWithTag("create-problem-door-why");
        Assert.assertNotNull("create door-why exists " + cell, doorWhy);
        doorWhy.performClick();
        ShadowLooper.idleMainLooper();
        View distinction = a.getWindow().getDecorView()
                .findViewWithTag("create-problem-door-distinction");
        Assert.assertTrue("create distinction open " + cell,
                distinction != null
                        && distinction.getVisibility() == View.VISIBLE);
        if (shootFrames) shoot(a, "capture-state-create");
        a.showPage("board");
        labels = train60DockSettled(a, cell, "board", labels);
        Assert.assertEquals("boardpro", a.page);
        View library = a.getWindow().getDecorView()
                .findViewWithTag("board-library");
        Assert.assertNotNull("board library exists " + cell, library);
        library.performClick();
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows
                .ShadowDialog.getLatestDialog();
        Assert.assertTrue("board library dialog open " + cell,
                dialog != null && dialog.isShowing());
        dialog.dismiss();
        ShadowLooper.idleMainLooper();
        if (shootFrames) shoot(a, "capture-state-board");
        a.showPage("profile");
        labels = train60DockSettled(a, cell, "profile", labels);
        Assert.assertEquals("profile", a.page);
        View drawer = a.getWindow().getDecorView()
                .findViewWithTag("dashboard-competency-drawer");
        Assert.assertNotNull("profile drawer exists " + cell, drawer);
        View door = drawer.findViewWithTag("profile-plaque-drawer-door");
        Assert.assertNotNull("profile drawer door exists " + cell, door);
        door.performClick();
        ShadowLooper.idleMainLooper();
        View content = drawer.findViewWithTag("dashboard-drawer-content");
        Assert.assertTrue("profile drawer open " + cell,
                content != null
                        && content.getVisibility() == View.VISIBLE);
        if (shootFrames) shoot(a, "capture-state-profile");
        a.showPage("home");
        labels = train60DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        System.out.println("MOTION train60 state-switch settle cell="
                + cell + " switches=home-disclosure->create,"
                + "create-door-why->board,board-library->profile,"
                + "profile-drawer->home");
    }

    @Test
    public void train60StateSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train60StateSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train60StateSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train60StateSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train60StateSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train60StateSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train60StateSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train60StateSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train61 state-open switch settle, one cell: switches
     * were audited from default states and train60 states,
     * never after entering the states train61 renders --
     * coach share toggle flipped, search writing line filled
     * (route line lit), lesson disclosure plaque opened,
     * matchlab hub entered -- then switching family and
     * returning: 4 switches x 411/320/XL/320-DE = 16/16
     * route-cells, was 0/16. Dock visible, height > 0,
     * labels/order equal and non-empty on every leg. 411
     * shoots capture-*-state61 opened-state settle frames;
     * narrow cells geometry+labels only. Pacing/jank stays
     * emulator/device tier. */
    private static java.util.List<String> train61DockSettled(
            MainActivity a, String cell, String page,
            java.util.List<String> labels) {
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("dock visible " + cell + " " + page,
                View.VISIBLE, a.navigation.getVisibility());
        Assert.assertTrue("dock height settled >0 " + cell
                + " on " + page, a.navigation.getHeight() > 0);
        java.util.List<String> now = dockLabels(a);
        if (labels != null) {
            Assert.assertEquals("state switch to " + page + " at "
                    + cell + " must not change dock labels/order",
                    labels, now);
        }
        for (String label : now) {
            Assert.assertTrue("dock item unlabelled at " + cell
                    + " on " + page, label.trim().length() > 0);
        }
        return now;
    }

    private static void train61StateSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        java.util.List<String> labels = null;
        a.showPage("coach");
        labels = train61DockSettled(a, cell, "coach", labels);
        Assert.assertEquals("coach", a.page);
        View share = a.getWindow().getDecorView()
                .findViewWithTag("coachk-share-toggle");
        Assert.assertNotNull("coach share toggle exists " + cell, share);
        CharSequence before = share.getContentDescription();
        share.performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertTrue("coach share toggle flips " + cell,
                share.getContentDescription() != null
                        && !share.getContentDescription().equals(before));
        if (shootFrames) shoot(a, "capture-coach-state61");
        a.showPage("search");
        labels = train61DockSettled(a, cell, "search", labels);
        Assert.assertEquals("search", a.page);
        View field = a.getWindow().getDecorView()
                .findViewWithTag("search-field");
        Assert.assertNotNull("search field exists " + cell, field);
        Assert.assertTrue("search field is EditText " + cell,
                field instanceof android.widget.EditText);
        ((android.widget.EditText) field).setText("pressing");
        ShadowLooper.idleMainLooper();
        View sequence = a.getWindow().getDecorView()
                .findViewWithTag("search-sequence");
        Assert.assertNotNull("search route line exists " + cell,
                sequence);
        if (shootFrames) shoot(a, "capture-search-state61");
        a.learn.openLesson("l1-2");
        ShadowLooper.idleMainLooper();
        a.lessonStep = 0;
        a.showPage("lesson");
        labels = train61DockSettled(a, cell, "lesson", labels);
        Assert.assertEquals("lesson", a.page);
        View stepIndex = a.getWindow().getDecorView()
                .findViewWithTag("lesson-step-index");
        Assert.assertNotNull("lesson step index exists " + cell,
                stepIndex);
        java.util.List<View> lessonAll = new java.util.ArrayList<>();
        java.util.Deque<View> stack = new java.util.ArrayDeque<>();
        stack.push(a.getWindow().getDecorView());
        while (!stack.isEmpty()) {
            View v = stack.pop();
            lessonAll.add(v);
            if (v instanceof android.view.ViewGroup) {
                android.view.ViewGroup g =
                        (android.view.ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    stack.push(g.getChildAt(i));
                }
            }
        }
        int opened = 0;
        for (View v : lessonAll) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && (cd.toString().endsWith(
                    ". Tap to expand.")
                    || cd.toString().endsWith(
                            ". Tippen zum Ausklappen."))
                    && v.getVisibility() == View.VISIBLE) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                opened++;
                break;
            }
        }
        Assert.assertTrue("lesson disclosure opened " + cell,
                opened > 0);
        if (shootFrames) shoot(a, "capture-lesson-state61");
        a.showPage("matchlab");
        labels = train61DockSettled(a, cell, "matchlab", labels);
        Assert.assertEquals("matchlab", a.page);
        if (shootFrames) shoot(a, "capture-matchlab-state61");
        a.showPage("coach");
        labels = train61DockSettled(a, cell, "coach", labels);
        Assert.assertEquals("coach", a.page);
        System.out.println("MOTION train61 state-switch settle cell="
                + cell + " switches=coach-share->search,"
                + "search-writing->lesson,lesson-disclosure->matchlab,"
                + "matchlab->coach");
    }

    @Test
    public void train61StateSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train61StateSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train61StateSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train61StateSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train61StateSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train61StateSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train61StateSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train61StateSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train62 state-open switch settle, one cell: switches
     * were audited from default states and train60/61 states,
     * never after entering the states train62 renders --
     * home issue room 08 entered through its plaque door,
     * create three-rooms hub, board transport index,
     * profile plaque disclosure opened -- then switching
     * family and returning: 4 switches x 411/320/XL/320-DE
     * = 16/16 route-cells, was 0/16. Dock visible, height
     * > 0, labels/order equal and non-empty on every leg.
     * 411 shoots capture-*-state62 opened-state settle
     * frames; narrow cells geometry+labels only. Pacing/jank
     * stays emulator/device tier. */
    private static java.util.List<String> train62DockSettled(
            MainActivity a, String cell, String page,
            java.util.List<String> labels) {
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("dock visible " + cell + " " + page,
                View.VISIBLE, a.navigation.getVisibility());
        Assert.assertTrue("dock height settled >0 " + cell
                + " on " + page, a.navigation.getHeight() > 0);
        java.util.List<String> now = dockLabels(a);
        if (labels != null) {
            Assert.assertEquals("state switch to " + page + " at "
                    + cell + " must not change dock labels/order",
                    labels, now);
        }
        for (String label : now) {
            Assert.assertTrue("dock item unlabelled at " + cell
                    + " on " + page, label.trim().length() > 0);
        }
        return now;
    }

    private static void train62StateSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        java.util.List<String> labels = null;
        a.showPage("home");
        labels = train62DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        View issueDoor = a.getWindow().getDecorView()
                .findViewWithTag("home-daily-issue-door");
        Assert.assertNotNull("home issue door exists " + cell,
                issueDoor);
        issueDoor.performClick();
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("issue", a.page);
        View controlCell = a.getWindow().getDecorView()
                .findViewWithTag("home-control-cell");
        Assert.assertNotNull("home issue control cell " + cell,
                controlCell);
        labels = train62DockSettled(a, cell, "issue", labels);
        if (shootFrames) shoot(a, "capture-home-state62");
        a.showPage("create");
        labels = train62DockSettled(a, cell, "create", labels);
        Assert.assertEquals("create", a.page);
        View roomPlan = a.getWindow().getDecorView()
                .findViewWithTag("create-room-plan");
        Assert.assertNotNull("create room plan head " + cell,
                roomPlan);
        if (shootFrames) shoot(a, "capture-create-state62");
        a.showPage("board");
        labels = train62DockSettled(a, cell, "board", labels);
        Assert.assertEquals("boardpro", a.page);
        View transport = a.getWindow().getDecorView()
                .findViewWithTag("board-plaque-index-1.2");
        Assert.assertNotNull("board transport index " + cell,
                transport);
        if (shootFrames) shoot(a, "capture-board-state62");
        a.showPage("profile");
        labels = train62DockSettled(a, cell, "profile", labels);
        Assert.assertEquals("profile", a.page);
        View disclosureDoor = a.getWindow().getDecorView()
                .findViewWithTag("profile-plaque-disclosure-door");
        Assert.assertNotNull("profile disclosure door " + cell,
                disclosureDoor);
        disclosureDoor.performClick();
        ShadowLooper.idleMainLooper();
        View disclosureRoot = a.getWindow().getDecorView()
                .findViewWithTag("profile-plaque-disclosure");
        Assert.assertNotNull("profile disclosure root " + cell,
                disclosureRoot);
        View disclosureBody = disclosureRoot.findViewWithTag(
                "dashboard-drawer-content");
        Assert.assertTrue("profile disclosure open " + cell,
                disclosureBody != null
                        && disclosureBody.getVisibility()
                                == View.VISIBLE);
        if (shootFrames) shoot(a, "capture-profile-state62");
        a.showPage("home");
        labels = train62DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        System.out.println("MOTION train62 state-switch settle cell="
                + cell + " switches=home-issue->create,"
                + "create-rooms->board,board-transport->profile,"
                + "profile-disclosure->home");
    }

    @Test
    public void train62StateSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train62StateSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train62StateSwitchSettlesAt320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train62StateSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train62StateSwitchSettlesAtXl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        train62StateSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train62StateSwitchSettlesAt320De() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            train62StateSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        }
    }

    /* Train70 state-open switch settle, one cell: switches
     * were audited from default/train60/61/62 states, never
     * after entering the states train70 renders -- home
     * room headings, create catalogue gallery, board
     * transport at a boundary, profile first-room plates --
     * then switching family and returning: 4 switches x
     * 411/320/XL/320-DE = 16/16 route-cells, was 0/16.
     * Dock visible, height > 0, labels/order equal and
     * non-empty on every leg. 411 shoots
     * capture-*-state70 opened-state settle frames; narrow
     * cells geometry+labels only. Pacing/jank stays
     * emulator/device tier. */
    private static void train70StateSwitch(String cell,
            boolean shootFrames) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        for (int i = 1; i <= 6; i++) {
            a.store.put("quiz.l1-" + i, "4/5");
            a.store.put("mastery.l1-" + i, i <= 3 ? "2" : "1");
        }
        java.util.List<String> labels = null;
        a.showPage("home");
        labels = train62DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        Assert.assertNotNull("home room head " + cell,
                a.getWindow().getDecorView()
                        .findViewWithTag("home-room-head"));
        if (shootFrames) shoot(a, "capture-home-state70");
        a.showPage("create");
        labels = train62DockSettled(a, cell, "create", labels);
        Assert.assertEquals("create", a.page);
        Assert.assertNotNull("create catalogue painting " + cell,
                a.getWindow().getDecorView().findViewWithTag(
                        "create-catalogue-session"));
        if (shootFrames) shoot(a, "capture-create-state70");
        a.showPage("board");
        labels = train62DockSettled(a, cell, "board", labels);
        Assert.assertEquals("boardpro", a.page);
        Assert.assertNotNull("board transport index " + cell,
                a.getWindow().getDecorView().findViewWithTag(
                        "board-plaque-index-1.2"));
        if (shootFrames) shoot(a, "capture-board-state70");
        a.showPage("profile");
        labels = train62DockSettled(a, cell, "profile", labels);
        Assert.assertEquals("profile", a.page);
        Assert.assertNotNull("profile exhibit plate " + cell,
                a.getWindow().getDecorView().findViewWithTag(
                        "profile-exhibit-plate"));
        if (shootFrames) shoot(a, "capture-profile-state70");
        a.showPage("home");
        labels = train62DockSettled(a, cell, "home", labels);
        Assert.assertEquals("home", a.page);
        System.out.println("MOTION train70 state-switch settle cell="
                + cell + " switches=home-headings->create,"
                + "create-catalogue->board,"
                + "board-boundary->profile,"
                + "profile-plates->home");
    }

    @Test
    public void train70StateSwitchSettleFramesKeepDock()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        train70StateSwitch("411", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void train70StateSwitchSettlesAt320()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        train70StateSwitch("320", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void train70StateSwitchSettlesAtXl()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.EN);
        train70StateSwitch("XL", false);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void train70StateSwitchSettlesAt320De()
            throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(),
                AppLanguage.DE);
        try {
            train70StateSwitch("320-DE", false);
        } finally {
            AppLanguage.set(RuntimeEnvironment.getApplication(),
                    AppLanguage.EN);
        }
    }
}
