package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * EditorialUi raw-photo residual: the hero (Home cover, reader
 * band) and the card thumbnail were the last editorial photos
 * decoded full-size and shown raw. Both now go through the
 * PhotoPanel sampled decode + cinematic duotone grade, stay
 * decorative for TalkBack, and keep their exact layout geometry
 * (320dp/XL/DE type behaviour is the heading's, unchanged).
 * Behaviour assertions only -- no source pins.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EditorialPhotoGradeTest {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private static void assertGradedDecorative(ImageView photo) {
        assertNotNull("photograph present", photo.getDrawable());
        assertEquals(ImageView.ScaleType.CENTER_CROP, photo.getScaleType());
        assertEquals("photo-duotone", photo.getTag());
        // The one shared cinematic grade, not a per-photo filter.
        assertSame(PaintQuality.duotoneFilter(), photo.getColorFilter());
        // Decorative: no TalkBack stop, no unlabelled image node;
        // the heading/kickers over it carry the meaning.
        assertNull(photo.getContentDescription());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
    }

    @Test public void heroPhotoIsGradedSampledAndDecorative() {
        Activity a = activity();
        // Long German reader-band title: geometry/heading path is
        // the existing one, only the photograph treatment changes.
        FrameLayout hero = EditorialUi.hero(a, R.drawable.hero_lesson, 230,
                "LEKTION 1 / 05", "Schritt für Schritt",
                "Gegenpressing und Restverteidigung",
                "Umschaltmomente erkennen", 3);
        // Child order is the measured contract (CaptureSetShots):
        // photo, scrim, then kickers/content layers above.
        assertTrue(hero.getChildAt(0) instanceof ImageView);
        assertGradedDecorative((ImageView) hero.getChildAt(0));
        assertEquals(PremiumUi.dp(a, 230), hero.getMinimumHeight());
    }

    @Test public void thumbPhotoIsGradedSampledAndDecorative() {
        Activity a = activity();
        ImageView thumb = EditorialUi.thumb(a, R.drawable.hero_lesson, 320, 120);
        assertGradedDecorative(thumb);
        assertTrue("rounded thumbnail keeps outline clipping",
                thumb.getClipToOutline());
    }

    @Test public void thumbDecodeTargetIsBoxSizedAndCapped() {
        // Profile feature slot (320x120dp): 3x box, under the band cap.
        assertEquals(960, EditorialUi.thumbDecodePx(320, PhotoDecode.BAND_W));
        assertEquals(360, EditorialUi.thumbDecodePx(120, PhotoDecode.BAND_H));
        // A wide/tall caller never decodes past the band box.
        assertEquals(PhotoDecode.BAND_W,
                EditorialUi.thumbDecodePx(9999, PhotoDecode.BAND_W));
        assertEquals(PhotoDecode.BAND_H,
                EditorialUi.thumbDecodePx(9999, PhotoDecode.BAND_H));
        // Degenerate boxes stay decodable, never zero/negative.
        assertEquals(3, EditorialUi.thumbDecodePx(0, PhotoDecode.BAND_W));
        assertEquals(3, EditorialUi.thumbDecodePx(-5, PhotoDecode.BAND_W));
        // Sampled decode of a press-size source into the thumb box
        // stays inside the PhotoDecode cache budget.
        assertTrue(PhotoDecode.withinBudget(2202, 1422,
                EditorialUi.thumbDecodePx(320, PhotoDecode.BAND_W),
                EditorialUi.thumbDecodePx(120, PhotoDecode.BAND_H)));
    }
}
