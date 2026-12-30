package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Last ungraded photograph sites: the Home club-photo band (bundled
 * and Commons bitmaps crossfading raw) and remote YouTube stills
 * (ThumbnailLoader). Both now carry the shared violet/gold duotone
 * grade; geometry, credit/crossfade and the thumbnail stale-fetch
 * tag guard are unchanged. Behaviour assertions only -- no pins.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClubThumbPhotoGradeTest {

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static void collectImages(View v, List<ImageView> out) {
        if (v instanceof ImageView) out.add((ImageView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectImages(g.getChildAt(i), out);
            }
        }
    }

    @After public void clearThumbs() {
        ThumbnailLoader.clearCacheForTests();
    }

    @Test public void clubBandLayersAreGradedDecorativeFullBleed() {
        Activity a = activity();
        LinearLayout parent = new LinearLayout(a);
        View root = ClubPhotoStrip.create(a, parent);
        assertNotNull(root);
        assertEquals("home-club-photos", root.getTag());
        assertSame("band stays in its parent slot", parent, root.getParent());
        List<ImageView> images = new ArrayList<>();
        collectImages(root, images);
        assertEquals("front + back crossfade layers", 2, images.size());
        for (ImageView photo : images) {
            assertSame("shared violet/gold duotone grade",
                    PaintQuality.duotoneFilter(), photo.getColorFilter());
            assertEquals("photo-duotone", photo.getTag());
            assertEquals(ImageView.ScaleType.CENTER_CROP, photo.getScaleType());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                    photo.getImportantForAccessibility());
            // No layout regression: each layer still fills the band.
            assertEquals(ViewGroup.LayoutParams.MATCH_PARENT,
                    photo.getLayoutParams().width);
            assertEquals(ViewGroup.LayoutParams.MATCH_PARENT,
                    photo.getLayoutParams().height);
        }
        assertTrue("one layer starts hidden for the crossfade",
                images.get(0).getAlpha() == 0f || images.get(1).getAlpha() == 0f);
    }

    @Test public void thumbnailStillIsGradedAndKeepsUrlTag() {
        Activity a = activity();
        String url = "https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg";
        Bitmap bmp = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888);
        ThumbnailLoader.putCacheForTests(url, bmp);
        ImageView still = new ImageView(a);
        still.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ThumbnailLoader.load(still, url);
        assertNotNull("cached still applied", still.getDrawable());
        assertSame("shared violet/gold duotone grade",
                PaintQuality.duotoneFilter(), still.getColorFilter());
        // Tag stays the URL: it is the stale-fetch guard, so the
        // bundled-photo "photo-duotone" tag must not replace it.
        assertEquals(url, still.getTag());
        assertEquals(ImageView.ScaleType.CENTER_CROP, still.getScaleType());
    }

    @Test public void refusedThumbnailUrlStaysUntouched() {
        Activity a = activity();
        ImageView still = new ImageView(a);
        ThumbnailLoader.load(still, "https://example.com/still.jpg");
        assertNull(still.getDrawable());
        assertNull(still.getTag());
        assertNull(still.getColorFilter());
        ThumbnailLoader.load(null, "https://i.ytimg.com/vi/x/hqdefault.jpg");
        ThumbnailLoader.load(still, null);
        assertNull(still.getColorFilter());
    }
}
