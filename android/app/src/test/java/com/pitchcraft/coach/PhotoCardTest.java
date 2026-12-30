package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * PhotoCard cinematic grade (Masterclass + Decide simulator cards):
 * duotoned sampled photo, cinematic layer under the type, and a
 * header that grows instead of clipping XL/long titles.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
// Native graphics: the header-growth assertion measures real text
// wrapping. Robolectric's legacy ShadowPaint.measureText returns
// the character count (1px per char), so any title fits one line
// at 320dp and the header can never grow past its minimum --
// the harness, not PhotoCard, was wrong (312063e3 Semaphore:
// line 94 failed after the title was lengthened). PhotoCard
// itself has no fixed height/maxLines/ellipsize on the heading:
// FrameLayout minimum + wrap-content type block, so a genuinely
// tall type block grows the header on device.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhotoCardTest {

    @Test public void headerGrowsWithFontScaleButStaysBounded() {
        int atNormal = PhotoCard.headerMinHeightDp(150, 1f);
        int atXl = PhotoCard.headerMinHeightDp(150, 1.3f);
        int atMax = PhotoCard.headerMinHeightDp(150, 2f);
        assertTrue(atXl > atNormal);
        // Growth is capped: max font scale does not keep inflating
        // the photo; the wrap-content type block does the rest.
        assertEquals(atXl, atMax);
        // Degenerate requests stay inside the editorial band.
        assertTrue(PhotoCard.headerMinHeightDp(0, 1f) >= 96);
        assertTrue(PhotoCard.headerMinHeightDp(9999, 1f) <= 240);
        assertEquals(atNormal, PhotoCard.headerMinHeightDp(150, 0.5f));
    }

    @Test public void typeBandStaysDeepOverBrightPhoto() {
        // Kicker + title sit in the bottom band; combined scrim +
        // cinematic grade there must clear the worst-case-white
        // floor for lavender type by a wide margin, and deepen
        // monotonically toward the title.
        float previous = 0f;
        for (float at : new float[]{0.45f, 0.6f, 0.8f, 1f}) {
            float combined = PhotoCard.combinedAlphaAt(at);
            assertTrue("combined alpha at " + at + " = " + combined,
                    combined >= 0.85f);
            assertTrue(combined >= previous);
            previous = combined;
        }
        // The subject window near the top stays the lightest zone.
        assertTrue(PhotoCard.combinedAlphaAt(0.25f)
                < PhotoCard.combinedAlphaAt(1f));
    }

    @Test public void cardCarriesCinematicGradeUnderType() {
        MainActivity a = HubSmokeSupport.boot();
        LinearLayout card = PhotoCard.create(a, R.drawable.photo_stadium_aerial, 150,
                "MATCH SIMULATOR", "Live the consequences", TrequoWorld.HOME);
        View cinematic = null;
        boolean duotone = false;
        for (View v : HubSmokeSupport.all(card)) {
            if ("photo-card-cinematic-bleed".equals(v.getTag())) cinematic = v;
            if ("photo-duotone".equals(v.getTag())) duotone = true;
        }
        assertNotNull("photo card cinematic layer present", cinematic);
        assertTrue("photo card photo duotone graded", duotone);
        assertTrue(!cinematic.isClickable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                cinematic.getImportantForAccessibility());
        // Layout contract kept: header first, content column second,
        // type above the grade layer inside the header.
        FrameLayout header = (FrameLayout) card.getChildAt(0);
        assertNotNull(PhotoCard.content(card));
        int cinematicAt = header.indexOfChild(cinematic);
        assertTrue("type sits above the grade",
                cinematicAt >= 0 && cinematicAt < header.getChildCount() - 1);
        // Header is a minimum, not the old fixed frame: a long
        // title at narrow width measures taller than the minimum
        // instead of clipping its kicker. Under native font
        // metrics this title needs five-plus 26sp display lines
        // at 320dp (290dp text width), so the type block alone
        // exceeds the 150dp minimum; a three-line title would
        // measure inside the minimum and prove nothing.
        LinearLayout longCard = PhotoCard.create(a, R.drawable.photo_pitch_night, 150,
                "MODUL · ENTSCHEIDUNGEN UNTER DRUCK",
                "Verteidigen im letzten Drittel ohne die Ordnung zu "
                        + "verlieren, den Konter zuzulassen und die "
                        + "Restverteidigung neu zu ordnen",
                TrequoWorld.LEARN);
        FrameLayout longHeader = (FrameLayout) longCard.getChildAt(0);
        int width = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(a, 320), View.MeasureSpec.EXACTLY);
        int height = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        longHeader.measure(width, height);
        assertTrue("long title grows the header past its minimum",
                longHeader.getMeasuredHeight() > longHeader.getMinimumHeight());
    }
}
