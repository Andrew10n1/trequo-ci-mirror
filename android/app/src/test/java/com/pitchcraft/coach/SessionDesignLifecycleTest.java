package com.pitchcraft.coach;

/* Lifecycle persistence regression for SessionDesignActivity:
   - unsaved form edits survive recreate() without creating a saved session;
   - active generated plans and unsaved minute/notes edits survive recreate()
     without creating a duplicate saved session;
   - in-progress drafts survive a simulated process restart via pitchcraft.sessiondesign.v1;
   - launching and pausing without edits does not write to pitchcraft.sessiondesign.v1. */

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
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
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDesignLifecycleTest {
    private static final String PROBLEM = "We lose the ball and do not press after losing it";

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> views(Activity a) {
        List<View> out = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), out);
        return out;
    }

    /* Test updated to the redesign: 46273b42 ("Builder gets a real button system (gold pill for the
     * one action)", SessionDesignActivity.java:340 button("Just generate (fast tool — skip the mission)", ...)))
     * draws the Session Designer's actions with TrequoUi.primaryButton / button(), which are clickable
     * TextViews, not android.widget.Button. The lookup accepts any clickable TextView; assertions unchanged. */
    private static TextView button(Activity a, String startsWith) {
        for (View v : views(a)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()
                    && ((TextView) v).getText().toString().startsWith(startsWith)) return (TextView) v;
        }
        return null;
    }

    private static EditText problemField(Activity a) {
        for (View v : views(a)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & InputType.TYPE_CLASS_NUMBER) == 0) {
                return (EditText) v;
            }
        }
        return null;
    }

    private static EditText fieldWithHint(Activity a, String hintPrefix) {
        for (View v : views(a)) {
            if (v instanceof EditText) {
                CharSequence hint = ((EditText) v).getHint();
                if (hint != null && hint.toString().startsWith(hintPrefix)) return (EditText) v;
            }
        }
        return null;
    }

    private static List<EditText> minuteFields(Activity a) {
        List<EditText> out = new ArrayList<>();
        for (View v : views(a)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & InputType.TYPE_CLASS_NUMBER) != 0) {
                out.add((EditText) v);
            }
        }
        return out;
    }

    private static List<ActivityStage.ChoiceField> spinners(Activity a) {
        List<ActivityStage.ChoiceField> out = new ArrayList<>();
        for (View v : views(a)) if (v instanceof ActivityStage.ChoiceField) out.add((ActivityStage.ChoiceField) v);
        return out;
    }

    private static ActivityStage.RadioRowGroup approachGroup(Activity a) {
        for (View v : views(a)) if (v instanceof ActivityStage.RadioRowGroup) return (ActivityStage.RadioRowGroup) v;
        return null;
    }

    private static int bandIndex(String id) {
        for (int i = 0; i < SessionDesignEngine.AGE_BANDS.size(); i++) {
            if (id.equals(SessionDesignEngine.AGE_BANDS.get(i).id)) return i;
        }
        return 0;
    }

    @Test public void unsavedFormDraftSurvivesRecreateWithoutCreatingSavedSession() throws Exception {
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        SessionDesignActivity a = c.get();

        problemField(a).setText(PROBLEM);
        List<ActivityStage.ChoiceField> sp = spinners(a);
        sp.get(0).setSelection(bandIndex("u11"));
        sp.get(1).setSelection(2); // 90 min
        sp.get(2).setSelection(4); // 16 players
        ActivityStage.RadioRowGroup rg = approachGroup(a);
        ((ActivityStage.TickRow) rg.getChildAt(1)).performClick(); // ladder
        ShadowLooper.idleMainLooper();

        c.recreate();
        ShadowLooper.idleMainLooper();
        SessionDesignActivity recreated = c.get();

        assertEquals(PROBLEM, problemField(recreated).getText().toString());
        List<ActivityStage.ChoiceField> restoredSpinners = spinners(recreated);
        assertEquals(bandIndex("u11"), restoredSpinners.get(0).getSelectedItemPosition());
        assertEquals(2, restoredSpinners.get(1).getSelectedItemPosition());
        assertEquals(4, restoredSpinners.get(2).getSelectedItemPosition());
        assertTrue(((ActivityStage.TickRow) approachGroup(recreated).getChildAt(1)).isChecked());
        assertTrue("form draft must not create a saved session", new SessionDesignStore(recreated).savedPlans().isEmpty());

        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        JSONObject root = new JSONObject(prefs.getString(SessionDesignStore.STORE_KEY, "{}"));
        assertNotNull("draft must be stored under pitchcraft.sessiondesign.v1", root.optJSONObject("draft"));
    }

    @Test public void planAndUnsavedEditsSurviveRecreateWithoutDuplicateSavedSession() {
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        SessionDesignActivity a = c.get();
        problemField(a).setText(PROBLEM);
        spinners(a).get(0).setSelection(bandIndex("u9"));
        button(a, "Just generate (fast tool — skip the mission)").performClick();
        ShadowLooper.idleMainLooper();

        SessionDesignStore store = new SessionDesignStore(a);
        assertEquals(1, store.savedPlans().size());

        EditText firstMin = minuteFields(a).get(0);
        int editedMinutes = "14".equals(firstMin.getText().toString()) ? 16 : 14;
        firstMin.setText(String.valueOf(editedMinutes));
        fieldWithHint(a, "Objective for this session").setText("Win the ball back within five seconds");

        c.recreate();
        ShadowLooper.idleMainLooper();
        SessionDesignActivity recreated = c.get();

        assertEquals(1, new SessionDesignStore(recreated).savedPlans().size());
        assertEquals(String.valueOf(editedMinutes), minuteFields(recreated).get(0).getText().toString());
        assertEquals("Win the ball back within five seconds",
                fieldWithHint(recreated, "Objective for this session").getText().toString());
        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        assertNull("pitchcraft.session.v1 is never touched", prefs.getString("pitchcraft.session.v1", null));
    }

    @Test public void draftSurvivesProcessRestartViaStoreKey() {
        ActivityController<SessionDesignActivity> first = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        SessionDesignActivity a = first.get();
        problemField(a).setText("Slow transition from attack to defence in wide channels");
        spinners(a).get(0).setSelection(bandIndex("u15"));
        ShadowLooper.idleMainLooper();

        first.pause().saveInstanceState(new Bundle()).stop().destroy();

        ActivityController<SessionDesignActivity> restarted = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        ShadowLooper.idleMainLooper();
        SessionDesignActivity b = restarted.get();

        assertEquals("Slow transition from attack to defence in wide channels",
                problemField(b).getText().toString());
        assertEquals(bandIndex("u15"), spinners(b).get(0).getSelectedItemPosition());
        assertTrue(new SessionDesignStore(b).savedPlans().isEmpty());
    }

    @Test public void explicitDrillPrefillWinsAndOldDraftIsParkedNotDiscarded() throws Exception {
        ActivityController<SessionDesignActivity> first = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        problemField(first.get()).setText("Old unsaved problem about pressing triggers");
        first.pause().saveInstanceState(new Bundle()).stop().destroy();

        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), SessionDesignActivity.class);
        i.putExtra("prefillProblem", "Chosen drill: rondo to break the first line");
        ActivityController<SessionDesignActivity> second = Robolectric.buildActivity(SessionDesignActivity.class, i)
                .create().start().resume();
        ShadowLooper.idleMainLooper();
        assertEquals("Chosen drill: rondo to break the first line", problemField(second.get()).getText().toString());

        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        JSONObject root = new JSONObject(prefs.getString(SessionDesignStore.STORE_KEY, "{}"));
        assertEquals("Old unsaved problem about pressing triggers",
                root.getJSONObject("draftParked").getJSONObject("form").getString("problem"));
    }

    @Test public void cleanActivityWithoutEditsDoesNotWriteStore() {
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        c.pause().saveInstanceState(new Bundle()).stop().destroy();

        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        assertNull(prefs.getString(SessionDesignStore.STORE_KEY, null));
    }
}
