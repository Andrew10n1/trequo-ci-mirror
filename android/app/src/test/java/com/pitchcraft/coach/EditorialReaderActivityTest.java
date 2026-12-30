package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class EditorialReaderActivityTest {
    private static final String LESSON = "test-lesson";

    private ActivityController<EditorialReaderActivity> controller;
    private EditorialReaderActivity activity;

    @Before public void setUp() {
        EditorialReaderActivity.clearKnowledgeCheckHook();
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class);
        intent.putExtra(EditorialReaderActivity.EXTRA_LESSON, LESSON);
        controller = Robolectric.buildActivity(EditorialReaderActivity.class, intent).setup();
        activity = controller.get();
    }

    @After public void tearDown() {
        EditorialReaderActivity.clearKnowledgeCheckHook();
        controller.pause().stop().destroy();
    }

    @Test public void noteIsStoredUnderNewReaderNotesKeyAndClearedWhenEmptied() {
        activity.saveNoteForTest(3, "  Watch the far-post runner  ");
        assertEquals("Watch the far-post runner", activity.noteForTest(3));

        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        String stored = prefs.getString("reader.notes." + LESSON, "");
        assertTrue(stored.contains("Watch the far-post runner"));
        assertFalse(prefs.contains("reader.notes." + LESSON + ".3"));

        activity.saveNoteForTest(3, "   ");
        assertEquals("", activity.noteForTest(3));
    }

    @Test public void notesDoNotRenameExistingReaderKeys() {
        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", Context.MODE_PRIVATE);
        prefs.edit().putString("reader.hl." + LESSON, "0,2").apply();

        activity.saveNoteForTest(0, "First point");

        assertEquals("0,2", prefs.getString("reader.hl." + LESSON, ""));
        assertTrue(prefs.contains("reader.notes." + LESSON));
    }

    @Test public void pullQuoteRendersAsSerifBlockWithThemeInk() {
        View quote = activity.buildPullQuoteForTest("The second ball is the whole game", 17f);
        TextView text = findTagged(quote, EditorialReaderActivity.TAG_PULL_QUOTE);

        assertNotNull(text);
        assertEquals("The second ball is the whole game", text.getText().toString());
        // Test updated to the redesign: aabbb4f9 turned the reader page purple (PAGE = TrequoTheme.BG,
        // EditorialReaderActivity.java:54-66) and the pull quote now inks in TrequoTheme.TEXT (:736).
        assertEquals(TrequoTheme.TEXT, text.getCurrentTextColor());
        assertNotNull(text.getTypeface());
        assertTrue(text.getTextSize() > 0f);
        assertTrue(quote instanceof ViewGroup);
    }

    @Test public void knowledgeCheckDefaultsToNone() {
        assertNull(EditorialReaderActivity.knowledgeCheckHookForTest());
        assertEquals("", activity.knowledgeCheckStateForTest("demo"));
    }

    private static TextView findTagged(View root, Object tag) {
        if (root instanceof TextView && tag.equals(root.getTag())) return (TextView) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findTagged(group.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }
}
