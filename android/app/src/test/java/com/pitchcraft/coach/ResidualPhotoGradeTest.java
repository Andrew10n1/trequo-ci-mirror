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
 * Residual raw-photo sites: the topic-swap outgoing layer (Home
 * flashed it ungraded; only Learn post-hoc graded it), the lesson
 * opener, the data-depth match tile and the other
 * full-bleed/band heroes decoded full-size via setImageResource and sat raw green in the locked violet/gold
 * world. All now route through PhotoPanel.gradedPhoto (sampled
 * decode + shared duotone grade). Decorative heroes stay hidden
 * from TalkBack; a caller-labelled photo keeps its description.
 * Behaviour assertions only -- no source pins.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ResidualPhotoGradeTest {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static void assertGraded(ImageView photo) {
        assertNotNull("photo decoded", photo.getDrawable());
        assertEquals(ImageView.ScaleType.CENTER_CROP, photo.getScaleType());
        assertSame("shared violet/gold duotone grade",
                PaintQuality.duotoneFilter(), photo.getColorFilter());
        assertEquals("photo-duotone", photo.getTag());
    }

    @Test public void outgoingSwapPhotoIsGradedAndDecorative() {
        Activity a = activity();
        View layer = HeroTopicSwap.outgoingPhoto(
                a, R.drawable.photo_ball_grass, PremiumUi.PHOTO_DEEP);
        assertNotNull(layer);
        ImageView photo = (ImageView) ((FrameLayout) layer).getChildAt(0);
        assertGraded(photo);
        assertNull(photo.getContentDescription());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
        assertNull("no photo, no layer",
                HeroTopicSwap.outgoingPhoto(a, 0, PremiumUi.PHOTO_DEEP));
    }

    @Test public void lessonOpenerPhotoIsGradedAndDecorative() {
        Activity a = activity();
        FrameLayout opener = LessonOpener.create(a,
                R.drawable.photo_stadium_aerial, "TAKTIK",
                "Gegenpressing und Restverteidigung im Halbraum",
                "Wo steht die zweite Linie?", "Los geht es", () -> { });
        ImageView photo = (ImageView) opener.getChildAt(0);
        assertGraded(photo);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
    }

    @Test public void matchTilePhotoIsGradedAndDecorative() {
        Activity a = activity();
        String title = "Gegenpressing im Halbraum";
        View tile = DataDepthView.matchTile(a,
                new CanonicalReuse.Brief(1L, title, "", "", null),
                R.drawable.photo_pitch_aerial, true);
        ImageView photo = (ImageView) ((FrameLayout) tile).getChildAt(0);
        assertGraded(photo);
        // Photo stays decorative; the tile itself is the one
        // spoken stop and still names the match.
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
        assertNotNull(tile.getContentDescription());
        assertTrue(tile.getContentDescription().toString().contains(title));
        assertTrue(tile.isClickable());
    }

    @Test public void homeEnvironmentPhotoEntryIsGraded() {
        Activity a = activity();
        FrameLayout entry = ExperienceEnvironmentEntry.photoEntry(a,
                "HOME", "Session", "Today", "photo",
                R.drawable.photo_pitch_night, () -> { });
        ImageView photo = (ImageView) entry.getChildAt(0);
        assertGraded(photo);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
        assertTrue("entry stays the one spoken, tappable stop",
                entry.isClickable());
        assertNotNull(entry.getContentDescription());
    }

    @Test public void photoHeroIsGradedAndCreditStaysReachable() {
        Activity a = activity();
        PhotoHero hero = new PhotoHero(a, R.drawable.photo_pitch_night,
                null, TrequoWorld.HOME);
        ImageView photo = (ImageView) hero.getChildAt(0);
        assertGraded(photo);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                photo.getImportantForAccessibility());
        View credit = hero.getChildAt(2);
        assertTrue("credit button stays clickable", credit.isClickable());
        assertTrue("credit button stays focusable", credit.isFocusable());
        assertNotNull(credit.getContentDescription());
    }

    @Test public void gradedPhotoKeepsCallerLabel() {
        Activity a = activity();
        ImageView art = new ImageView(a);
        art.setContentDescription("Pitch at night");
        PhotoPanel.gradedPhoto(art, R.drawable.photo_pitch_night,
                PhotoDecode.BAND_W, PhotoDecode.BAND_H);
        assertGraded(art);
        assertEquals("labelled photo keeps its TalkBack stop",
                "Pitch at night", art.getContentDescription());
    }
}
