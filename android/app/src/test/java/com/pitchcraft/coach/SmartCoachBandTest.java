package com.pitchcraft.coach;

/* Fail-first: Coach K intelligence must appear as a collapsed band beside the
   live Board insight and inside Create, with environment identity and all six
   explicit states. Every line comes from CoachIntelligenceEvidence over stored
   data; no live endpoint and no invented evidence. */

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Updated to the redesign: Session Designer actions are clickable TextViews since 46273b42 (SessionDesignActivity.java:325), not android Buttons.
public class SmartCoachBandTest {
    private static final int W = 1080, H = 2280;

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> views(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static String text(View root) {
        StringBuilder b = new StringBuilder();
        for (View v : views(root)) if (v instanceof TextView) b.append(((TextView) v).getText()).append('\n');
        return b.toString();
    }

    private static boolean has(View root, String part) { return text(root).contains(part); }

    @Test public void boardHubShowsBoardIdentityBand() throws Exception {
        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        prefs.edit().putString("workflow.active", new JSONObject()
                .put("status", "active").put("problem", "We lose the ball after winning it")
                .put("stages", new JSONObject()).toString()).commit();
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board"); // classic board hub band; Create card opens boardpro (fix162)
        assertTrue("board hub must carry the board intelligence identity",
                has(a.body, "TACTICAL BOARD · EVIDENCE"));
        assertTrue("the pitch stays primary: reading collapsed by default",
                has(a.body, "Show evidence summary"));
        SmartCoachBand band = null;
        for (View v : views(a.body)) if (v instanceof SmartCoachBand) { band = (SmartCoachBand) v; break; }
        assertNotNull("board band is present beside the insight panel", band);
        assertFalse("no recommendation detail before the coach opens it", band.isExpanded());
    }

    @Test public void createFormShowsCreateIdentityBand() {
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        assertTrue("Create must carry the Create intelligence identity",
                has(a.findViewById(android.R.id.content), "CREATE · EVIDENCE"));
        assertTrue(has(a.findViewById(android.R.id.content), "Show evidence summary"));
    }

    @Test public void createBandFeedsObjectiveWithoutRetyping() throws Exception {
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        View root = a.findViewById(android.R.id.content);
        for (View v : views(root)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & android.text.InputType.TYPE_CLASS_NUMBER) == 0) {
                ((EditText) v).setText("We lose the ball and do not press after losing it"); break;
            }
        }
        for (View v : views(root)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()
                    && "Just generate (fast tool — skip the mission)".equals(((TextView) v).getText().toString())) {
                v.performClick(); break;
            }
        }
        ShadowLooper.idleMainLooper();
        boolean opened = false;
        for (View v : views(root)) {
            if (v instanceof TextView && "Show evidence summary".equals(((TextView) v).getText().toString())) {
                v.performClick(); opened = true; break;
            }
        }
        assertTrue("Coach K band opens", opened);
        ShadowLooper.idleMainLooper();
        String expected = null;
        for (View v : views(root)) {
            if (v instanceof SmartCoachBand) { expected = ((SmartCoachBand) v).objective(); break; }
        }
        assertNotNull(expected);
        assertFalse(expected.isEmpty());
        Button use = null;
        for (View v : views(root)) {
            if (v instanceof Button && "smart-coach-use-objective".equals(String.valueOf(v.getTag()))) {
                use = (Button) v; break;
            }
        }
        assertNotNull("Create band offers the stored objective", use);
        use.performClick();
        for (View v : views(root)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable() && "Save notes".equals(((TextView) v).getText().toString())) {
                v.performClick(); break;
            }
        }
        ShadowLooper.idleMainLooper();
        String objective = null;
        for (View v : views(root)) {
            if (v instanceof EditText && "Objective for this session".equals(String.valueOf(((EditText) v).getHint()))) {
                objective = ((EditText) v).getText().toString(); break;
            }
        }
        assertEquals("one tap fills the objective from stored evidence", expected, objective);
        assertFalse("no invented numbers in the objective", objective.matches(".*\\d+.*"));
    }

    private void renderBand(String environment, String tag) throws Exception {
        android.content.Context ctx = RuntimeEnvironment.getApplication();
        SmartCoachBand band = SmartCoachBand.forEnvironment(ctx, environment, null);
        band.setExpanded(true);
        android.widget.LinearLayout host = new android.widget.LinearLayout(ctx);
        host.setOrientation(android.widget.LinearLayout.VERTICAL);
        host.setBackgroundColor(TrequoTheme.BG);
        host.addView(band);
        host.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        host.layout(0, 0, host.getMeasuredWidth(), host.getMeasuredHeight());
        assertTrue(tag + " band too tall", host.getMeasuredHeight() < H * 2);
        for (View v : views(host)) {
            if (v instanceof TextView && v.getVisibility() == View.VISIBLE) {
                assertTrue(tag + " clipped text", v.getMeasuredWidth() <= W);
            }
        }
        Bitmap bmp = Bitmap.createBitmap(host.getMeasuredWidth(), host.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        host.draw(new Canvas(bmp));
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir,
                "coach-band-" + environment + "-" + tag + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersBoardBandAtNormalText() throws Exception {
        renderBand(CoachIntelligenceEvidence.ENV_BOARD, "1x");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersBoardBandAtLargeText() throws Exception { renderBand(CoachIntelligenceEvidence.ENV_BOARD, "13x"); }

    @Test public void rendersCreateBandAtNormalText() throws Exception {
        renderBand(CoachIntelligenceEvidence.ENV_CREATE, "1x");
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersCreateBandAtLargeText() throws Exception { renderBand(CoachIntelligenceEvidence.ENV_CREATE, "13x"); }

    @Test public void objectiveButtonIsALearningCta() {
        // Lane A (ui-ux-transformation, 3 Dec 2026): "Use this objective" is the learning CTA —
        // icon-first: a gold circle with an arrow, 52dp, the words in the content description.
        // Lane T2 (4 Dec 2026): the circle is gold on purple — accent fill, on-accent arrow.
        android.content.Context ctx = RuntimeEnvironment.getApplication();
        SmartCoachBand band = SmartCoachBand.forEnvironment(ctx,
                CoachIntelligenceEvidence.ENV_CREATE, objective -> { });
        band.setExpanded(true);
        Button use = null;
        for (View v : views(band)) {
            if (v instanceof Button && "smart-coach-use-objective".equals(String.valueOf(v.getTag()))) {
                use = (Button) v; break;
            }
        }
        assertNotNull("Create band offers the stored objective as a CTA", use);
        assertEquals("icon-first: the objective CTA is an arrow, not a labelled pill",
                "\u2192", use.getText().toString());
        int minTouchPx = Math.round(48 * ctx.getResources().getDisplayMetrics().density);
        assertTrue("the objective CTA must be at least a 48dp touch target",
                use.getMinimumHeight() >= minTouchPx);
        assertTrue("the objective CTA must be at least a 48dp touch target wide",
                use.getMinimumWidth() >= minTouchPx);
        assertEquals("smart-coach-use-objective", String.valueOf(use.getTag()));
        assertTrue("the objective CTA must read as the next learning step",
                String.valueOf(use.getContentDescription()).contains("learning step"));
        assertEquals("the objective CTA is gold on purple: dark arrow on the accent fill",
                TrequoTheme.onAccent(), use.getCurrentTextColor());
        assertTrue("the objective CTA fill is a round accent drawable",
                use.getBackground() instanceof android.graphics.drawable.GradientDrawable);
        assertEquals("the objective CTA fill is the accent",
                TrequoTheme.accent(),
                ((android.graphics.drawable.GradientDrawable) use.getBackground()).getColor().getDefaultColor());
    }

    @Test public void bandExposesAllSixCompleteStates() {
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        SmartCoachBand band = null;
        for (View v : views(a.findViewById(android.R.id.content))) {
            if (v instanceof SmartCoachBand) { band = (SmartCoachBand) v; break; }
        }
        assertNotNull(band);
        band.setExpanded(true);
        String[][] states = {{"loading", "PREPARING"}, {"empty", "NO EVIDENCE"}, {"success", "READY"},
                {"failure", "UNAVAILABLE"}, {"interruption", "PAUSED"}, {"recovery", "RESUMED"}};
        for (String[] state : states) {
            band.setState(state[0]);
            assertEquals(state[0], band.currentState());
            assertTrue("explicit state " + state[0], has(band, state[1]));
        }
    }
}
