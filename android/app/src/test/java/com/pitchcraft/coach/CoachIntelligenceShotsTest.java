package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Compact visual component checks and pixels for human inspection at both text scales. Seeded numbers
 * are example stored values; the one model string is EXAMPLE DATA, not a Coach K reply. No live call.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CoachIntelligenceShotsTest {
    /** EXAMPLE DATA, not an AI reply: used only to check that untrusted text renders inside its label. */
    private static final String EXAMPLE_MODEL_TEXT =
            "EXAMPLE DATA (not a Coach K reply): Which logged situation do you want to look at first?";

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static MapStore seededStore() {
        MapStore store = new MapStore();
        store.put("quiz.a", "1/5");
        store.put("quiz.b", "5/5");
        store.put("mastery.b", "3");
        store.put("practice.b", "1");
        store.put("board.scenario", "{\"name\":\"Press trap\",\"workflow\":{\"problem\":\"We lose it deep\"},"
                + "\"phases\":[{\"name\":\"Phase 1\",\"objects\":[{\"type\":\"player\"}],\"arrows\":[],\"zones\":[]}]}");
        store.put("match.events", "[{\"type\":\"Shot\"},{\"type\":\"Turnover\"},{\"type\":\"Press\"}]");
        store.put("model.build", "Play out from the back.");
        return store;
    }

    private static JSONArray tracks() throws Exception {
        return new JSONArray("[{\"id\":\"t1\",\"name\":\"Pressing\",\"lessons\":["
                + "{\"id\":\"a\",\"name\":\"Trigger\"},{\"id\":\"b\",\"name\":\"Cover\"}]}]");
    }

    private static void save(Activity a, LinearLayout root, String name) throws Exception {
        int width = 1080;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertTrue("measured height must be positive", root.getMeasuredHeight() > 0);
        root.layout(0, 0, width, root.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(width, root.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, out));
        }
    }

    private static LinearLayout shell(Activity a) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(TrequoTheme.BG);
        int p = TrequoTheme.space(a, 4);
        root.setPadding(p, p, p, p);
        return root;
    }

    private static void add(LinearLayout root, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = TrequoTheme.space(root.getContext(), 4);
        root.addView(v, lp);
    }

    private static CoachIntelligenceView view(Activity a, String env) throws Exception {
        return new CoachIntelligenceView(a,
                CoachIntelligenceEvidence.collect(seededStore(), tracks(), env), env);
    }

    private static void renderPanels(String name) throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        TrequoTheme.applyAccentTheme(a);
        LinearLayout root = shell(a);
        String[] envs = {CoachIntelligenceEvidence.ENV_LEARN, CoachIntelligenceEvidence.ENV_ANALYSE,
                CoachIntelligenceEvidence.ENV_BOARD, CoachIntelligenceEvidence.ENV_CREATE};
        for (String env : envs) add(root, view(a, env));
        CoachIntelligenceView empty = new CoachIntelligenceView(a,
                CoachIntelligenceEvidence.collect(new MapStore(), tracks(), CoachIntelligenceEvidence.ENV_LEARN),
                CoachIntelligenceEvidence.ENV_LEARN);
        add(root, empty);
        CoachIntelligenceView output = view(a, CoachIntelligenceEvidence.ENV_LEARN);
        output.bindModelOutput(CoachIntelligenceOutput.validate(EXAMPLE_MODEL_TEXT, ""));
        add(root, output);
        save(a, root, name);
    }

    private static void renderStates(String name) throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        TrequoTheme.applyAccentTheme(a);
        LinearLayout root = shell(a);
        String[] states = {"loading", "empty", "success", "failure", "interruption", "recovery"};
        for (String state : states) {
            CoachIntelligenceView v = view(a, CoachIntelligenceEvidence.ENV_ANALYSE);
            v.setState(state);
            add(root, v);
        }
        save(a, root, name);
    }

    @Test public void rendersAt10() throws Exception { renderPanels("coach-intelligence-1.0"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersAt13() throws Exception { renderPanels("coach-intelligence-1.3"); }
    @Test public void rendersStatesAt10() throws Exception { renderStates("coach-intelligence-states-1.0"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void rendersStatesAt13() throws Exception { renderStates("coach-intelligence-states-1.3"); }

    private static void collect(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void environmentsHaveDistinctIdentitiesAndNoChatComposer() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        String[][] expected = {
                {CoachIntelligenceEvidence.ENV_LEARN, "Read the moment. Find the third man."},
                {CoachIntelligenceEvidence.ENV_ANALYSE, "Evidence before interpretation."},
                {CoachIntelligenceEvidence.ENV_BOARD, "The pitch is the interface."},
                {CoachIntelligenceEvidence.ENV_CREATE, "From match problem to training objective."}};
        Set<String> headlines = new HashSet<>();
        for (String[] pair : expected) {
            CoachIntelligenceView v = view(a, pair[0]);
            List<String> text = new ArrayList<>();
            collect(v, text);
            String joined = text.toString();
            assertTrue(pair[0] + " identity", v.getContentDescription().toString().contains(pair[1]));
            assertTrue(pair[0] + " intelligence label", joined.contains("TREQUO EVIDENCE"));
            assertFalse("no AI badge", joined.contains("COACH K"));
            assertFalse("no chat composer", joined.contains("Prepare context"));
            assertTrue(v.headline(), v.headline().length() <= 28);
            headlines.add(v.headline());
        }
        assertEquals("four distinct short headlines", 4, headlines.size());
    }

    @Test
    public void detailsStartCollapsedAndKeepEveryFactInAccessibilityText() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                seededStore(), tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        CoachIntelligenceView v = new CoachIntelligenceView(a, s, CoachIntelligenceEvidence.ENV_LEARN);
        assertFalse("details collapsed by default", v.detailsExpanded());
        String full = v.getContentDescription().toString();
        for (CoachIntelligenceEvidence.Fact f : s.facts) assertTrue(full, full.contains(f.value));
        assertTrue(full, full.contains(s.recommendations.get(0).why));
        assertTrue(full, full.contains(s.recommendations.get(0).objective));
        assertTrue(full, full.contains(s.limit));
        for (String q : s.questions) assertTrue(full, full.contains(q));
        v.toggleDetails();
        assertTrue(v.detailsExpanded());
        List<String> expanded = new ArrayList<>();
        collect(v, expanded);
        for (CoachIntelligenceEvidence.Fact f : s.facts) {
            boolean found = false;
            for (String line : expanded) if (line.contains(f.value)) found = true;
            assertTrue("drawer must hold every stored fact: " + f.value, found);
        }
        v.toggleDetails();
        assertFalse(v.detailsExpanded());
    }

    @Test
    public void sixStatesAreVisuallyDistinct() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        String[] states = {"loading", "empty", "success", "failure", "interruption", "recovery"};
        Set<String> descriptions = new HashSet<>();
        Set<Integer> colours = new HashSet<>();
        for (String state : states) {
            CoachIntelligenceView v = view(a, CoachIntelligenceEvidence.ENV_ANALYSE);
            v.setState(state);
            assertEquals(state, v.currentState());
            assertTrue(state + " state described", v.stateDescription().contains(state.toUpperCase()));
            descriptions.add(v.stateDescription());
            colours.add(v.stateColor());
        }
        assertEquals("six distinct state descriptions", 6, descriptions.size());
        assertEquals("six distinct state colours", 6, colours.size());
    }

    private static int heightOf(View v, int width) {
        v.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(8000, View.MeasureSpec.AT_MOST));
        return v.getMeasuredHeight();
    }

    @Test public void panelIsCompactAt10() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        assertTrue("height was " + heightOf(view(a, CoachIntelligenceEvidence.ENV_LEARN), 1080),
                heightOf(view(a, CoachIntelligenceEvidence.ENV_LEARN), 1080) <= 1600);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void panelIsCompactAt13() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        assertTrue("height was " + heightOf(view(a, CoachIntelligenceEvidence.ENV_LEARN), 1080),
                heightOf(view(a, CoachIntelligenceEvidence.ENV_LEARN), 1080) <= 2100);
    }
}
