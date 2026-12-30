package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;


/** rp-320xl-board: formation index type is capped at narrow/XL so
 *  three formations read whole instead of a hard-cut third token;
 *  the 411dp default index is unchanged. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardLayoutFormationTextTest {
    @Test public void narrowXlCapsFormationText() {
        assertEquals(13, BoardLayout.formationTextMaxSp(320, 1.6f));
        assertTrue(BoardLayout.formationTextMaxSp(320, 1.6f)
                < BoardLayout.formationTextMaxSp(411, 1f));
    }

    @Test public void narrowOrXlAloneCapsLess() {
        assertEquals(16, BoardLayout.formationTextMaxSp(320, 1f));
        assertEquals(16, BoardLayout.formationTextMaxSp(411, 1.6f));
    }

    @Test public void defaultKeepsIndexSize() {
        assertEquals(20, BoardLayout.formationTextMaxSp(411, 1f));
    }

    @Test public void formationChipKeepsLabelOneLine() {
        // Behaviour guard (ui-proof-0035): capFormationText must
        // keep the formation label, one line, no ellipsize -- the
        // single-line-true blanking (CI #1103, exact-head Board
        // frames) showed an empty formation band.
        android.app.Activity a = Robolectric.buildActivity(
                android.app.Activity.class).create().get();
        android.widget.TextView chip = new android.widget.TextView(a);
        chip.setText("4-3-3");
        chip.setSingleLine(true);
        BoardActionRail.capFormationText(a, chip);
        assertEquals("4-3-3", chip.getText().toString());
        assertEquals(1, chip.getMaxLines());
        org.junit.Assert.assertNull(chip.getEllipsize());
    }
}
