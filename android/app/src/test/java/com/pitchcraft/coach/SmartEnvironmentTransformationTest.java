package com.pitchcraft.coach;

/* Fail-first transformation gate for the owner's Board/Create reference set:
   Board tools live on the pitch as a retractable contextual rail; Create shows
   the plan as a compact visual timeline instead of a wall of text cards. */

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SmartEnvironmentTransformationTest {
    private static final int W = 1080, H = 2280;

    private static void tap(PitchBoardView board, RectF r) {
        long now = android.os.SystemClock.uptimeMillis();
        board.onTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, r.centerX(), r.centerY(), 0));
        board.onTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_UP, r.centerX(), r.centerY(), 0));
    }

    @Test public void boardToolsAreContextualOnThePitch() {
        PitchBoardView board = new PitchBoardView(RuntimeEnvironment.getApplication());
        board.measure(1080, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        board.layout(0, 0, 1080, 700);
        assertFalse("rail starts retracted so the pitch is the interface", board.isChromeExpanded());
        tap(board, board.chromeRect());
        assertTrue("the rail opens on the pitch", board.isChromeExpanded());
        tap(board, board.chromeToolRect("run"));
        assertEquals("run", board.tool());
        tap(board, board.chromeRect());
        assertFalse("the rail retracts again", board.isChromeExpanded());
    }

    /** On-pitch chrome is touch-operated, so pill and every tool cell meet
     *  the 48dp floor, stay inside a 320dp-wide / 240dp-tall board (the
     *  video-screen board), never overlap, and each cell centre selects
     *  its own tool. Behaviour/geometry only, no string pins. */
    @Test public void boardChromeTargetsMeet48dpFloorAt320dp() {
        PitchBoardView board = new PitchBoardView(RuntimeEnvironment.getApplication());
        float density = board.getResources().getDisplayMetrics().density;
        int w = Math.round(320 * density), h = Math.round(240 * density);
        board.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        board.layout(0, 0, w, h);
        float floor = 48 * density - 0.5f;
        RectF pill = board.chromeRect();
        assertTrue("pill height " + pill.height() / density + "dp", pill.height() >= floor);
        assertTrue("pill width " + pill.width() / density + "dp", pill.width() >= floor);
        tap(board, pill);
        assertTrue(board.isChromeExpanded());
        String[] tools = {"move", "player", "them", "ball", "pass", "run", "defend", "erase"};
        RectF[] cells = new RectF[tools.length];
        for (int i = 0; i < tools.length; i++) {
            cells[i] = board.chromeToolRect(tools[i]);
            assertTrue(tools[i] + " width " + cells[i].width() / density + "dp", cells[i].width() >= floor);
            assertTrue(tools[i] + " height " + cells[i].height() / density + "dp", cells[i].height() >= floor);
            assertTrue(tools[i] + " inside board", cells[i].left >= 0 && cells[i].top >= 0
                    && cells[i].right <= w && cells[i].bottom <= h);
            for (int j = 0; j < i; j++)
                assertFalse(tools[i] + " overlaps " + tools[j], RectF.intersects(cells[i], cells[j]));
            tap(board, cells[i]);
            assertEquals(tools[i], board.tool());
        }
    }

    private static void shot(View view, String name) throws Exception {
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        assertTrue(name + " empty render", view.getMeasuredHeight() > 0);
        Bitmap bmp = Bitmap.createBitmap(view.getMeasuredWidth(), view.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        view.draw(new Canvas(bmp));
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersBoardContextualRailAtNormalText() throws Exception {
        PitchBoardView board = new PitchBoardView(RuntimeEnvironment.getApplication());
        tap(board, board.chromeRect());
        shot(board, "board-context-rail-1x");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersBoardContextualRailAtLargeText() throws Exception {
        PitchBoardView board = new PitchBoardView(RuntimeEnvironment.getApplication());
        tap(board, board.chromeRect());
        shot(board, "board-context-rail-13x");
    }

    @Test public void rendersCreateTimelineAtNormalText() throws Exception {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = "We lose the ball and do not press after losing it";
        shot(SmartSessionMap.from(RuntimeEnvironment.getApplication(), SessionDesignEngine.propose(in)).view(),
                "create-session-map-1x");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersCreateTimelineAtLargeText() throws Exception {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = "We lose the ball and do not press after losing it";
        shot(SmartSessionMap.from(RuntimeEnvironment.getApplication(), SessionDesignEngine.propose(in)).view(),
                "create-session-map-13x");
    }

    @Test public void createShowsVisualTimelineInsteadOfTextWall() {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = "We lose the ball and do not press after losing it";
        SessionDesignEngine.Plan plan = SessionDesignEngine.propose(in);
        SmartSessionMap map = SmartSessionMap.from(RuntimeEnvironment.getApplication(), plan);
        assertEquals(plan.steps.size(), map.blockCount());
        assertTrue("timeline covers the whole plan", map.minutes() > 0);
        assertNotNull(map.view());
    }
}
