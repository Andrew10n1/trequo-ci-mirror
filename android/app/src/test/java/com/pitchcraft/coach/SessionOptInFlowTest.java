package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Click-through of the session designer older-group opt-in (logic and state, not pixels). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionOptInFlowTest {
    static <T extends View> void collect(View v, Class<T> c, List<T> out) {
        if (c.isInstance(v)) out.add(c.cast(v));
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), c, out); }
    }
    static String allText(View root) {
        List<TextView> tv = new ArrayList<>(); collect(root, TextView.class, tv);
        StringBuilder sb = new StringBuilder();
        for (TextView t : tv) sb.append(t.getText()).append('\n');
        return sb.toString();
    }
    /* Test updated to the redesign: 46273b42 ("Builder gets a real button system (gold pill for the
     * one action)", SessionDesignActivity.java:340 button("Just generate (fast tool — skip the mission)", ...)))
     * draws the Session Designer's actions with TrequoUi.primaryButton / button(), which are clickable
     * TextViews, not android.widget.Button. The lookup accepts any clickable TextView; assertions unchanged. */
    /** The older-group opt-in; see SessionDesignRegressionTest.relax (46273b42: "Show Coach K reading"
     * is a TextView action too, so the prefix alone no longer singles out the opt-in). */
    static TextView relax(View root) {
        List<TextView> bs = new ArrayList<>(); collect(root, TextView.class, bs);
        for (TextView t : bs) if (t.isClickable() && !(t instanceof EditText)
                && t.getText().toString().startsWith("Show ") && t.getText().toString().contains("older-group option")) return t;
        return null;
    }

    static TextView button(View root, String startsWith) {
        List<TextView> bs = new ArrayList<>(); collect(root, TextView.class, bs);
        for (TextView b : bs) if (b.isClickable() && !(b instanceof EditText) && b.getText().toString().startsWith(startsWith)) return b;
        return null;
    }

    /* Band is U9: the new U11 game forms (ycc-counter-cones) now fill the U11 game step, so U11 is no longer an empty-step case. */
    private SessionDesignActivity generateStrictU9() {
        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        List<EditText> et = new ArrayList<>(); collect(root, EditText.class, et);
        et.get(0).setText("We lose the ball within five seconds of winning it and nobody offers a forward option");
        List<ActivityStage.ChoiceField> sp = new ArrayList<>(); collect(root, ActivityStage.ChoiceField.class, sp);
        int u11 = -1;
        for (int i = 0; i < SessionDesignEngine.AGE_BANDS.size(); i++) if (SessionDesignEngine.AGE_BANDS.get(i).id.equals("u9")) u11 = i;
        assertTrue(u11 >= 0);
        sp.get(0).setSelection(u11);
        button(root, "Just generate (fast tool — skip the mission)").performClick();
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test public void defaultPlanIsStrictAndOffersOptInWithoutRelaxing() {
        SessionDesignActivity a = generateStrictU9();
        View root = a.getWindow().getDecorView();
        String text = allText(root);
        assertFalse("strict plan must not carry the relaxation note", text.contains("Shown at your choice"));
        TextView relax = relax(root);
        assertNotNull("empty step must offer the explicit opt-in", relax);
        assertTrue(relax.getText().toString().contains("older-group option"));
    }

    @Test public void decliningKeepsStrictPlan() {
        SessionDesignActivity a = generateStrictU9();
        View root = a.getWindow().getDecorView();
        relax(root).performClick();
        android.app.Dialog d = HubSmokeSupport.latestSheet();
        assertNotNull(d);
        assertTrue(d.isShowing());
        HubSmokeSupport.tapSheet("Keep strict");
        ShadowLooper.idleMainLooper();
        assertFalse(allText(root).contains("Shown at your choice"));
        assertNotNull("opt-in still offered after declining", relax(root));
    }

    @Test public void acceptingRelaxesThisPlanAndLabelsIt() {
        SessionDesignActivity a = generateStrictU9();
        View root = a.getWindow().getDecorView();
        relax(root).performClick();
        android.app.Dialog d = HubSmokeSupport.latestSheet();
        assertTrue(String.valueOf(d.getWindow().getDecorView().toString()).length() > 0);
        HubSmokeSupport.tapSheet("Show them");
        ShadowLooper.idleMainLooper();
        assertTrue("relaxed plan must say it was shown at the coach's choice", allText(root).contains("Shown at your choice"));
    }
}
