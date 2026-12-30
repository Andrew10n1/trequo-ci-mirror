package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The "openPage" deep link (widget, launcher shortcut): only store-rendered pages open. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class OpenPageIntentTest {

    @Test
    public void sessionAndHomeAreOpenable() {
        assertTrue(MainActivity.isOpenablePage("session"));
        assertTrue(MainActivity.isOpenablePage("home"));
        assertFalse(MainActivity.isOpenablePage("players")); // audit C-25 allowlist
        assertFalse(MainActivity.isOpenablePage("sync")); // audit C-25 allowlist
        assertFalse(MainActivity.isOpenablePage("coach")); // audit C-25 allowlist
    }

    @Test
    public void lessonNeedsAnIdSoItIsNeverOpenedFromOutside() {
        assertFalse(MainActivity.isOpenablePage("lesson"));
    }

    @Test
    public void unknownNullAndEmptyPagesAreRefused() {
        assertFalse(MainActivity.isOpenablePage("nope"));
        assertFalse(MainActivity.isOpenablePage(null));
        assertFalse(MainActivity.isOpenablePage(""));
    }
}
