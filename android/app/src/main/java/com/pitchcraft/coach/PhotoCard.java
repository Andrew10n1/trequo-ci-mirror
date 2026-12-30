package com.pitchcraft.coach;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Editorial card with a photograph on top: the photo is cropped to
 * fill the header under the cinematic grade (duotone photograph,
 * violet scrim, {@link CinematicBleed} glow/line-work/grain — the
 * Create/Session hero treatment), the kicker and display title sit
 * on the photo (light text on the scrim, so contrast does not
 * depend on the picture), and the card's content area follows.
 * Reusable wherever a text-only panel should carry an image
 * (Masterclass module cards, the Decide simulator card).
 *
 * Layout contract: child 0 is the photo header, child 1 is the padded content column ({@link #content}).
 * The header is a minimum height, not a fixed height: at XL font
 * scale or with a long German title the type block grows the
 * header and the photo/scrim/grade fill the taller box, so the
 * kicker is never clipped off the top of a fixed 150dp frame.
 */
final class PhotoCard {
    private PhotoCard() {}

    // Scrim stops, mirroring PremiumUi.GROUND_67/70/95 alphas
    // (0xAA/0xB3/0xF2 over deep violet #201438). One step deeper
    // than the original 60/65 stops: combined with the cinematic
    // grade, 60/65 gave only 0.836 darkening at 0.45H (top of
    // the type band, where a two-line title's kicker lands),
    // under the 0.85 floor PhotoCardTest pins for lavender type
    // over a worst-case bright photo; 67/70 lifts it to 0.860
    // while the subject window near the top stays lightest.
    static final float[] SCRIM_ALPHA = {0.67f, 0.70f, 0.95f};

    /**
     * Header minimum height for a requested photo height at the
     * current font scale. Pure; pinned by test. The photo keeps
     * its editorial proportion at 1.0, grows part-way with XL type
     * (capped, so a 2.0 font scale does not turn every card into a
     * poster), and the wrap-content type block grows it further
     * whenever the title actually needs the room.
     */
    static int headerMinHeightDp(int requestedDp, float fontScale) {
        int base = Math.max(96, Math.min(240, requestedDp));
        float scale = Math.max(1f, Math.min(1.3f, fontScale));
        return Math.round(base * scale);
    }

    /** Scrim alpha at a header height fraction. Pure. */
    static float scrimAlphaAt(float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        if (f <= 0.5f) {
            return SCRIM_ALPHA[0] + (SCRIM_ALPHA[1] - SCRIM_ALPHA[0]) * (f / 0.5f);
        }
        return SCRIM_ALPHA[1]
                + (SCRIM_ALPHA[2] - SCRIM_ALPHA[1]) * ((f - 0.5f) / 0.5f);
    }

    /**
     * Combined darkening over the photograph at a height fraction:
     * card scrim plus the cinematic over-photo grade. Pure; the
     * bottom type band (kicker + title) must stay deep enough for
     * lavender/gold type on a worst-case bright photo area.
     */
    static float combinedAlphaAt(float fraction) {
        float scrim = scrimAlphaAt(fraction);
        float grade = CinematicBleed.gradeAlphaAt(true, fraction);
        return 1f - (1f - scrim) * (1f - grade);
    }

    static LinearLayout create(Activity a, int photoRes, int photoHeightDp,
                               String kicker, String title) {
        return create(a, photoRes, photoHeightDp, kicker, title, TrequoWorld.HOME);
    }

    static LinearLayout create(Activity a, int photoRes, int photoHeightDp,
                               String kicker, String title, TrequoWorld world) {
        LinearLayout card = TrequoUi.card(a);
        card.setPadding(0, 0, 0, 0);
        card.setClipToOutline(true);

        FrameLayout header = new FrameLayout(a);
        float fontScale = a.getResources().getConfiguration().fontScale;
        header.setMinimumHeight(PremiumUi.dp(a,
                headerMinHeightDp(photoHeightDp, fontScale)));
        header.setBackgroundColor(PremiumUi.DEEP);

        ImageView image = new ImageView(a);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // Sampled decode to the card box, not full-size
        // setImageResource (PhotoPanel discipline), then the
        // violet-to-gold duotone so a raw green/lime photograph
        // lands in the locked palette.
        PhotoPanel.setSampledPhoto(image, photoRes,
                PhotoDecode.BAND_W, PhotoDecode.BAND_H);
        image.setColorFilter(PaintQuality.duotoneFilter());
        image.setTag("photo-duotone");
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(image, new FrameLayout.LayoutParams(-1, -1));

        View scrim = new View(a);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PremiumUi.GROUND_67, PremiumUi.GROUND_70, PremiumUi.GROUND_95}));
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        // Cinematic grade/glow/pitch line-work/grain over the
        // duotoned photo, under the type (Create/Session pattern).
        // Decorative only: never clickable, never spoken.
        CinematicBleed cinematic = new CinematicBleed(a, world, true);
        cinematic.setTag("photo-card-cinematic-bleed");
        header.addView(cinematic, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout text = new LinearLayout(a);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.BOTTOM);
        text.setPadding(PremiumUi.dp(a, 15), PremiumUi.dp(a, 12), PremiumUi.dp(a, 15), PremiumUi.dp(a, 12));
        if (kicker != null && !kicker.isEmpty()) {
            text.addView(EditorialUi.label(a, kicker, PremiumUi.PITCH_MARK));
        }
        TextView heading = EditorialUi.text(a, title, 26, PremiumUi.PITCH_TEXT);
        heading.setTypeface(EditorialUi.display(a));
        heading.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        text.addView(heading);
        // Wrap width, not MATCH_PARENT: FrameLayout excludes
        // MATCH_PARENT children from its max-height pass
        // (measureAllChildren is off), so a full-width type block
        // never grew the header -- long/XL titles clipped inside
        // the minimum instead. Wrap width is measured AT_MOST the
        // header width, so the title still wraps at the card edge
        // and its measured height grows the header past the
        // minimum when it needs the room.
        FrameLayout.LayoutParams textParams =
                new FrameLayout.LayoutParams(-2, -2,
                        Gravity.BOTTOM | Gravity.START);
        header.addView(text, textParams);
        card.addView(header, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(PremiumUi.dp(a, 15), PremiumUi.dp(a, 12), PremiumUi.dp(a, 15), PremiumUi.dp(a, 16));
        card.addView(content, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    /** The padded column under the photo; add the card's body here. */
    static LinearLayout content(LinearLayout photoCard) {
        return (LinearLayout) photoCard.getChildAt(1);
    }
}
