package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Graded photo hero (design system, 16 Dec 2026): a full-bleed real photograph, graded into the
 * page's {@link TrequoWorld} ground by a four-stop scrim (darker at the top for the status bar,
 * clear in the middle, rising to the ground at the bottom so the cover headline stays readable),
 * and a small "i" credit button at the bottom right that opens the photographer, licence and
 * source from {@link PhotoLicence}. When no licence is recorded the sheet says so plainly.
 *
 * <p>This view never decides whether a photo may ship: callers keep gating with
 * {@link PhotoLicence#shippable(String)}. Photos only; no generated imagery.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class PhotoHero extends FrameLayout {
    private final ImageView image;
    private final View scrim;
    private final TextView credit;
    private final TrequoWorld world;
    private final String file;

    PhotoHero(Context context, int drawableRes, String photoFile, TrequoWorld world) {
        this(context, context.getResources().getDrawable(drawableRes, null), photoFile, world);
    }

    /** Same hero from an already loaded drawable, for photos bundled under assets/photos. */
    PhotoHero(Context context, android.graphics.drawable.Drawable photo, String photoFile, TrequoWorld world) {
        super(context);
        this.world = world;
        this.file = photoFile;
        setBackgroundColor(world.bg);
        setClipChildren(true);

        image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImageDrawable(photo);
        // Same violet/gold duotone every other photo surface ships
        // (PhotoPanel discipline): the scrim alone left this hero --
        // the Home session cover -- raw green in the locked palette.
        image.setColorFilter(PaintQuality.duotoneFilter());
        image.setTag("photo-duotone");
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams imageLp = new LayoutParams(-1, -1);
        int bleed = PremiumUi.dp(context, HeroState.PARALLAX_MAX_DP);
        imageLp.topMargin = -bleed;
        imageLp.bottomMargin = -bleed;
        addView(image, imageLp);

        scrim = HeroState.scrimView(context, world.bg, true);
        addView(scrim, new LayoutParams(-1, -1));

        credit = new TextView(context);
        credit.setText(credit.getContext().getString(R.string.lint_b_info_mark));
        credit.setTypeface(TrequoType.headline(context));
        credit.setTextSize(PremiumUi.CAPTION_SP);
        credit.setTextColor(PremiumUi.WHITE);
        credit.setGravity(Gravity.CENTER);
        credit.setContentDescription(credit.getContext().getString(R.string.cd_photo_credit));
        credit.setMinWidth(PremiumUi.dp(context, TrequoTokens.TOUCH_MIN_DP));
        credit.setMinHeight(PremiumUi.dp(context, TrequoTokens.TOUCH_MIN_DP));
        TrequoA11y.buttonRole(credit);
        credit.setOnClickListener(v -> showCredit());
        // The visible disc is 26dp; the 48dp touch area is the transparent inset around it.
        int inset = PremiumUi.dp(context, (TrequoTokens.TOUCH_MIN_DP - 26) / 2);
        credit.setBackground(new android.graphics.drawable.InsetDrawable(
                circle(PremiumUi.SHADOW_40, PremiumUi.WHITE_33, PremiumUi.dp(context, 1)), inset));
        LayoutParams lp = new LayoutParams(-2, -2, Gravity.END | Gravity.BOTTOM);
        lp.setMargins(0, 0, PremiumUi.dp(context, 4), PremiumUi.dp(context, 4));
        addView(credit, lp);
        // Hero-state layers: photo bg (parallax lag 0.5), scrim mid.
        // Credit is not bound fg here: bindHeadline's second binding
        // set it mid and overwrote the fg offset every scroll frame.
        HeroState.startDrift(image);
        HeroState.bindParallax(this, image, scrim, null);
    }

    /** Caller headline/content as parallax FG (1.6); credit drops to
     *  MID (1.0). Registered after the constructor binding, so its
     *  credit offset wins on scroll. */
    void bindHeadline(View headline) {
        HeroState.bindParallax(this, null, credit, headline);
    }

    /** Pans the photo inside its crop, as the mockups do with object-position (0..1 each axis). */
    void setFocus(float x, float y) {
        image.setScaleType(ImageView.ScaleType.MATRIX);
        image.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> applyFocus(x, y));
    }

    private void applyFocus(float fx, float fy) {
        if (image.getDrawable() == null) return;
        int vw = image.getWidth();
        int vh = image.getHeight();
        int dw = image.getDrawable().getIntrinsicWidth();
        int dh = image.getDrawable().getIntrinsicHeight();
        if (vw == 0 || vh == 0 || dw <= 0 || dh <= 0) return;
        float scale = Math.max((float) vw / dw, (float) vh / dh);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(scale, scale);
        m.postTranslate((vw - dw * scale) * fx, (vh - dh * scale) * fy);
        image.setImageMatrix(m);
    }

    /** The credit lines the "i" sheet shows; testable without a window. */
    String creditText() {
        PhotoLicence.Entry e = file == null ? null : PhotoLicence.entry(file);
        if (e == null) return "No licence recorded for this photo.";
        if (!e.shippable()) return "Licence not yet confirmed for this photo.";
        return e.author + "\n" + e.licence + "\n" + e.sourceUrl;
    }

    TrequoWorld world() {
        return world;
    }

    private void showCredit() {
        if (!(getContext() instanceof Activity)) return;
        Activity a = (Activity) getContext();
        TextView body = TrequoUi.text(a, creditText(), 14, TrequoTheme.TEXT, false);
        body.setTypeface(TrequoType.sans(a));
        PremiumShell.sheet(a, "Photo credit", body).show();
    }

    private static GradientDrawable circle(int fill, int stroke, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        d.setStroke(strokePx, stroke);
        return d;
    }


}
