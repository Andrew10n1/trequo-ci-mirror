package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.HorizontalScrollView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Learn hub opening rail and track hero number. JVM/Robolectric structure checks only; no pixel or device claim. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnHubArtTest {
    private static MainActivity learn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals("learn", a.page);
        return a;
    }

    private static HorizontalScrollView rail(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (LearnHubArt.RAIL_TAG.equals(v.getTag())) return (HorizontalScrollView) v;
        throw new AssertionError("no track rail on the Learn page");
    }

    @Test public void panelWidthsAreUneven() {
        assertNotEquals(LearnHubArt.panelWidthDp(0), LearnHubArt.panelWidthDp(1));
        assertEquals(LearnHubArt.panelWidthDp(0), LearnHubArt.panelWidthDp(4));
    }

    /* Tests updated to the redesign:
     * - the photo rail is gone (19fec325 LearnHub class doc: "The old photo rail
     *   (LearnHubArt.addRail) is gone ... discovery now happens in the sections themselves");
     *   every track is still reached through its library heading, which opens its details.
     * - tracks 3, 4 and 5 plus the UEFA pathway tracks 9-12 carry a photo hero
     *   (LearnHubText.trackHeroRes: the other tracks open typographically instead of
     *   carrying a wrong photo), so the big serif number sits on those seven heroes.
     * - the Learn cover's CTA is the arrow alone, with the words in its content description
     *   (19fec325 addContinueCard: "the CTA is the arrow alone (icon-first)"). */
    @Test public void railHasOnePanelPerTrackAndOpensItsTrack() {
        MainActivity a = learn();
        for (View v : HubSmokeSupport.all(a.body)) {
            assertTrue("the rail is gone (19fec325)", !LearnHubArt.RAIL_TAG.equals(v.getTag()));
        }
        int headings = 0;
        View first = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (v.isClickable() && d.startsWith("Track ")) { headings++; if (first == null) first = v; }
        }
        assertEquals("one library heading per track", a.curriculum.tracks().length(), headings);
        first.performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("learn", a.page);
        assertTrue(a.expandedTrackId != null && !a.expandedTrackId.isEmpty());
        boolean open = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("track-details".equals(v.getTag()) && String.valueOf(v.getContentDescription()).equals(a.expandedTrackId) && v.getVisibility() == View.VISIBLE) open = true;
        }
        assertTrue("tapping a track heading must open that track's details", open);
    }

    @Test public void railPanelsCarryProgressBars() {
        // The rail and its panels are gone (19fec325); progress per track is the library heading's
        // own count, so every heading still names its progress in its description.
        MainActivity a = learn();
        int withProgress = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (v.isClickable() && d.startsWith("Track ") && d.matches(".*[0-9]+ of [0-9]+.*")) withProgress++;
        }
        assertEquals(a.curriculum.tracks().length(), withProgress);
    }

    @Test public void everyTrackHeroCarriesItsNumber() {
        MainActivity a = learn();
        int numbers = 0;
        for (View v : HubSmokeSupport.all(a.body)) if ("track-hero-number".equals(v.getTag())) numbers++;
        int photoTracks = 0;
        // 570-lesson set: photo heroes on t3/t4/t5 and the four UEFA pathway tracks t9-t12.
        org.json.JSONArray shipped = a.curriculum.tracks();
        for (int i = 0; i < shipped.length(); i++) if (LearnHubText.trackHeroRes(shipped.optJSONObject(i).optInt("num")) != 0) photoTracks++;
        assertEquals("every photo hero carries its number", photoTracks, numbers);
        assertEquals(7, photoTracks);
    }

    @Test public void neighbourPeekGeometryHoldsAt320AndXl() {
        // 320dp-wide phone: focused cover 76%W, labelled neighbour
        // peek 9.5%W each side, real gap between the covers.
        float stripH = CoverStripView.stripHeightPx(320f);
        assertEquals(320f * 0.095f,
                CoverStripView.peekPx(320f, stripH), 0.5f);
        assertTrue(CoverStripView.gapPx(320f, stripH) > 0f);
        assertEquals(320f * CoverStripView.COVER_WIDTH_FRACTION,
                CoverStripView.coverWidthPx(320f, stripH), 0.5f);
        // XL spine label (11dp at 1.3 font scale): its legibility
        // band grows with the type but stays inside the visible
        // peek, so it never overlaps the focused cover at 320dp.
        float peek = CoverStripView.peekPx(320f, stripH);
        float bandHalf = CoverStripView.peekLabelBandHalfPx(11f * 1.3f, 1f, peek);
        assertTrue(bandHalf > 11f);
        assertTrue(bandHalf * 2f <= peek);
        // A narrower visible peek caps the band to the peek itself.
        assertEquals(8f, CoverStripView.peekLabelBandHalfPx(11f * 1.3f, 1f, 16f), 0f);
        // Normal text keeps the proven band width.
        assertEquals(11f, CoverStripView.peekLabelBandHalfPx(11f, 1f, peek), 0f);
    }

    @Test public void talkBackNamesWrapPeekAtCatalogueEnds() {
        MainActivity a = learn();
        CoverStripView strip = new CoverStripView(a);
        strip.setCovers(java.util.Arrays.asList(
                new CoverStripView.Cover("t1", null, "First track"),
                new CoverStripView.Cover("t2", null, "Second track"),
                new CoverStripView.Cover("t3", null, "Third track")), 0, 0);
        String d = String.valueOf(strip.getContentDescription());
        // Focused on the first cover, the visual previous peek wraps
        // to the real last cover; TalkBack names that same peek.
        assertEquals("Library covers, First track focused, 1 of 3"
                + ". Previous cover Third track. Next cover Second track", d);
        strip.setCovers(java.util.Arrays.asList(
                new CoverStripView.Cover("t1", null, "First track"),
                new CoverStripView.Cover("t2", null, "Second track"),
                new CoverStripView.Cover("t3", null, "Third track")), 2, 0);
        d = String.valueOf(strip.getContentDescription());
        assertEquals("Library covers, Third track focused, 3 of 3"
                + ". Previous cover Second track. Next cover First track", d);
    }

    @Test public void heroIsPhotographAboveRailAndKeepsStartAction() {
        MainActivity a = learn();
        View hero = null;
        for (View v : HubSmokeSupport.all(a.body)) if ("learn-hero".equals(v.getTag())) hero = v;
        org.junit.Assert.assertNotNull("photo hero present", hero);
        boolean hasPhoto = false;
        for (View v : HubSmokeSupport.all((android.view.ViewGroup) hero)) {
            if (v instanceof android.widget.ImageView) hasPhoto = true;
        }
        assertTrue(hasPhoto);
        View start = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (v.isClickable() && (d.startsWith("Start lesson: ") || d.startsWith("Keep learning: "))) start = v;
        }
        org.junit.Assert.assertNotNull("the cover keeps its start action", start);
    }
}
