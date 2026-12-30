package com.pitchcraft.coach;

/* Targeted regression for SessionDesignActivity (Instinct, 2026-11-25).
   Complements SessionOptInFlowTest (strict / cancel / accept) and does not repeat it:
   - minute edits survive a cancelled relax dialog and reset only after an accepted relax;
   - an imported review draft keeps its steps, consumes the handoff key, never touches
     pitchcraft.session.v1, and never offers the older-group option. */

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDesignRegressionTest {
    // u9 + game-first + this problem leaves the game step empty with hidden older-group drills
    static final String PROBLEM = "We lose the ball and do not press after losing it";
    static final String RELAX_PREFIX = "Show ";

    /** The older-group opt-in ("Show N older-group option(s) (your call)", SessionDesignActivity.java:915).
     * Since 46273b42 every Session Designer action is a TextView, so "Show evidence summary" also starts
     * with "Show "; the opt-in is the one whose label names the older-group option. */
    static TextView relax(Activity a) {
        for (View v : views(a)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()) {
                String t = ((TextView) v).getText().toString();
                if (t.startsWith(RELAX_PREFIX) && t.contains("older-group option")) return (TextView) v;
            }
        }
        return null;
    }

    static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    static List<View> views(Activity a) {
        List<View> out = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), out);
        return out;
    }

    static String allText(Activity a) {
        StringBuilder b = new StringBuilder();
        for (View v : views(a)) if (v instanceof TextView) b.append(((TextView) v).getText()).append('\n');
        return b.toString();
    }

    /* Test updated to the redesign: 46273b42 ("Builder gets a real button system (gold pill for the
     * one action)", SessionDesignActivity.java:340 button("Just generate (fast tool — skip the mission)", ...)))
     * draws the Session Designer's actions with TrequoUi.primaryButton / button(), which are clickable
     * TextViews, not android.widget.Button. The lookup accepts any clickable TextView; assertions unchanged. */
    static TextView button(Activity a, String startsWith) {
        for (View v : views(a)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()
                    && ((TextView) v).getText().toString().startsWith(startsWith)) return (TextView) v;
        }
        return null;
    }

    static List<EditText> minuteFields(Activity a) {
        List<EditText> out = new ArrayList<>();
        for (View v : views(a)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & InputType.TYPE_CLASS_NUMBER) != 0) out.add((EditText) v);
        }
        return out;
    }

    static ActivityController<SessionDesignActivity> generateU9() {
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class).create().start().resume();
        SessionDesignActivity a = c.get();
        for (View v : views(a)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & InputType.TYPE_CLASS_NUMBER) == 0) {
                ((EditText) v).setText(PROBLEM);
                break;
            }
        }
        ActivityStage.ChoiceField band = null;
        for (View v : views(a)) if (v instanceof ActivityStage.ChoiceField) { band = (ActivityStage.ChoiceField) v; break; }
        for (int i = 0; i < SessionDesignEngine.AGE_BANDS.size(); i++) {
            if ("u9".equals(SessionDesignEngine.AGE_BANDS.get(i).id)) band.setSelection(i);
        }
        button(a, "Just generate (fast tool — skip the mission)").performClick();
        ShadowLooper.idleMainLooper();
        return c;
    }

    @Test public void minuteEditsSurviveCancelAndResetOnlyAfterAcceptedRelax() {
        SessionDesignActivity a = generateU9().get();
        assertNotNull("strict plan must offer the opt-in", relax(a));
        EditText first = minuteFields(a).get(0);
        int original = Integer.parseInt(first.getText().toString());
        int edited = original == 12 ? 14 : 12;
        first.setText(String.valueOf(edited));
        first.onEditorAction(EditorInfo.IME_ACTION_DONE);
        ShadowLooper.idleMainLooper();
        assertEquals(String.valueOf(edited), minuteFields(a).get(0).getText().toString());

        // cancelled relax keeps the edit and the strict plan
        relax(a).performClick();
        assertNotNull(HubSmokeSupport.latestSheet());
        HubSmokeSupport.tapSheet("Keep strict");
        ShadowLooper.idleMainLooper();
        assertEquals("edit kept after Keep strict", String.valueOf(edited), minuteFields(a).get(0).getText().toString());
        assertNotNull("still strict, option still offered", relax(a));
        assertFalse(allText(a).contains("Shown at your choice"));

        // accepted relax rebuilds the plan: the edit is gone and the relax note is shown
        relax(a).performClick();
        HubSmokeSupport.tapSheet("Show them");
        ShadowLooper.idleMainLooper();
        assertEquals("edit reset after accepted relax", String.valueOf(original), minuteFields(a).get(0).getText().toString());
    }

    @Test public void importedDraftIsPreservedAndNeverOffersOlderGroupDrills() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = ctx.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        org.json.JSONObject draft = new org.json.JSONObject()
            .put("version", 1).put("source", "match-review")
            .put("problem", "We lose the ball and do not press after losing it")
            .put("principle", "Counter-press within five seconds")
            .put("band", "u9").put("minutes", 60).put("squad", 10)
            .put("steps", new org.json.JSONArray()
                .put(new org.json.JSONObject().put("name", "Review step alpha").put("minutes", 15).put("detail", "Alpha detail"))
                .put(new org.json.JSONObject().put("name", "Review step beta").put("minutes", 20).put("detail", "Beta detail")));
        prefs.edit().putString(SessionDesignStore.IMPORT_KEY, draft.toString()).commit();

        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class).create().start().resume().get();
        ShadowLooper.idleMainLooper();

        assertNull("import key is consumed once", prefs.getString(SessionDesignStore.IMPORT_KEY, null));
        assertNull("pitchcraft.session.v1 is never touched", prefs.getString("pitchcraft.session.v1", null));
        String text = allText(a);
        assertTrue(text.contains("Review step alpha"));
        assertTrue(text.contains("Review step beta"));
        assertTrue(text.indexOf("Review step alpha") < text.indexOf("Review step beta"));
        assertTrue(text.contains("From the review"));
        assertNull("imported drafts never offer the older-group option", relax(a));
        assertNotNull("draft was recorded as an editable plan", prefs.getString(SessionDesignStore.STORE_KEY, null));
    }

    @Test public void unreadableHandoffIsKeptInsteadOfDeleted() {
        Context ctx = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = ctx.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        prefs.edit().putString(SessionDesignStore.IMPORT_KEY, "{not a draft").commit();
        Robolectric.buildActivity(SessionDesignActivity.class).create().start().resume().get();
        ShadowLooper.idleMainLooper();
        assertEquals("a draft that failed to import must stay for inspection",
                "{not a draft", prefs.getString(SessionDesignStore.IMPORT_KEY, null));
    }
}
