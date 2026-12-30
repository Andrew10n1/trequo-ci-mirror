package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Notes through the real UI: tap a paragraph, type, Save, leave, reopen. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReaderNotesUiTest {
    private static final String LESSON = "l4-27";

    private static EditorialReaderActivity open() {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class).putExtra(EditorialReaderActivity.EXTRA_LESSON, LESSON);
        return Robolectric.buildActivity(EditorialReaderActivity.class, i).setup().get();
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    private static TextView paragraphStarting(EditorialReaderActivity a, String start) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof TextView && v.isClickable() && ((TextView) v).getText().toString().startsWith(start)) return (TextView) v;
        throw new AssertionError("no tappable paragraph starting " + start);
    }

    private static int noteMarkers(EditorialReaderActivity a) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        int n = 0;
        for (View v : all) if ("This paragraph has a note".contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) n++;
        return n;
    }

    @Test public void typedNoteSurvivesLeavingAndReopeningAndCanBeDeleted() {
        EditorialReaderActivity a = open();
        assertEquals(0, noteMarkers(a));
        paragraphStarting(a, "Game 2 reunites").performClick();
        android.app.Dialog d = HubSmokeSupport.latestSheet();
        assertNotNull("note editor opens on tap", d);
        EditText input = null;
        java.util.List<View> inner = new java.util.ArrayList<>(); collect(d.getWindow().getDecorView(), inner);
        for (View v : inner) if (v instanceof EditText) input = (EditText) v;
        input.setText("Check the receiver's first touch");
        HubSmokeSupport.tapSheet("Save");
        ShadowLooper.idleMainLooper();
        assertEquals("marker shows after saving", 1, noteMarkers(a));

        EditorialReaderActivity again = open();
        assertEquals("note is back after reopening", 1, noteMarkers(again));
        assertTrue(paragraphStarting(again, "Game 2 reunites").getContentDescription().toString().contains("Check the receiver's first touch"));

        paragraphStarting(again, "Game 2 reunites").performClick();
        android.app.Dialog d2 = HubSmokeSupport.latestSheet();
        EditText in2 = null;
        java.util.List<View> inner2 = new java.util.ArrayList<>(); collect(d2.getWindow().getDecorView(), inner2);
        for (View v : inner2) if (v instanceof EditText) in2 = (EditText) v;
        assertEquals("editor is prefilled with the saved note", "Check the receiver's first touch", in2.getText().toString());
        HubSmokeSupport.tapSheet("Delete");
        ShadowLooper.idleMainLooper();
        assertEquals(0, noteMarkers(again));
        assertEquals(0, noteMarkers(open()));
    }

    @Test public void readerTellsTheLearnerHowToNoteAndHighlight() {
        EditorialReaderActivity a = open();
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        boolean found = false;
        for (View v : all) if (v instanceof TextView && ((TextView) v).getText().toString().contains("Tap a paragraph to add a note. Hold to highlight.")) found = true;
        org.junit.Assert.assertTrue("hint line missing", found);
    }
}
