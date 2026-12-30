package com.pitchcraft.coach;

/* Render check for the intelligent scenario brief at 1.0x and 1.3x text.
   JVM/Robolectric pixels for inspection only, not a device proof. */

import static org.junit.Assert.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Updated to the redesign: Session Designer actions are clickable TextViews since 46273b42 (SessionDesignActivity.java:325), not android Buttons.
public class SmartScenarioRenderTest {
    private static final int W = 1080, H = 2280;
    private static final String PROBLEM = "We lose the ball and do not press after losing it";

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean effectiveVisible(View v) {
        View c = v;
        while (c != null) {
            if (c.getVisibility() != View.VISIBLE) return false;
            if (c.getParent() instanceof View) c = (View) c.getParent(); else c = null;
        }
        return true;
    }

    private static void layout(Activity a) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
    }

    private static void shot(Activity a, String name) throws Exception {
        layout(a);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void render(String tag) throws Exception {
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        List<View> views = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), views);
        for (View v : views) {
            if (v instanceof EditText && (((EditText) v).getInputType() & android.text.InputType.TYPE_CLASS_NUMBER) == 0) {
                ((EditText) v).setText(PROBLEM);
                break;
            }
        }
        for (View v : views) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()
                    && "Just generate (fast tool — skip the mission)".equals(((TextView) v).getText().toString())) {
                v.performClick();
                break;
            }
        }
        ShadowLooper.idleMainLooper();
        layout(a);
        views.clear();
        collect(a.getWindow().getDecorView(), views);
        boolean brief = false;
        for (View v : views) {
            if (!(v instanceof TextView) || !effectiveVisible(v)) continue;
            TextView t = (TextView) v;
            assertTrue(tag + " text wider than screen: " + t.getText(), t.getMeasuredWidth() <= W);
            assertTrue(tag + " text collapsed: " + t.getText(), t.getMeasuredHeight() > 0);
            if (t.getText().toString().contains("Scenario fit")) brief = true;
        }
        assertTrue(tag + " scenario brief missing", brief);
        shot(a, "smart-scenario-" + tag);
    }

    private void renderPanel(String tag, boolean expanded) throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        org.json.JSONObject templates = new CurriculumRepository(ctx).boardTemplates();
        PitchBoardView board = new PitchBoardView(ctx);
        board.applyTemplate(templates.optJSONArray("High press & win (2 phases)"));
        SmartScenarioPanel panel = new SmartScenarioPanel(ctx, templates);
        panel.bind(PROBLEM, board);
        if (expanded) panel.setExpanded(true);
        LinearLayout host = new LinearLayout(ctx);
        host.setOrientation(LinearLayout.VERTICAL);
        host.setBackgroundColor(TrequoTheme.BG);
        host.addView(panel);
        host.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        host.layout(0, 0, host.getMeasuredWidth(), host.getMeasuredHeight());
        assertTrue(tag + " panel too tall to inspect", host.getMeasuredHeight() < H * 2);
        Bitmap bmp = Bitmap.createBitmap(host.getMeasuredWidth(), host.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        host.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir,
                "smart-board-panel-" + tag + (expanded ? "-detail" : "") + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void renderHandoff(String tag) throws Exception {
        String weakness = "We lose the ball in midfield and do not press after losing it";
        org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", android.content.Context.MODE_PRIVATE)
                .edit().putString(MatchAnalysisNotes.KEY, new org.json.JSONObject()
                        .put("sets", new org.json.JSONArray().put(new org.json.JSONObject()
                                .put("ids", new org.json.JSONArray().put("evt-1"))
                                .put("areas", new org.json.JSONObject().put("weaknesses", weakness))))
                        .toString()).commit();
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        layout(a);
        java.util.List<View> views = new java.util.ArrayList<>();
        collect(a.getWindow().getDecorView(), views);
        boolean handoff = false;
        for (View v : views) {
            if (!(v instanceof TextView) || !effectiveVisible(v)) continue;
            TextView t = (TextView) v;
            assertTrue(tag + " text wider than screen: " + t.getText(), t.getMeasuredWidth() <= W);
            assertTrue(tag + " text collapsed: " + t.getText(), t.getMeasuredHeight() > 0);
            if (t.getText().toString().contains("FROM YOUR MATCH ANALYSIS")) handoff = true;
        }
        assertTrue(tag + " analysis handoff missing", handoff);
        shot(a, "smart-handoff-" + tag);
    }

    @Test public void rendersAtNormalText() throws Exception { render("1x"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersAtLargeText() throws Exception { render("13x"); }

    @Test public void rendersBoardPanelAtNormalText() throws Exception { renderPanel("1x", false); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersBoardPanelAtLargeText() throws Exception { renderPanel("13x", false); }

    @Test public void rendersBoardPanelDetailAtNormalText() throws Exception { renderPanel("1x", true); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersBoardPanelDetailAtLargeText() throws Exception { renderPanel("13x", true); }

    @Test public void rendersHandoffAtNormalText() throws Exception { renderHandoff("1x"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersHandoffAtLargeText() throws Exception { renderHandoff("13x"); }
}
