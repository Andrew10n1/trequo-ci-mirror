package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** The picker renders one visual card per bundled match and routes pasted links. JVM only: no playback. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyMatchPickerActivityTest {
    private static StudyMatchPickerActivity open() {
        StudyMatches.resetForTests();
        ThumbnailLoader.clearCacheForTests();
        return Robolectric.buildActivity(StudyMatchPickerActivity.class).setup().get();
    }

    @Test public void showsOneCardPerBundledMatch() {
        StudyMatchPickerActivity a = open();
        assertEquals(StudyMatches.State.READY, StudyMatches.state());
        View root = HubSmokeSupport.content(a);
        assertNotNull(root.findViewWithTag(StudyMatchPickerActivity.TAG_GRID));
        for (StudyMatches.Match m : StudyMatches.all()) {
            assertNotNull("card for " + m.id, root.findViewWithTag(StudyMatchPickerActivity.cardTag(m.id)));
        }
    }

    @Test public void showsGroupHeadersForMatchesAndTifo() {
        StudyMatchPickerActivity a = open();
        View root = HubSmokeSupport.content(a);
        assertNotNull(root.findViewWithTag(StudyMatchPickerActivity.groupHeaderTag("matches")));
        assertNotNull(root.findViewWithTag(StudyMatchPickerActivity.groupHeaderTag("tifo")));
        assertEquals("PRO MATCHES",
                ((TextView) root.findViewWithTag(StudyMatchPickerActivity.groupHeaderTag("matches"))).getText().toString());
        assertEquals("TIFO FOOTBALL \u00b7 TACTICS EXPLAINED",
                ((TextView) root.findViewWithTag(StudyMatchPickerActivity.groupHeaderTag("tifo"))).getText().toString());
        for (StudyMatches.Match m : StudyMatches.all()) {
            assertNotNull("card for " + m.id, root.findViewWithTag(StudyMatchPickerActivity.cardTag(m.id)));
        }
    }

    @Test public void invalidPastedLinkShowsErrorAndOpensNothing() {
        StudyMatchPickerActivity a = open();
        View root = HubSmokeSupport.content(a);
        ((EditText) root.findViewWithTag(StudyMatchPickerActivity.TAG_URL_INPUT)).setText("https://example.com/watch?v=RgqKdplLIk4");
        root.findViewWithTag(StudyMatchPickerActivity.TAG_URL_OPEN).performClick();
        View error = root.findViewWithTag(StudyMatchPickerActivity.TAG_URL_ERROR);
        assertEquals(View.VISIBLE, error.getVisibility());
        assertTrue(((TextView) error).getText().length() > 0);
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    }

    @Test public void validPastedLinkOpensPlayerWithId() {
        StudyMatchPickerActivity a = open();
        View root = HubSmokeSupport.content(a);
        ((EditText) root.findViewWithTag(StudyMatchPickerActivity.TAG_URL_INPUT)).setText("https://youtu.be/RgqKdplLIk4?t=42");
        root.findViewWithTag(StudyMatchPickerActivity.TAG_URL_OPEN).performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(StudyVideoActivity.class.getName(), next.getComponent().getClassName());
        assertEquals("RgqKdplLIk4", next.getStringExtra(StudyVideoActivity.EXTRA_VIDEO_ID));
    }

    @Test public void tappingACardOpensPlayerWithThatMatch() {
        StudyMatchPickerActivity a = open();
        View root = HubSmokeSupport.content(a);
        root.findViewWithTag(StudyMatchPickerActivity.cardTag("arg-fra-2022-final")).performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(StudyVideoActivity.class.getName(), next.getComponent().getClassName());
        assertEquals("RgqKdplLIk4", next.getStringExtra(StudyVideoActivity.EXTRA_VIDEO_ID));
        assertEquals("Argentina v France", next.getStringExtra(StudyVideoActivity.EXTRA_TITLE));
    }

    @Test public void playerHtmlEmbedsIdAndApi() {
        String html = StudyVideoActivity.buildPlayerHtml("RgqKdplLIk4");
        assertTrue(html.contains("RgqKdplLIk4"));
        assertTrue(html.contains("iframe_api"));
        assertTrue(html.contains("YT.Player"));
        assertTrue(html.contains("studyState()"));
    }

    @Test public void playerWithoutVideoIdFinishes() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StudyVideoActivity.class);
        StudyVideoActivity a = Robolectric.buildActivity(StudyVideoActivity.class, i).setup().get();
        assertTrue(a.isFinishing());
    }

    @Test public void playerWithInvalidVideoIdFinishes() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StudyVideoActivity.class)
                .putExtra(StudyVideoActivity.EXTRA_VIDEO_ID, "short");
        StudyVideoActivity a = Robolectric.buildActivity(StudyVideoActivity.class, i).setup().get();
        assertTrue(a.isFinishing());
    }

    @Test public void playerSuppliesLaneFourVideoClock() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StudyVideoActivity.class)
                .putExtra(StudyVideoActivity.EXTRA_VIDEO_ID, "RgqKdplLIk4");
        StudyVideoActivity a = Robolectric.buildActivity(StudyVideoActivity.class, i).setup().get();
        VideoClock clock = a;
        assertEquals(-1, clock.currentPositionMs());
        assertEquals(0, clock.durationMs());
        assertFalse(clock.isPlaying());
    }

    @Test public void playerWithValidVideoIdShowsWebView() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), StudyVideoActivity.class)
                .putExtra(StudyVideoActivity.EXTRA_VIDEO_ID, "RgqKdplLIk4")
                .putExtra(StudyVideoActivity.EXTRA_TITLE, "Argentina v France");
        StudyVideoActivity a = Robolectric.buildActivity(StudyVideoActivity.class, i).setup().get();
        assertTrue(!a.isFinishing());
        View web = HubSmokeSupport.content(a).findViewWithTag(StudyVideoActivity.TAG_WEB);
        assertNotNull(web);
        assertTrue(web instanceof WebView);
        assertNotNull(HubSmokeSupport.content(a).findViewWithTag(StudyVideoActivity.TAG_CLOCK));
    }
}
