package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CompactSectionTest {
    @Test public void countsNonBlankLinesAndClipsFirstLine() {
        assertEquals(0, CompactSection.countLines(null));
        assertEquals(0, CompactSection.countLines("  \n\n"));
        assertEquals(2, CompactSection.countLines("Press high\n\n  Rest defence \n"));
        assertEquals("", CompactSection.firstLine(null, 10));
        assertEquals("Press high", CompactSection.firstLine("\n Press high \nsecond", 50));
        String clipped = CompactSection.firstLine("abcdefghijklmnop", 8);
        assertTrue(clipped.length() <= 8);
        assertTrue(clipped.endsWith("…"));
    }

    @Test public void headerTapTogglesContentAndKeepsEnteredText() {
        Context context = ApplicationProvider.getApplicationContext();
        CompactSection section = new CompactSection(context, "Session details", "summary", false);
        EditText field = new EditText(context);
        field.setText("draft objective");
        section.content().addView(field);
        assertFalse(section.isExpanded());
        assertEquals(View.GONE, section.content().getVisibility());
        View header = section.root().getChildAt(0);
        assertTrue(header.performClick());
        assertTrue(section.isExpanded());
        assertEquals(View.VISIBLE, section.content().getVisibility());
        header.performClick();
        assertEquals(View.GONE, section.content().getVisibility());
        assertEquals("draft objective", field.getText().toString());
    }

    @Test public void expandedStartAndSummaryUpdate() {
        Context context = ApplicationProvider.getApplicationContext();
        CompactSection section = new CompactSection(context, "Build-up", null, true);
        assertEquals(View.VISIBLE, section.content().getVisibility());
        LinearLayout root = section.root();
        assertEquals(2, root.getChildCount());
        section.setSummary("2 principles · Press high");
        section.setExpanded(false);
        assertEquals(View.GONE, section.content().getVisibility());
        // The label rides the tappable header, not the inert root.
        assertTrue(root.getChildAt(0).getContentDescription().toString().contains("Collapsed"));
    }
}
