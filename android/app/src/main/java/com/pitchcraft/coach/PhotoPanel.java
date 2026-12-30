package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Photo-led surface: a licensed photograph (see docs/photo-credits.md) cropped to fill, with a carbon scrim so type on top stays readable.
 * Decorative only: hidden from accessibility, the text laid over it carries the meaning.
 */
final class PhotoPanel {
    private PhotoPanel() {
    }

    /** {@code graded}: duotone the photograph itself (violet shadow to
     *  gold-cream highlight, PaintQuality) under the same scrim, so a
     *  raw green/lime photo lands in the locked palette. Every caller
     *  now grades (Learn track rail and Home environment entries were
     *  the last two raw sites); the ungraded overload is gone so a
     *  new surface cannot silently ship an ungraded photograph. */
    static FrameLayout create(Context c, int drawableRes, float scrimTop, float scrimBottom,
                              boolean graded) {
        FrameLayout panel = new FrameLayout(c);
        panel.setBackgroundColor(PremiumUi.DEEP);
        panel.setClipChildren(true);
        ImageView photo = new ImageView(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Sampled decode to the hero box, not full-size setImageResource.
        setSampledPhoto(photo, drawableRes, PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        if (graded) {
            photo.setColorFilter(PaintQuality.duotoneFilter());
            photo.setTag("photo-duotone");
        }
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        // Guaranteed HeroState gradient, so type over bright track photos
        // (t3/t11/t12) stays readable. Caller scrimTop/scrimBottom are
        // kept for call-site compatibility; the token gradient meets or
        // exceeds every current caller's bottom floor (0.90+, the
        // PhotoScrimProof minimum) and raises the old 0.05 tops to 0.72.
        View scrim = HeroState.scrimView(c, PremiumUi.PHOTO_DEEP, false);
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        View tick = new View(c);
        tick.setBackgroundColor(PremiumUi.GOLD);
        tick.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int d = PremiumUi.dp(c, 1);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(28 * d, 3 * d);
        tp.setMargins(12 * d, 0, 0, 0);
        panel.addView(tick, tp);
        return panel;
    }

    /** Sampled decode + violet/gold duotone grade for a caller-owned
     *  photo ImageView (the PhotoCard/PhotoPanel discipline): never a
     *  full-size raw setImageResource, so no surface flashes an
     *  ungraded green frame inside the locked palette. Accessibility
     *  stays the caller's call: decorative heroes keep
     *  IMPORTANT_FOR_ACCESSIBILITY_NO, a labelled photo keeps its
     *  content description. */
    static void gradedPhoto(ImageView image, int drawableRes,
                            int targetW, int targetH) {
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        setSampledPhoto(image, drawableRes, targetW, targetH);
        image.setColorFilter(PaintQuality.duotoneFilter());
        image.setTag("photo-duotone");
    }

    /** Sampled decode into the target box (PhotoDecode discipline),
     *  falling back to the resource if the decode yields nothing.
     *  Shared by the hero panel and PhotoCard headers. */
    static void setSampledPhoto(ImageView image, int drawableRes,
                                int targetW, int targetH) {
        android.content.Context c = image.getContext();
        android.graphics.BitmapFactory.Options bounds =
                new android.graphics.BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeResource(c.getResources(), drawableRes, bounds);
        android.graphics.BitmapFactory.Options opts =
                new android.graphics.BitmapFactory.Options();
        opts.inSampleSize = PhotoDecode.sampleSize(bounds.outWidth, bounds.outHeight,
                targetW, targetH);
        android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(
                c.getResources(), drawableRes, opts);
        if (bmp != null) image.setImageBitmap(bmp); else image.setImageResource(drawableRes);
    }

}
