package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class InteractiveSequenceViewTest {
    private static final String JSON = "{\"id\":\"fixture\",\"prompt\":\"Order these\",\"instruction\":\"Use the arrows\","
            + "\"source\":\"Fixture source\",\"steps\":[{\"id\":\"a\",\"label\":\"Alpha\",\"why\":\"first\"},"
            + "{\"id\":\"b\",\"label\":\"Bravo\",\"why\":\"second\"},{\"id\":\"c\",\"label\":\"Charlie\",\"why\":\"third\"}]}";

    private static void buttons(View v, java.util.List<Button> out) {
        if (v instanceof Button) out.add((Button) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) buttons(((ViewGroup) v).getChildAt(i), out);
    }

    private static Button byDesc(View root, String desc) {
        java.util.List<Button> l = new java.util.ArrayList<>();
        buttons(root, l);
        for (Button b : l) if (desc.contentEquals(String.valueOf(b.getContentDescription()))) return b;
        return null;
    }

    private static Button check(View root) {
        java.util.List<Button> l = new java.util.ArrayList<>();
        buttons(root, l);
        for (Button b : l) if (b.getText().toString().startsWith("Check") || b.getText().toString().equals("Completed")) return b;
        return null;
    }

    private static void solveByButtons(InteractiveSequenceView v) {
        String[] want = {"a", "b", "c"};
        for (int i = 0; i < 3; i++) {
            int j = 0;
            while (!v.model().order().get(j).id.equals(want[i])) j++;
            while (j > i) {
                String label = v.model().order().get(j).label;
                byDesc(v, "Move " + label + " up from position " + (j + 1)).performClick();
                j--;
            }
        }
    }

    @Test public void completesWithButtonsOnlyAndReportsOnce() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        int[] done = {0};
        InteractiveSequenceView v = new InteractiveSequenceView(a, InteractiveSequenceView.parse(JSON), () -> done[0]++);
        solveByButtons(v);
        check(v).performClick();
        assertTrue(v.model().isComplete());
        assertEquals(1, done[0]);
        assertFalse(check(v).isEnabled());
    }

    @Test public void stateSurvivesBundleRoundTrip() throws Exception {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        InteractiveSequenceView v = new InteractiveSequenceView(a, InteractiveSequenceView.parse(JSON), null);
        solveByButtons(v);
        check(v).performClick();
        Bundle b = new Bundle();
        v.saveState(b);
        assertTrue(b.containsKey("trequo.seq.fixture"));
        InteractiveSequenceView w = new InteractiveSequenceView(a, InteractiveSequenceView.parse(JSON), null);
        w.restoreState(b);
        assertTrue(w.model().isComplete());
    }

    @Test(expected = IllegalArgumentException.class) public void exerciseWithoutSourceIsRejected() throws Exception {
        InteractiveSequenceView.parse(JSON.replace("Fixture source", " "));
    }
}
