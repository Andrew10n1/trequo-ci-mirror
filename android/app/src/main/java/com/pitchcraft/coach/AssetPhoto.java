package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.io.InputStream;

/**
 * Loads photos already bundled in the APK: assets/photos/&lt;name&gt;.webp by
 * name, or a compiled drawable (the track/hero photos) by resource id.
 * The Bitmap accessors exist for surfaces that draw the bitmap themselves
 * (CoverStripView, ScenePitchView underlay, SharedElementHost) so one decode
 * is the single shared image. Nothing here fetches or generates a photo.
 */
final class AssetPhoto {
    private AssetPhoto() {
    }

    static Drawable load(Context context, String name) {
        Bitmap b = loadBitmap(context, name);
        return b == null ? null : new BitmapDrawable(context.getResources(), b);
    }

    /** The bundled asset photo as a Bitmap, or null when missing/unreadable. */
    static Bitmap loadBitmap(Context context, String name) {
        if (context == null || name == null || !name.matches("[a-z0-9-]+")) return null;
        try (InputStream in = context.getAssets().open("photos/" + name + ".webp")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * A compiled drawable photo (e.g. R.drawable.photo_track_t5, hero_lernen)
     * decoded at roughly {@code targetWidthPx} wide via power-of-two sampling,
     * so a strip of covers never holds every 1080px source at full size.
     * Returns null for res 0 (the typographic-cover case) or a failed decode;
     * callers keep their no-photo treatment instead of substituting another.
     */
    static Bitmap loadResourceBitmap(Context context, int resId, int targetWidthPx) {
        if (context == null || resId == 0) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(context.getResources(), resId, bounds);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sampleSize(bounds.outWidth, targetWidthPx);
            return BitmapFactory.decodeResource(context.getResources(), resId, o);
        } catch (Exception e) {
            return null;
        }
    }

    /** Largest power of two that keeps the decoded width at or above the target. */
    static int sampleSize(int sourceWidth, int targetWidthPx) {
        int sample = 1;
        if (sourceWidth <= 0 || targetWidthPx <= 0) return sample;
        while (sourceWidth / (sample * 2) >= targetWidthPx) sample *= 2;
        return sample;
    }

    /** A graded photo hero for the file, or null when the photo is not bundled. Focus pans the crop (0..1). */
    static PhotoHero hero(Context context, String name, TrequoWorld world, float fx, float fy) {
        Drawable d = load(context, name);
        if (d == null) return null;
        PhotoHero hero = new PhotoHero(context, d, name, world);
        hero.setFocus(fx, fy);
        return hero;
    }
}
