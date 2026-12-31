package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Editorial presentation layer for the four redesigned screens (Heute, Lernen, Lektion, Coach).
 *
 * <p>Presentation only: these helpers draw the photo heroes, glass cards, serif display type and
 * cream controls from tokens, and never read or write curriculum, progress or coach state.
 *
 * <p>Royal Purple (T1, 4 Dec 2026): masthead rules, kickers, section labels and rules are
 * <p>dark violet editorial identity (15 Dec 2026): deep-violet ground {@code #201438}, ink type
 * {@code #F3EDF8} / muted lavender {@code #9C8BB5}, accent is burnt violet {@code #B896FF}.
 * Serif display headlines stay (editorial). The masthead itself lives in HomeHub (Lane A);
 * this file owns the kickers, rules, hero scrims, step bar and glass cards. This file owns
 * no data-table styling, so no FM data-table helpers were added here — the assembly lane
 * owns them (see T1 RECORD.md). The legacy cream pill is gone (UX-4, Dec 2026): every
 * former pill site now uses the one gold primary builder, {@link TrequoUi#primaryButton}.
 */
/** Kit freeze (P1-08): no new chip/button/row factories here; new
 *  controls come from TrequoButtons + TrequoUi + PremiumShell.
 *  Budgets pinned by tools/check-code-gates.py. */
final class EditorialUi {

    /** Royal Purple ground: page ink, hero scrims, glass fills (4 Dec 2026; was {@code 0xFF0B0D0C}). */
    static final int INK = PremiumUi.GROUND;
    /** Lavender-white display text (was cream {@code 0xFFF3EEE4}). */
    static final int CREAM = PremiumUi.CREAM;
    /** Muted ink secondary text (was lavender, before that {@code 0xFFA9A296}). */
    static final int CREAM_MUTED = PremiumUi.MUTED;
    /** Soft gold editorial accent (was {@code 0xFFD8B87E}). */
    static final int GOLD = PremiumUi.GOLD;
    static final int GLASS = PremiumUi.GLASS;
    static final int GLASS_BORDER = PremiumUi.GLASS_BORDER;

    /**
     * 4 dp spacing scale shared by every tab screen: use these instead of one-off literals.
     * These ARE the {@link TrequoTheme#space} steps in dp (step 1 = 4dp … step 8 = 48dp) —
     * one scale, not two (UX-1, Dec 2026): new call sites prefer {@code TrequoTheme.space(c, n)}
     * where a pixel value is needed, and these constants where a dp value is needed
     * (e.g. {@code PremiumUi.dp(c, SPACE4)}). Values deliberately off the scale (hero padding, type
     * sizes, hairlines) stay literal and are not forced onto it.
     */
    static final int SPACE1 = PremiumUi.SPACE_4_DP;
    static final int SPACE2 = PremiumUi.SPACE_8_DP;
    static final int SPACE3 = PremiumUi.SPACE_12_DP;
    static final int SPACE4 = PremiumUi.SPACE_16_DP;
    static final int SPACE5 = PremiumUi.SPACE_24_DP;
    static final int SPACE6 = PremiumUi.SPACE_32_DP;
    static final int SPACE7 = PremiumUi.SPACE_40_DP;
    static final int SPACE8 = PremiumUi.SPACE_48_DP;

    /** Two structural radii: glass cards and compact controls. Pills stay fully rounded. */
    static final int RADIUS_CARD = PremiumUi.RADIUS_DP;
    static final int RADIUS_SOFT = PremiumUi.RADIUS_SMALL_DP;

    /** Two elevation levels: flat glass and a restrained raised card. */
    static final float ELEVATION_FLAT = PremiumUi.ELEVATION_FLAT;
    static final float ELEVATION_RAISED = PremiumUi.ELEVATION_RAISED;

    /** Editorial type steps, aliased to the role scale in TrequoTheme plus the overline size. */
    static final float TYPE_DISPLAY = TrequoTokens.TEXT_DISPLAY;
    static final float TYPE_TITLE = TrequoTokens.TEXT_TITLE;
    static final float TYPE_BODY = TrequoTokens.TEXT_BODY;
    static final float TYPE_CONTROL = TrequoTokens.TEXT_CONTROL;
    static final float TYPE_CAPTION = TrequoTokens.TEXT_CAPTION;
    static final float TYPE_OVERLINE = TrequoTokens.OVERLINE_SP;

    private static Typeface displayFace;
    private static Typeface italicFace;

    private EditorialUi() {
    }

    static Typeface display(Context context) {
        // Lane A redo 2026-12-28 (owner 2/20): display is Hanken
        // semibold like refs 2/4/10/11; Noto Serif Display retired
        // from UI chrome (reader body keeps Source Serif).
        if (displayFace == null) displayFace = TrequoType.sansSemibold(context);
        return displayFace;
    }

    static Typeface italic(Context context) {
        if (italicFace == null) {
            try {
                italicFace = context.getResources().getFont(R.font.source_serif4_italic);
            } catch (RuntimeException e) {
                italicFace = Typeface.create(Typeface.SERIF, Typeface.ITALIC);
            }
        }
        return italicFace;
    }

    static TextView text(Context context, String value, float size, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    /** Small mono sentence-case label above titles and inside cards (20/20 type). */
    static TextView label(Context context, String value, int color) {
        TextView view = text(context, PremiumUi.sentenceCase(value), TYPE_OVERLINE, color);
        view.setTypeface(TrequoType.monoMedium(context));
        view.setLetterSpacing(0f);
        view.setLineSpacing(PremiumUi.dp(context, 3), 1f);
        // W5 XL/320: tracked caps wrap to two lines, never mid-word.
        view.setSingleLine(false);
        view.setMaxLines(2);
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return view;
    }

    static TextView display(Context context, String value, int color) {
        TextView view = new FitDisplay(context);
        view.setText(value);
        view.setTextSize(PremiumUi.DISPLAY_SP);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setTypeface(display(context));
        view.setSingleLine(true);
        view.setMaxLines(1);
        view.setEllipsize(null);
        TrequoA11y.heading(view);
        return view;
    }

    /** System font scale as a display-size multiplier, capped at 1.15x:
        below 1x text never shrinks, above 1.15x display type stops
        growing so a 76sp hero headline cannot clip at large-text
        settings (body text elsewhere is never capped). */
    static float cappedFontScale(float fontScale) {
        return Math.min(1.15f, Math.max(1f, fontScale));
    }

    /**
     * A single-line display title that grows to fill the width the layout gives it.
     *
     * <p>Auto-size text does not grow a wrap-content view, and a fixed 56sp leaves the headline
     * small on a phone. This measures the widest size that still fits and sets it once the width
     * is known.
     */
    static final class FitDisplay extends TextView {
        private float fitted = -1f;
        private int wrapLines = 1;
        private float maxSp = 150f;
        private float minSp = 18f;

        /** Cap the fitted size (hero state: HeroState.DISPLAY_SP, 46sp). */
        void setMaxDisplaySp(float sp) { maxSp = sp; fitted = -1f; requestLayout(); }

        /** Floor the fitted size (hero state: 40sp; German compounds
         *  wrap/ellipsize at the floor instead of shrinking to microtype). */
        void setMinDisplaySp(float sp) { minSp = sp; fitted = -1f; requestLayout(); }

        FitDisplay(Context context, android.util.AttributeSet attrs) {
            this(context);
        }

        FitDisplay(Context context) {
            super(context);
        }

        /** Lets the title wrap instead of shrinking to one line: it still grows to fill the width. */
        void setWrapLines(int lines) {
            wrapLines = Math.max(1, lines);
            setSingleLine(wrapLines == 1);
            setMaxLines(wrapLines);
            setEllipsize(wrapLines == 1 ? android.text.TextUtils.TruncateAt.END : null);
            fitted = -1f;
            requestLayout();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            fit(w);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            fit(MeasureSpec.getSize(widthMeasureSpec));
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        private void fit(int width) {
            if (width <= 0) return;
            String text = getText().toString();
            if (text.isEmpty()) return;
            // Display size honours font scale capped at 1.15x. The floor
            // (18sp general, 40sp hero) is absolute: past it the title
            // wraps/ellipsizes at the floor rather than shrinking below
            // readable display size.
            float fontScale = getContext().getResources().getConfiguration().fontScale;
            float low = PremiumUi.dp(getContext(), Math.round(minSp)),
                    high = Math.max(low, PremiumUi.dp(getContext(), Math.round(maxSp)) * cappedFontScale(fontScale));
            if (fits(text, high, width)) {
                apply(high);
                return;
            }
            for (int i = 0; i < 24; i++) {
                float mid = (low + high) / 2f;
                if (fits(text, mid, width)) low = mid; else high = mid;
            }
            apply(low);
        }

        private boolean fits(String text, float px, int width) {
            if (wrapLines == 1) {
                Paint paint = new Paint(getPaint());
                paint.setTextSize(px);
                return paint.measureText(text) <= width;
            }
            android.text.TextPaint paint = new android.text.TextPaint(getPaint());
            paint.setTextSize(px);
            android.text.StaticLayout layout = android.text.StaticLayout.Builder
                    .obtain(text, 0, text.length(), paint, width)
                    .setLineSpacing(0f, .92f)
                    .setIncludePad(false)
                    .build();
            return layout.getLineCount() <= wrapLines;
        }

        private void apply(float px) {
            if (Math.abs(px - fitted) < 0.5f) return;
            fitted = px;
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
        }
    }

    static TextView italic(Context context, String value, float size, int color) {
        TextView view = text(context, value, size, color);
        view.setTypeface(italic(context));
        view.setLineSpacing(PremiumUi.dp(context, 3), 1f);
        return view;
    }

    static TextView body(Context context, String value, float size, int color) {
        TextView view = text(context, value, size, color);
        view.setLineSpacing(PremiumUi.dp(context, 6), 1f);
        return view;
    }

    /** The one signature entrance: the first home cards run the FEAT-18 "Enter" move
        (MOTION_CARD_MS = MOTION_MOVE_ENTER_MS, 200 ms, one easing curve), staggered
        45 ms apart, alpha and translationY only. Skipped entirely under reduce
        motion, so nothing moves when it is off. */
    static void settleCards(View... cards) {
        // Shared cinematic editorial stagger (SessionMotion): fade +
        // 18dp rise + glass scale on the emphasized curve. The old
        // loop also bailed on the first card under reduce motion,
        // leaving later cards untouched; the shared helper settles
        // every card to exact rest instead.
        SessionMotion.settleCards(cards);
    }

    /** Premium plate: deep-to-raised diagonal, gold-tinted hairline, 18dp radius, 20dp padding. */
    static LinearLayout card(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{TrequoTheme.SURFACE_RAISED, TrequoTheme.SURFACE_DEEP});
        shape.setCornerRadius(PremiumUi.dp(context, RADIUS_CARD));
        shape.setStroke(Math.max(1, PremiumUi.dp(context, 1)), TrequoTheme.BORDER);
        card.setBackground(shape);
        card.setElevation(ELEVATION_FLAT);
        int pad = PremiumUi.dp(context, TrequoTheme.PREMIUM_PAGE_PAD_DP);
        card.setPadding(pad, pad, pad, pad);
        return card;
    }

    /** Full-bleed photographic hero with kickers, display title and an italic subtitle. */
    static FrameLayout hero(Activity a, int photo, int heightDp, String leftKicker, String rightKicker,
                            String title, String subtitle) {
        return hero(a, photo, heightDp, leftKicker, rightKicker, title, subtitle, 1);
    }

    static FrameLayout hero(Activity a, int photo, int heightDp, String leftKicker, String rightKicker,
                            String title, String subtitle, int titleLines) {
        return hero(a, photo, heightDp, leftKicker, rightKicker, title, subtitle, titleLines, false);
    }

    /**
     * Hero state (HeroState): 0.80 of display height (11%H rail peek
     * above the floating dock), display type capped at 46sp with a
     * 40sp floor, guaranteed scrim, shimmer + 3-layer parallax.
     * Entry screens only; story/reader heroes keep hero() heights so
     * shared-element landing bounds do not move.
     */
    /** Hero heading floor sp by width: the fixed 40sp floor made
     *  "Understand" wider than a 320dp hero, breaking mid-word
     *  ("Understan/d", rp-320-learn). Pure. */
    static float heroHeadingFloorSp(int widthDp) {
        if (widthDp > 0 && widthDp < 340) return 30f;
        if (widthDp > 0 && widthDp < 390) return 34f;
        return HeroState.DISPLAY_FLOOR_SP;
    }

    /** Hero heading cap sp by width/font scale, same reason. Pure. */
    static float heroHeadingMaxSp(int widthDp, float fontScale) {
        float sp = HeroState.DISPLAY_SP;
        if (widthDp > 0 && widthDp < 390) sp *= widthDp / 390f;
        if (fontScale > 1f) sp /= (float) Math.sqrt(fontScale);
        return Math.max(30f, sp);
    }

    static FrameLayout heroState(Activity a, int photo, String leftKicker, String rightKicker,
                                 String title, String subtitle, int titleLines) {
        return heroState(a, photo, leftKicker, rightKicker, title, subtitle, titleLines, 0);
    }

    /**
     * Hero state whose first viewport also carries {@code belowHeroDp}
     * of content under the hero (Learn's CTA): the hero shrinks just
     * enough that hero + content clear the floating dock instead of
     * sliding under it (render check 21 Dec).
     */
    static FrameLayout heroState(Activity a, int photo, String leftKicker, String rightKicker,
                                 String title, String subtitle, int titleLines, int belowHeroDp) {
        return heroState(a, photo, leftKicker, rightKicker, title, subtitle,
                titleLines, belowHeroDp, 22);
    }

    /**
     * Hero state with an explicit content bottom pad. The default
     * pad (nav pill + inset + 22dp) assumes the hero runs behind
     * the floating dock; when {@code belowHeroDp} content is
     * reserved under the hero instead (Learn's CTA + track row),
     * that pad is a second dock reserve inside the hero --
     * renders-978 Learn measured it as an 11.4%H dead band
     * between subtitle and CTA. Such callers pass a plain 18dp
     * pad; every other caller keeps the default above.
     */
    static FrameLayout heroState(Activity a, int photo, String leftKicker, String rightKicker,
                                 String title, String subtitle, int titleLines, int belowHeroDp,
                                 int contentBottomPadDp) {
        // Size against the scroll viewport (dock band reserved
        // below it), not the display: display height pushed the
        // below-hero row past the fold on every hero family.
        int viewport = a instanceof MainActivity
                ? HeroState.windowHeightDp((MainActivity) a)
                : HeroState.viewportDp(a);
        return hero(a, photo,
                HeroState.firstViewportHeightDp(viewport, belowHeroDp),
                leftKicker, rightKicker, title, subtitle, titleLines, true, true,
                contentBottomPadDp);
    }

    /** {@code cropToHeight}: the photo is cropped to {@code heightDp} instead of sizing the hero by its own aspect ratio. */
    static FrameLayout hero(Activity a, int photo, int heightDp, String leftKicker, String rightKicker,
                            String title, String subtitle, int titleLines, boolean cropToHeight) {
        return hero(a, photo, heightDp, leftKicker, rightKicker, title, subtitle,
                titleLines, cropToHeight, false);
    }

    private static FrameLayout hero(Activity a, int photo, int heightDp, String leftKicker,
                            String rightKicker, String title, String subtitle, int titleLines,
                            boolean cropToHeight, boolean heroState) {
        return hero(a, photo, heightDp, leftKicker, rightKicker, title, subtitle,
                titleLines, cropToHeight, heroState,
                heroState ? 22 : 18);
    }

    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    private static FrameLayout hero(Activity a, int photo, int heightDp, String leftKicker,
                            String rightKicker, String title, String subtitle, int titleLines,
                            boolean cropToHeight, boolean heroState, int contentBottomPadDp) {
        FrameLayout frame = new FrameLayout(a);
        // Sampled decode + cinematic duotone (PhotoPanel/PhotoCard
        // discipline), not a raw full-size setImageResource: the
        // Home cover and reader band were the last editorial heroes
        // sitting ungraded green in the violet world. Geometry is
        // untouched -- same match-parent/parallax layout params
        // below, same frame minimum height -- so 320dp/XL/DE type
        // behaviour and shared-element landing bounds do not move.
        ImageView image = gradedPhoto(a, photo,
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        // Bg layer oversized by the parallax cap top/bottom (negative
        // margins keep the frame height exact) so lag never exposes an edge.
        FrameLayout.LayoutParams imageLp = new FrameLayout.LayoutParams(-1,
                cropToHeight ? PremiumUi.dp(a, heightDp + 2 * HeroState.PARALLAX_MAX_DP) : -1);
        if (cropToHeight) {
            imageLp.topMargin = -PremiumUi.dp(a, HeroState.PARALLAX_MAX_DP);
            imageLp.bottomMargin = -PremiumUi.dp(a, HeroState.PARALLAX_MAX_DP);
        }
        frame.addView(image, imageLp);

        // Guaranteed HeroState scrim gradient on every editorial hero:
        // alpha floor 0.72, top type zone 0.84, bottom type zone 0.92+.
        // Hero state is world, not card: the scrim bottom goes fully
        // opaque in the page ground so the hero melts into the page
        // with no card edge. Reader/story bands keep the translucent
        // bottom their shared-element landing was measured against.
        View scrim = HeroState.scrimView(a, PremiumUi.PHOTO_DEEP, heroState);
        frame.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        // Hero state fills the viewport behind the floating nav pill:
        // bottom type clears it (68dp pill + 12dp inset + 22dp air),
        // unless the caller reserved dock-clear content below the
        // hero and passed a plain pad (see heroState overload).
        content.setPadding(PremiumUi.dp(a, TrequoTheme.PREMIUM_PAGE_PAD_DP), PremiumUi.dp(a, 26),
                PremiumUi.dp(a, TrequoTheme.PREMIUM_PAGE_PAD_DP),
                PremiumUi.dp(a, contentBottomPadDp));
        // Kickers are their own layer (parallax MID, 1.0): they must not
        // ride inside the headline content (FG, 1.6) or the layers invert.
        // Full-strength ink: alpha-washed kickers failed 4.5:1 on the scrim.
        LinearLayout kickers = new LinearLayout(a);
        kickers.setOrientation(LinearLayout.HORIZONTAL);
        TextView left = label(a, leftKicker, PremiumUi.PITCH_TEXT);
        kickers.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        if (rightKicker != null && !rightKicker.isEmpty()) {
            TextView right = label(a, rightKicker, PremiumUi.PITCH_MARK);
            right.setGravity(Gravity.END);
            kickers.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        }
        FrameLayout.LayoutParams kickersLp = new FrameLayout.LayoutParams(-1, -2);
        kickersLp.setMargins(PremiumUi.dp(a, TrequoTheme.PREMIUM_PAGE_PAD_DP), PremiumUi.dp(a, 26),
                PremiumUi.dp(a, TrequoTheme.PREMIUM_PAGE_PAD_DP), 0);
        frame.addView(kickers, kickersLp);
        TextView spacer = new TextView(a);
        content.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView heading = display(a, title, PremiumUi.PITCH_TEXT);
        if (heading instanceof FitDisplay) {
            // Every editorial hero heading carries the measured 46sp
            // display cap, reader band included: uncapped, FitDisplay
            // grew a short reader title toward its 150sp default,
            // past the cap the hero state is pinned to. Floor differs:
            // hero state 40sp, reader band the headline floor.
            int widthDp = a instanceof MainActivity
                    ? HeroState.windowWidthDp((MainActivity) a)
                    : Math.round(a.getResources().getDisplayMetrics().widthPixels
                            / a.getResources().getDisplayMetrics().density);
            float maxSp = heroHeadingMaxSp(widthDp,
                    a.getResources().getConfiguration().fontScale);
            ((FitDisplay) heading).setMaxDisplaySp(maxSp);
            // Floor never above the cap: at XL on a wide window the
            // 44sp floor exceeded the font-scale-shrunk cap and the
            // heading stayed oversized instead of fitting.
            ((FitDisplay) heading).setMinDisplaySp(heroState
                    ? Math.min(heroHeadingFloorSp(widthDp), maxSp)
                    : PremiumUi.HEADLINE_SP);
        }
        heading.setTag("page-title");
        TrequoA11y.heading(heading);
        // Balanced lines: a long title never ends on a lone orphan word.
        heading.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        if (titleLines > 1 && heading instanceof FitDisplay) {
            ((FitDisplay) heading).setWrapLines(titleLines);
            heading.setLineSpacing(0f, .92f);
        } else if (titleLines > 1) {
            heading.setSingleLine(false);
            heading.setMaxLines(titleLines);
            heading.setEllipsize(TextUtils.TruncateAt.END);
            heading.setLineSpacing(0f, .92f);
        } else {
            // The short one-line titles stay whole; anything longer than the width ends in an
            // ellipsis instead of being cut mid-letter.
            heading.setSingleLine(true);
            heading.setEllipsize(TextUtils.TruncateAt.END);
        }
        if (title != null && !title.isEmpty()) content.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        if (heroState) {
            // Display type over a photo keeps a soft ink shadow so
            // glyph edges stay legible where the ball/scene is
            // bright behind them (renders-1141 Learn).
            heading.setShadowLayer(14f, 0f, 3f, PremiumUi.SHADOW_INK_80);
        }
        if (subtitle != null && !subtitle.isEmpty()) {
            // Full-strength cream, not CREAM_90: the standfirst is
            // the hero's only supporting line and 90% alpha over a
            // photo scrim read as fading out (renders-1141 Learn).
            TextView line = italic(a, subtitle, 17, PremiumUi.CREAM);
            line.setShadowLayer(10f, 0f, 2f, PremiumUi.SHADOW_INK_80);
            // Two wrapped lines, never a mid-word cut (render check
            // 21 Dec: Learn subtitle truncated "...time an...").
            // Hero-state standfirst may carry the full lesson
            // title under a shortened display headline (Learn,
            // critique fix 6): three lines before ellipsis, the
            // block grows up into the photo, dock geometry fixed.
            line.setMaxLines(heroState ? 3 : 2);
            line.setEllipsize(TextUtils.TruncateAt.END);
            line.setTag("editorial-subtitle");
            line.setPadding(PremiumUi.dp(a, 2), PremiumUi.dp(a, 2), 0, 0);
            content.addView(line, new LinearLayout.LayoutParams(-1, -2));
        }
        if (heroState) {
            // Foreground ground mound BEHIND the type (lane D,
            // renders-1141 Learn): added after content, the 112dp
            // occluder with the 24dp cloud feather covered the
            // standfirst (bottom pad 18dp on Learn) and faded the
            // title's last line ("Tactical System" dissolving,
            // standfirst illegible) -- a gradient wash over type,
            // not foreground occlusion. Behind content it still
            // melts the hero foot into the page ground and gives
            // the type a dark plate, while every glyph stays at
            // full alpha. Feather 10dp (the Home settled value),
            // not the 24dp mask feather: a soft-but-defined edge.
            // Inside the mask; dock/CTA outside stay anchored.
            SettledOccluderView occluder = new SettledOccluderView(
                    a, PremiumUi.PHOTO_DEEP, 0.72f, 10);
            occluder.setTag("hero-settled-occluder");
            FrameLayout.LayoutParams op = new FrameLayout.LayoutParams(
                    -1, PremiumUi.dp(a, 112), Gravity.BOTTOM);
            frame.addView(occluder, op);
        }
        frame.addView(content, new FrameLayout.LayoutParams(-1, -1));
        frame.setMinimumHeight(PremiumUi.dp(a, heightDp));
        // Hero layers: photo bg shimmers and lags scroll (0.5), kickers
        // mid ride the page (1.0), headline/content fg lead (1.6).
        // Reduced motion / animator scale 0: settled, no drift/parallax.
        if (cropToHeight) { // reader/story band keeps settled bounds for handoff
            HeroState.startDrift(image);
            HeroState.bindParallax(frame, image, kickers, content);
        }
        // An empty title leaves the kickers pinned to the top; the lesson's own opener carries the heading below.
        if (title == null || title.isEmpty()) content.setGravity(Gravity.TOP);
        return frame;
    }

    /**
     * The one editorial photograph: sampled decode to the box it
     * fills (PhotoPanel.setSampledPhoto, never a full-size
     * setImageResource), then the violet-to-gold duotone so a raw
     * green/lime photograph lands in the locked palette under the
     * existing scrims. Decorative only: hidden from TalkBack, the
     * heading/kickers laid over it (or the card text beside a
     * thumbnail) carry the meaning, so no extra spoken stop and
     * no unlabelled image node at any width or font scale.
     */
    private static ImageView gradedPhoto(Context context, int photo,
                                         int targetW, int targetH) {
        ImageView image = new ImageView(context);
        // The one shared grade (PhotoPanel.gradedPhoto: CENTER_CROP,
        // sampled decode, shared duotone filter, "photo-duotone"
        // tag) -- this wrapper only adds the editorial decorative
        // accessibility call, so hero/thumb behaviour is identical
        // to every other graded photo surface.
        PhotoPanel.gradedPhoto(image, photo, targetW, targetH);
        image.setContentDescription(null);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    /** Thumbnail decode target in px for a dp box: 3x the box (the
     *  PhotoDecode band discipline, ~1080px for a full-width card),
     *  capped at the band box so a wide caller never decodes a
     *  hero-size bitmap into a card slot. Pure; pinned by test. */
    static int thumbDecodePx(int dp, int capPx) {
        return Math.max(1, Math.min(Math.max(1, capPx),
                Math.max(1, dp) * 3));
    }

    /** Rounded photo thumbnail used inside cards and rails. The
     *  dp box now sizes the sampled decode (it was ignored, and
     *  the photo decoded full-size and raw); layout stays the
     *  caller's, so card geometry at 320dp/XL does not move. */
    static ImageView thumb(Context context, int photo, int widthDp, int heightDp) {
        ImageView view = gradedPhoto(context, photo,
                thumbDecodePx(widthDp, PhotoDecode.BAND_W),
                thumbDecodePx(heightDp, PhotoDecode.BAND_H));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(TrequoTheme.SURFACE_DEEP);
        shape.setStroke(Math.max(1, PremiumUi.dp(context, 1)), TrequoTheme.BORDER);
        shape.setCornerRadius(PremiumUi.dp(context, RADIUS_SOFT));
        view.setBackground(shape);
        view.setClipToOutline(true);
        return view;
    }

    /** Progress ring with the count in the middle; used for the streak and mastery tallies. */
    static FrameLayout ring(Context context, int value, int max, String centerTop, String centerBottom, int ringColor) {
        FrameLayout frame = new FrameLayout(context);
        RingView arc = new RingView(context, Math.max(1, max), Math.max(0, value), ringColor);
        frame.addView(arc, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setGravity(Gravity.CENTER);
        TextView top = text(context, centerTop, TrequoTheme.PREMIUM_TITLE_SP, CREAM);
        top.setTypeface(display(context));
        top.setGravity(Gravity.CENTER);
        labels.addView(top);
        if (centerBottom != null && !centerBottom.isEmpty()) {
            TextView bottom = text(context, centerBottom, 10, CREAM_MUTED);
            bottom.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            bottom.setGravity(Gravity.CENTER);
            labels.addView(bottom);
        }
        frame.addView(labels, new FrameLayout.LayoutParams(-1, -1));
        // One spoken stop for the whole ring: "3 of 5", not four.
        arc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        String spoken = centerTop + (centerBottom == null || centerBottom.isEmpty() ? "" : " " + centerBottom);
        frame.setContentDescription(spoken.trim());
        if (android.os.Build.VERSION.SDK_INT >= 28) frame.setScreenReaderFocusable(true);
        return frame;
    }

    /** The number + caption cell: a bare content cell from the one card builder — no card chrome. */
    static LinearLayout statCard(Context context, String value, String caption) {
        LinearLayout cell = TrequoUi.card(context, TrequoUi.CardSize.STAT);
        TextView number = text(context, value, TrequoTheme.PREMIUM_NUMERAL_SP, CREAM);
        number.setTypeface(display(context));
        cell.addView(number);
        TextView label = label(context, caption, CREAM_MUTED);
        label.setPadding(0, PremiumUi.dp(context, 4), 0, 0);
        cell.addView(label);
        number.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.setContentDescription((value + " " + caption).trim());
        if (android.os.Build.VERSION.SDK_INT >= 28) cell.setScreenReaderFocusable(true);
        return cell;
    }

    /** Five-segment lesson step bar: completed cream, current gold, upcoming faint. */
    static LinearLayout stepBar(Context context, int active, int total) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setTag("editorial-step-bar");
        for (int i = 0; i < total; i++) {
            View segment = new View(context);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(PremiumUi.dp(context, 2));
            shape.setColor(i < active ? CREAM : i == active ? GOLD : GLASS_BORDER);
            segment.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, PremiumUi.dp(context, 4), 1);
            if (i > 0) params.leftMargin = PremiumUi.dp(context, 6);
            segment.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(segment, params);
        }
        row.setContentDescription("Step " + (active + 1) + " of " + total);
        if (android.os.Build.VERSION.SDK_INT >= 28) row.setScreenReaderFocusable(true);
        return row;
    }

    /** Horizontal rail of cards with a 20dp window so the next card peeks in. */
    static HorizontalScrollView rail(Context context) {
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        // Not a focus stop (redfix86): unlabelled rail, cards are
        // the stops; a fitting rail is not scrollable and would
        // fail the TalkBack walk as unlabelled focusable.
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, PremiumUi.dp(context, 20), 0);
        return scroll;
    }

    static View hairline(Context context) {
        View rule = new View(context);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rule.setContentDescription(null);
        return rule;
    }

    static TextView chevron(Context context) {
        TextView view = text(context, "\u2192", 22, GOLD);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    /** One step in the editorial path: a small caps label over a serif line. A bare content cell from the one card builder — no card chrome. */
    static LinearLayout tile(Context context, String kicker, String title, String detail) {
        LinearLayout box = TrequoUi.card(context, TrequoUi.CardSize.TILE);
        box.addView(label(context, kicker, PremiumUi.MUTED));
        TextView heading = text(context, title, TrequoTheme.PREMIUM_TITLE_SP, CREAM);
        heading.setTypeface(display(context));
        TrequoA11y.heading(heading);
        heading.setPadding(0, PremiumUi.dp(context, SPACE1), 0, PremiumUi.dp(context, 4));
        box.addView(heading);
        if (detail != null && !detail.isEmpty()) {
            TextView note = body(context, detail, 13, TrequoTheme.TEXT_SECONDARY);
            box.addView(note);
        }
        return box;
    }

    /** Raise a control's min height to the premium 56dp touch floor. */
    static void touchTarget(Context context, View view) {
        view.setMinimumHeight(PremiumUi.dp(context, PremiumUi.TOUCH_DP));
    }

    /**
     * Pulls a child out to the screen edges: side margins cancel the
     * body's actual horizontal padding (the old fixed -16dp against a
     * 20dp pad left 4dp gutters each side, hero 97.9%W vs Qatar
     * 100%VP). Top margin stays -SPACE2: mid-page heroes (home second
     * cover, reader) keep their flow position; first-viewport heroes
     * cancel the body top pad at the call site.
     */
    static void addBleed(Activity a, LinearLayout body, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(-body.getPaddingLeft(), -PremiumUi.dp(a, SPACE2),
                -body.getPaddingRight(), 0);
        body.addView(child, params);
    }

    static void addSpaced(Activity a, LinearLayout body, View child, int topDp, int bottomDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(a, topDp), 0, PremiumUi.dp(a, bottomDp));
        body.addView(child, params);
    }

    /**
     * A small pitch diagram for the "Heutige Einheit" card: half-space lanes, a cross and two
     * arrows. Decorative only, and it describes no real team shape.
     */
    static final class TacticalGlyph extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TacticalGlyph(Context context, android.util.AttributeSet attrs) {
            this(context);
        }

        TacticalGlyph(Context context) {
            super(context);
            paint.setStyle(Paint.Style.STROKE);
            setContentDescription(null);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private final RectF drawScratch_pitch = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float pad = PremiumUi.dp(getContext(), SPACE1);
            float stroke = Math.max(1f, w * 0.012f);
            paint.setStrokeWidth(stroke);
            paint.setColor(PremiumUi.CREAM_33);
            RectF pitch = drawScratch_pitch; pitch.set(pad, pad, w - pad, h - pad);
            float r = PremiumUi.dp(getContext(), 6);
            canvas.drawRoundRect(pitch, r, r, paint);
            float mid = pitch.centerX();
            canvas.drawLine(mid, pitch.top, mid, pitch.bottom, paint);
            paint.setColor(PremiumUi.CREAM_36);
            canvas.drawCircle(mid, pitch.centerY(), Math.min(w, h) * 0.13f, paint);
            paint.setColor(PremiumUi.CREAM_85);
            float dot = Math.max(1.6f, w * 0.026f);
            canvas.drawCircle(pitch.left + w * 0.2f, pitch.centerY(), dot, fill(paint));
            canvas.drawCircle(mid, pitch.centerY(), dot, fill(paint));
            canvas.drawCircle(pitch.right - w * 0.2f, pitch.centerY(), dot, fill(paint));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke * 1.4f);
            paint.setColor(GOLD);
            canvas.drawLine(pitch.left + w * 0.2f, pitch.centerY(), mid, pitch.centerY(), paint);
            canvas.drawLine(mid, pitch.centerY(), pitch.right - w * 0.24f, pitch.top + h * 0.18f, paint);
            paint.setStyle(Paint.Style.STROKE);
        }

        private Paint fill(Paint source) {
            Paint copy = new Paint(source);
            copy.setStyle(Paint.Style.FILL);
            return copy;
        }
    }

    static void ellipsize(TextView view) {
        view.setEllipsize(TextUtils.TruncateAt.END);
    }

    static final class RingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final int max;
        private final int value;
        private final int color;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        RingView(Context c) { this(c, 1, 0, 0); }

        RingView(Context context, int max, int value, int color) {
            super(context);
            this.max = max;
            this.value = value;
            this.color = color;
            // Decorative arc: the owning layout carries the spoken count (e.g. the Learn/Home ring
            // descriptions), so TalkBack must not stop on the arc itself.
            setContentDescription(null);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float stroke = Math.max(PremiumUi.dp(getContext(), 3), getHeight() * 0.055f);
            paint.setStrokeWidth(stroke);
            float inset = stroke / 2f + 1;
            bounds.set(inset, inset, getWidth() - inset, getHeight() - inset);
            paint.setColor(TrequoTheme.BORDER);
            canvas.drawArc(bounds, 0, 360, false, paint);
            paint.setColor(color);
            float sweep = 360f * Math.min(1f, value / (float) max);
            canvas.drawArc(bounds, -90, sweep, false, paint);
        }
    }
}
