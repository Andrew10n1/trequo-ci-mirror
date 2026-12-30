package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Pro-tool quiet labels (nonstop 23:59 lane UI): ProToolUi.label no longer
 * forces tracked all-caps over the Create drill / Game Model studio /
 * Coach K entry / model-moment plates. Authored sentence case shows as
 * authored, caps-authored labels become sentence case, mixed-case names
 * keep their case, and the caller colour (muted/accent/semantic) is kept.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class ProToolQuietLabelTest {
    @Test public void proToolLabelsAreQuietSentenceCase() {
        Context c = RuntimeEnvironment.getApplication();

        TextView authored = ProToolUi.label(c, "Create · Drill", ProToolUi.muted());
        boolean authoredKept = "Create · Drill".contentEquals(authored.getText());
        assertTrue("authored sentence case kept", authoredKept);
        assertFalse("label not all-caps", authored.isAllCaps());
        assertEquals("label untracked", 0f, authored.getLetterSpacing(), 0.001f);
        assertEquals("caller muted colour kept",
                ProToolUi.muted(), authored.getCurrentTextColor());

        TextView caps = ProToolUi.label(c, "YOUR ANSWER", ProToolUi.accent());
        boolean sentence = "Your answer".contentEquals(caps.getText());
        assertTrue("caps-authored label sentence-cased", sentence);
        boolean shouted = "YOUR ANSWER".contentEquals(caps.getText());
        assertFalse("no shouted label chrome", shouted);
        assertFalse("caps label not all-caps", caps.isAllCaps());
        assertEquals("caps label untracked", 0f, caps.getLetterSpacing(), 0.001f);
        assertEquals("caller accent colour kept",
                ProToolUi.accent(), caps.getCurrentTextColor());

        TextView name = ProToolUi.label(c, "Coach K", ProToolUi.accent());
        boolean nameKept = "Coach K".contentEquals(name.getText());
        assertTrue("mixed-case name untouched", nameKept);

        TextView moment = ProToolUi.label(c,
                "45:12 · Pressing trap sprung · StatsBomb", ProToolUi.muted());
        boolean momentKept = "45:12 · Pressing trap sprung · StatsBomb"
                .contentEquals(moment.getText());
        assertTrue("model-moment headline case preserved", momentKept);
        assertFalse("moment label not all-caps", moment.isAllCaps());
    }
}
