package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Board premium restraint (nonstop 16:59 lane A): board chrome labels
 * are quiet sentence case — no tracked uppercase — while every label
 * and TalkBack name the board already offered stays present.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class BoardQuietChromeTest {
    @Test public void boardChromeLabelsAreSentenceCaseAndUntracked() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        assertEquals("boardpro", a.page);
        Set<String> texts = new HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            String text = t.getText() == null ? "" : t.getText().toString();
            texts.add(text);
            assertFalse("no tracked-uppercase board chrome: " + text,
                    text.equals("BOARD\nTOOLS") || text.endsWith("\nPLACE")
                            || text.endsWith("\nDEFENCE") || text.equals("SCENARIO")
                            || text.equals("EXPORT") || text.equals("DANGER ZONE")
                            || text.equals("PHASE & TEMPLATE"));
            if (text.equals("Timeline") || text.equals("Scenario")
                    || text.equals("Export") || text.equals("Phase & template")
                    || text.equals("Danger zone")
                    || text.startsWith("Tactical Board")) {
                assertFalse("label not all-caps: " + text, t.isAllCaps());
                assertEquals("label untracked: " + text, 0f, t.getLetterSpacing(), 0.001f);
            }
        }
        // Bottom glass rail (2026-12-27): no plate-stack head, four
        // sentence-case segments, board keeps the full width.
        assertFalse("no plate-stack head", texts.contains("Board\ntools"));
        assertTrue("rail segments sentence case",
                texts.contains("Place") && texts.contains("Move")
                        && texts.contains("Defence") && texts.contains("Space"));
        assertTrue("timeline label", texts.contains("Timeline"));
        assertTrue("action-sheet sections sentence case",
                texts.contains("Scenario") && texts.contains("Export")
                        && texts.contains("Phase & template")
                        && texts.contains("Danger zone"));
        assertTrue("frame kicker sentence case",
                texts.stream().anyMatch(t -> t.startsWith("Board \u00b7")));
    }
}
