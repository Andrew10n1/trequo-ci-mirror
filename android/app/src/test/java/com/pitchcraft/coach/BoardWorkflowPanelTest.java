package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Board coaching-workflow panel: fields are named for TalkBack even once filled,
 * the progress line names the next empty stage, and the character cap is stated
 * in words instead of silently truncating.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h640dp")
public class BoardWorkflowPanelTest {
    private static MainActivity openBoard() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        assertEquals("boardpro", a.page);
        return a;
    }

    private static View byTag(MainActivity a, String tag) {
        for (View v : HubSmokeSupport.all(a.body)) {
            if (tag.equals(v.getTag())) return v;
        }
        return null;
    }

    @Test public void everyWorkflowFieldIsNamedForTalkBack() {
        MainActivity a = openBoard();
        String[][] stages = {{"problem", "Problem"}, {"objective", "Objective"}, {"setup", "Setup"},
                {"solution", "Solution"}, {"explanation", "Explanation"},
                {"vulnerabilities", "Vulnerabilities"}, {"alternatives", "Alternatives"}};
        for (String[] stage : stages) {
            View field = byTag(a, "board-workflow-" + stage[0]);
            assertNotNull("field " + stage[0], field);
            assertEquals(stage[1], String.valueOf(field.getContentDescription()));
        }
    }

    @Test public void progressNamesNextEmptyStageAndLimitIsStated() {
        MainActivity a = openBoard();
        TextView progress = (TextView) byTag(a, "board-workflow-progress");
        assertNotNull(progress);
        EditText problem = (EditText) byTag(a, "board-workflow-problem");
        assertNotNull(problem);
        problem.setText("The far-side winger is free at the back post.");
        assertTrue(progress.getText().toString(),
                progress.getText().toString().contains("1 of 7 stages written"));
        assertTrue(progress.getText().toString(),
                progress.getText().toString().contains("Next empty stage: Objective"));

        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < PitchBoardView.WORKFLOW_MAX + 50; i++) longText.append('x');
        problem.setText(longText.toString());
        assertEquals(PitchBoardView.WORKFLOW_MAX, problem.getText().length());
        TextView counter = (TextView) byTag(a, "board-workflow-counter-problem");
        assertNotNull(counter);
        assertEquals(View.VISIBLE, counter.getVisibility());
        assertTrue(counter.getText().toString(),
                counter.getText().toString().contains("Extra text is not saved"));
    }
}
