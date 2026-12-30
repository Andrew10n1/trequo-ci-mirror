package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.widget.RemoteViews;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Widget summary text: streak and minutes shape the line; the empty state stays honest. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class TrequoWidgetTest {

    @Test
    public void emptyStateWhenNothingLogged() {
        String[] lines = TrequoWidget.summary(0, 0);
        assertEquals("Today's practice", lines[0]);
        assertEquals("Nothing logged today yet", lines[1]);
    }

    @Test
    public void streakAndMinutesToday() {
        assertEquals("Day 3 in a row · 12 min today", TrequoWidget.summary(3, 12)[1]);
    }

    @Test
    public void streakWithNothingToday() {
        assertEquals("Day 5 in a row · nothing logged today yet", TrequoWidget.summary(5, 0)[1]);
    }

    @Test
    public void minutesWithoutStreak() {
        assertEquals("20 min today · open today's session", TrequoWidget.summary(0, 20)[1]);
    }

    @Test
    public void buildViewsReadsTheStoreWithoutThrowing() {
        Context app = RuntimeEnvironment.getApplication();
        RemoteViews views = TrequoWidget.buildViews(app);
        assertNotNull(views);
    }
}
