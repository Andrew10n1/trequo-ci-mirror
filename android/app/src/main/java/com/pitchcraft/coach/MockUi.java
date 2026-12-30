package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Round-5 mockup kit: the few shapes every mockup screen is made of (graded photo, kicker, display
 * title, pill button, chip, glass card, avatar). Values read from the mockup stylesheet at
 * https://claude.ai/artifact/FScvUfiMqgrx93t8HN7B1q; colours come from {@link TrequoWorld}.
 * The owner-supplied photos are the mock_* drawables, owner-cleared 20 Dec 2026
 * (keep them, licence OK; see {@link PhotoLicence} and docs/photo-credits.md).
 */
/** Kit freeze (P1-08): no new chip/button/row factories here; new
 *  controls come from TrequoButtons + TrequoUi + PremiumShell.
 *  Budgets pinned by tools/check-code-gates.py. */
final class MockUi {
    private MockUi() {
    }

    /** Mono sentence-case label (20/20 type: no tracked uppercase). */
    static TextView kicker(Context c, String text, int color) {
        TextView t = new TextView(c);
        t.setText(PremiumUi.sentenceCase(text));
        t.setTextSize(PremiumUi.LABEL_SP);
        t.setTypeface(TrequoType.mono(c));
        t.setLetterSpacing(0f);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTag("trequo-kicker"); // UiGrammar caps per screen (P3-01)
        return t;
    }

    /** Display title: Hanken semibold, tight (Lane A redo
     *  2026-12-28, owner 2/20: Bodoni/serif display read as a
     *  magazine poster, not the dense sans app of the refs.
     *  Serif survives in the reader body and the TQ mark). */
    static TextView disp(Context c, String text, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTypeface(TrequoType.sansSemibold(c));
        t.setTextColor(color);
        t.setLetterSpacing(-0.015f);
        t.setFontFeatureSettings("lnum, tnum");
        t.setLineSpacing(0, 0.98f);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView sans(Context c, String text, float sp, int color, boolean semibold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(Math.max(sp, PremiumUi.LABEL_SP)); // 12sp floor, builder-enforced
        t.setTypeface(semibold ? TrequoType.sansSemibold(c) : TrequoType.sans(c));
        t.setTextColor(color);
        return t;
    }

    static TextView mono(Context c, String text, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(Math.max(sp, PremiumUi.LABEL_SP)); // 12sp floor, builder-enforced
        t.setTypeface(TrequoType.mono(c));
        t.setTextColor(color);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    static Drawable round(int color, float radiusDp, Context c) {
        return TrequoButtons.surface(c, color, 0, radiusDp);
    }

    /** V2 depth: translucent fills get a light-to-dark vertical gradient, so cards read as lifted glass. */
    static Drawable stroke(int fill, int strokeColor, float radiusDp, Context c) {
        return TrequoButtons.surface(c, fill, strokeColor, radiusDp);
    }

    /** V2 depth: an accent-tinted drop shadow (visible on device; the Robolectric renders do not draw shadows). */
    static void lift(View v, int tint, float dpv) {
        v.setElevation(PremiumUi.dp(v.getContext(), dpv));
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            v.setOutlineAmbientShadowColor(alpha(tint, 0.5f));
            v.setOutlineSpotShadowColor(tint);
        }
    }

    /** V2 depth: an edge vignette that darkens the rim of a stage so the pitch glows at the centre. */
    static View vignette(Context c, int edge) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientRadius(PremiumUi.dp(c, 330));
        g.setColors(new int[]{PremiumUi.TRANSPARENT, PremiumUi.TRANSPARENT, edge});
        g.setGradientCenter(0.5f, 0.5f);
        v.setBackground(g);
        v.setClickable(false);
        return v;
    }

    /** Press motion: the shared TrequoTheme feedback (scale + alpha dip). */
    static void press(View v) {
        TrequoTheme.pressFeedback(v);
    }

    /** The 36dp initials disc in the top right of every tab. */
    static TextView avatar(Context c, String initials, TrequoWorld w, Runnable onTap) {
        TextView t = new TextView(c);
        t.setText(initials);
        // The locked gold TQ mark, not plain mono initials: serif
        // gold on dark worlds, deep-violet ink on the light world.
        // Logo mark in dp: at fontScale 2.0 sp clipped the monogram.
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 15f);
        t.setTypeface(TrequoType.headlineUpright(c)); // TQ mark keeps serif
        t.setGravity(Gravity.CENTER);
        t.setTextColor(w.light ? PremiumUi.TIFO_INK : PremiumUi.PITCH_MARK);
        t.setBackground(TrequoButtons.background(c, null,
                w.light ? alpha(PremiumUi.TIFO_INK, 0.08f)
                        : alpha(PremiumUi.GROUND, 0.35f),
                w.light ? w.controlRim() : PremiumUi.PITCH_MARK,
                PremiumUi.CREAM, TrequoButtons.withAlpha(PremiumUi.WHITE, 0.16f)));
        t.setMinWidth(PremiumUi.dp(c, 48));
        t.setMinHeight(PremiumUi.dp(c, 48));
        t.setContentDescription(c.getString(R.string.shell_profile_cd));
        if (onTap != null) {
            TrequoA11y.buttonRole(t);
            t.setClickable(true);
            t.setFocusable(true);
            t.setOnClickListener(v -> onTap.run());
            press(t);
        }
        return t;
    }

    /**
     * Pill button, optionally with the circular play disc. One treatment
     * with the rest of the app (TrequoButtons): 56dp true pill, lit rim,
     * real pressed/focused/disabled states, Hanken semibold tracked label,
     * press motion. Colours stay the caller's world pair.
     */
    static View pill(Context c, String label, int bg, int fg, boolean play, Runnable onTap) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PremiumUi.dp(c, 24), 0, PremiumUi.dp(c, 24), 0);
        row.setBackground(TrequoButtons.background(c,
                new int[]{TrequoButtons.blend(bg, PremiumUi.WHITE, 0.14f),
                        TrequoButtons.blend(bg, PremiumUi.BLACK, 0.08f)},
                bg, TrequoButtons.withAlpha(TrequoButtons.blend(bg, PremiumUi.WHITE, 0.5f), 0.85f),
                PremiumUi.CREAM, TrequoButtons.withAlpha(fg, 0.18f)));
        row.setMinimumHeight(PremiumUi.dp(c, TrequoButtons.PRIMARY_H_DP));
        if (play) {
            TextView disc = new TextView(c);
            disc.setText("\u25B6");
            disc.setTextSize(PremiumUi.LABEL_SP);
            disc.setIncludeFontPadding(false);
            disc.setTypeface(TrequoType.sansSemibold(c));
            disc.setGravity(Gravity.CENTER);
            disc.setTextColor(fg);
            disc.setBackground(null); // DESIGN-GATE: plain mark, no disc
            disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(
                    PremiumUi.dp(c, 24), PremiumUi.dp(c, 24));
            dl.rightMargin = PremiumUi.dp(c, 12);
            row.addView(disc, dl);
        }
        TextView t = sans(c, label, TrequoButtons.PRIMARY_LABEL_SP, fg, true);
        t.setTypeface(TrequoType.sansSemibold(c));
        t.setLetterSpacing(TrequoButtons.LABEL_TRACKING);
        // Two lines before ellipsis: single-line truncated the primary
        // action at XL font ("Start session \u00b7 1\u2026", rd-xl-home).
        // Multiline layout also avoids the blank-glyph failure
        // documented in TrequoButtons.styleChip.
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setText(label);
        row.addView(t);
        row.setClickable(true);
        row.setFocusable(true);
        press(row);
        TrequoA11y.buttonRole(row);
        row.setContentDescription(label);
        if (onTap != null) row.setOnClickListener(v -> onTap.run());
        return row;
    }

    /**
     * Selectable chip pill: cream plate + ink label + check when filled,
     * ghost hairline otherwise. Sentence case Hanken (was mono uppercase),
     * 48dp target, selected state set for TalkBack. Callers that toggle
     * rebuild or re-style; the label text is shown as passed.
     */
    static TextView chip(Context c, String label, boolean fill, TrequoWorld w) {
        TextView t = new TextView(c);
        t.setText(label);
        TrequoButtons.styleChip(t, fill, PremiumUi.CREAM, PremiumUi.TIFO_INK,
                w.fg, w.controlRim());
        // Visual chip until a caller wires a tap: no extra TalkBack stop.
        t.setClickable(false);
        t.setFocusable(false);
        press(t);
        return t;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    // ---- photo -----------------------------------------------------------------------------

    private static final LruCache<Integer, Bitmap> CACHE = new LruCache<>(16);

    static Bitmap bitmap(Context c, int res) {
        Bitmap b = CACHE.get(res);
        if (b == null) {
            b = BitmapFactory.decodeResource(c.getResources(), res);
            if (b != null) CACHE.put(res, b);
        }
        return b;
    }

    /** Drawable id of a bundled mock_* photo by short name ("goal"), 0 when missing. */
    // Bundled mock_* photos are addressed by short name from screen data; a missing name
    // returns 0 and the view draws its ground colour. No other resource type is reflected.
    @android.annotation.SuppressLint("DiscouragedApi")
    static int photoRes(Context c, String name) {
        return c.getResources().getIdentifier("mock_" + name, "drawable", c.getPackageName());
    }

    /**
     * A cropped, rounded photo with an optional colour grade and a vertical scrim. Focus (0..1) pans the crop like
     * the mockups' object-position. Draws nothing but the colour ground when the photo is missing.
     */
    static final class Photo extends View {
        private final Bitmap bmp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grade = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final Matrix m = new Matrix();
        private float fx = 0.5f, fy = 0.5f, radius;
        private float[] radii;
        private int[] scrimColors;
        private float[] scrimPos;
        private int gradeColor;
        private float desat = 0f;
        private float lift = 1f;
        private final int ground;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Photo(Context c) { this(c, "", 0); }

        Photo(Context c, String name, int ground) {
            super(c);
            int res = photoRes(c, name);
            this.bmp = res == 0 ? null : bitmap(c, res);
            this.ground = ground;
        }

        Photo focus(float x, float y) { fx = x; fy = y; return this; }

        Photo radius(float dpv) { radius = PremiumUi.dp(getContext(), dpv); return this; }

        /** Per-corner radii in dp: top-left, top-right, bottom-right, bottom-left. */
        Photo radii(float tl, float tr, float br, float bl) {
            Context c = getContext();
            radii = new float[]{PremiumUi.dp(c, tl), PremiumUi.dp(c, tl), PremiumUi.dp(c, tr), PremiumUi.dp(c, tr), PremiumUi.dp(c, br), PremiumUi.dp(c, br), PremiumUi.dp(c, bl), PremiumUi.dp(c, bl)};
            return this;
        }

        /** Vertical scrim from top to bottom: colours at positions (0..1). */
        Photo scrim(int[] colors, float[] pos) {
            scrimColors = colors; scrimPos = pos;
            if (getHeight() > 0) updateScrimShader(getHeight());
            return this;
        }

        private void updateScrimShader(int h) {
            if (scrimColors != null) {
                scrim.setShader(new LinearGradient(0, 0, 0, h, scrimColors, scrimPos, Shader.TileMode.CLAMP));
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updateScrimShader(h);
        }

        private void updateGradeFilter() {
            if (desat > 0f || lift != 1f) {
                ColorMatrix cm = new ColorMatrix();
                cm.setSaturation(1f - desat);
                if (lift != 1f) {
                    ColorMatrix bright = new ColorMatrix(new float[]{
                            lift, 0, 0, 0, 0,
                            0, lift, 0, 0, 0,
                            0, 0, lift, 0, 0,
                            0, 0, 0, 1, 0});
                    cm.postConcat(bright);
                }
                paint.setColorFilter(new ColorMatrixColorFilter(cm));
            }
        }

        /** Colour grade: desaturate by `desat` (0..1) and wash with `color` (ARGB). */
        Photo grade(float desat, int color) {
            this.desat = desat;
            this.gradeColor = color;
            updateGradeFilter();
            return this;
        }

        /** Brightness lift (1 = none) so a dark existing photo reads as a scene under the zoned scrim. */
        Photo lift(float factor) { lift = factor; updateGradeFilter(); return this; }

        private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            RectF r = drawScratch_r; r.set(0, 0, w, h);
            clip.reset();
            if (radii != null) clip.addRoundRect(r, radii, Path.Direction.CW); else clip.addRoundRect(r, radius, radius, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawColor(ground);
            if (bmp != null) {
                float s = Math.max((float) w / bmp.getWidth(), (float) h / bmp.getHeight());
                m.setScale(s, s);
                m.postTranslate((w - bmp.getWidth() * s) * fx, (h - bmp.getHeight() * s) * fy);
                canvas.drawBitmap(bmp, m, paint);
                if (gradeColor != 0) {
                    grade.setColor(gradeColor);
                    canvas.drawRect(r, grade);
                }
            }
            if (scrimColors != null) {
                canvas.drawRect(r, scrim);
            }
            canvas.restore();
        }
    }

    static Photo photo(Context c, String name, TrequoWorld w) {
        return new Photo(c, name, w.bg);
    }

    static FrameLayout.LayoutParams fl(int w, int h) {
        return new FrameLayout.LayoutParams(w, h);
    }

    static FrameLayout.LayoutParams fl(int w, int h, int gravity) {
        return new FrameLayout.LayoutParams(w, h, gravity);
    }

    static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, PremiumUi.dp(c, heightDp)));
        return v;
    }

    static int alpha(int color, float a) {
        return (Math.round(255 * a) << 24) | (color & PremiumUi.RGB_MASK);
    }

    static Typeface unused() { return Typeface.DEFAULT; }

    /**
     * A folded section in a colour world. {@code build} adds its views to {@code body} as usual;
     * they are moved under a header row that opens and closes them. Returns the header row.
     */
    static View section(android.app.Activity a, LinearLayout body, TrequoWorld W, String title, String sub, boolean open, Runnable build) {
        int start = body.getChildCount();
        build.run();
        final LinearLayout inner = col(a);
        inner.setTag("coach-section-body");
        java.util.List<View> moved = new java.util.ArrayList<>();
        for (int i = start; i < body.getChildCount(); i++) moved.add(body.getChildAt(i));
        for (View v : moved) {
            body.removeView(v);
            inner.addView(v);
        }
        final LinearLayout row = row(a);
        row.setTag("coach-section");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 64));
        // 20/20 restraint: hairline row, not a stacked card. Flush
        // left, one bottom rule; gold/accent stays with the hero CTA.
        row.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 10));
        row.setBackground(null);
        LinearLayout texts = col(a);
        texts.addView(sans(a, title, 16f, W.fg, true));
        if (sub != null && !sub.isEmpty()) {
            texts.addView(sans(a, sub, 13f, alpha(W.fg, 0.6f), false), tp(a, 2));
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView caret = sans(a, open ? "\u2212" : "+", 22f, alpha(W.fg, 0.6f), false);
        caret.setGravity(Gravity.CENTER);
        row.addView(caret, lp(PremiumUi.dp(a, 32), -2));
        row.setClickable(true);
        row.setFocusable(true);
        TrequoA11y.buttonRole(row);
        row.setContentDescription(title + ". " + sub);
        row.setTag(R_TAG, new Object[]{inner, caret, W});
        press(row);
        row.setOnClickListener(v -> toggle(row));
        reskin(inner, W);
        // Views added later (a reply, a saved note) are restyled as soon as the content grows.
        final int[] seen = {countViews(inner)};
        inner.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            int n = countViews(inner);
            if (n != seen[0]) {
                seen[0] = n;
                reskin(inner, W);
            }
        });
        inner.setVisibility(open ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams rl = lp(-1, -2);
        rl.topMargin = 0;
        body.addView(row, rl);
        View rule = new View(a);
        rule.setTag("coach-section-rule");
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rule.setBackgroundColor(alpha(W.fg, 0.18f));
        body.addView(rule, lp(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        LinearLayout.LayoutParams il = lp(-1, -2);
        il.topMargin = PremiumUi.dp(a, 8);
        body.addView(inner, il);
        return row;
    }

    private static final int R_TAG = 0x7f0b7c01;

    private static LinearLayout.LayoutParams tp(Context c, int dp) {
        LinearLayout.LayoutParams l = lp(-1, -2);
        l.topMargin = PremiumUi.dp(c, dp);
        return l;
    }

    static void expand(View header) {
        Object[] o = (Object[]) header.getTag(R_TAG);
        if (o != null && ((View) o[0]).getVisibility() != View.VISIBLE) toggle(header);
    }

    private static void toggle(View header) {
        Object[] o = (Object[]) header.getTag(R_TAG);
        if (o == null) return;
        View inner = (View) o[0];
        boolean show = inner.getVisibility() != View.VISIBLE;
        if (show) reskin(inner, (TrequoWorld) o[2]);
        inner.setVisibility(show ? View.VISIBLE : View.GONE);
        ((TextView) o[1]).setText(show ? "\u2212" : "+");
    }


    /**
     * Recolours content built with the shared violet components into a colour world: surfaces become
     * quiet glass, shared text colours become the world's foreground, accent fills become the world's
     * accent. Colours it does not recognise (status, tactical) are left alone. Safe to repeat.
     */
    static void reskin(View v, TrequoWorld w) {
        reskin(v, w, false);
    }

    private static boolean isAccentFill(int c) {
        int rgb = c & PremiumUi.RGB_MASK;
        return Color.alpha(c) > 200 && (rgb == (TrequoTheme.accent() & PremiumUi.RGB_MASK) || rgb == (PremiumUi.GOLD & PremiumUi.RGB_MASK)
                || rgb == (PremiumUi.TIFO_GOLD & PremiumUi.RGB_MASK));
    }

    private static void reskin(View v, TrequoWorld w, boolean onAccent) {
        android.graphics.drawable.Drawable bg = v.getBackground();
        boolean accentHere = false;
        if (bg instanceof GradientDrawable) {
            GradientDrawable g = (GradientDrawable) bg;
            android.content.res.ColorStateList cl = g.getColor();
            int c = cl == null ? 0 : cl.getDefaultColor();
            if (cl != null && isAccentFill(c)) {
                g.setColor(w.accent);
                accentHere = true;
            } else if (g.getColors() != null || (cl != null && Color.alpha(c) > 0x40 && g.getShape() == GradientDrawable.RECTANGLE)) {
                float r = g.getCornerRadius();
                GradientDrawable n = new GradientDrawable();
                n.setColor(PremiumUi.WHITE_08);
                n.setCornerRadius(r > 0 ? r : PremiumUi.dp(v.getContext(), 16));
                n.setStroke(Math.max(1, PremiumUi.dp(v.getContext(), 1)), w.controlRim());
                v.setBackground(n);
            }
        } else if (bg instanceof android.graphics.drawable.ColorDrawable) {
            int c = ((android.graphics.drawable.ColorDrawable) bg).getColor();
            if (c == TrequoTheme.BORDER) v.setBackgroundColor(w.hairline());
            else if (isAccentFill(c)) { v.setBackgroundColor(w.accent); accentHere = true; }
            else if (c == TrequoTheme.SURFACE || c == TrequoTheme.SURFACE_RAISED || c == TrequoTheme.BG) v.setBackgroundColor(PremiumUi.TRANSPARENT);
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            android.graphics.drawable.Drawable end = t.getCompoundDrawables()[2];
            if (end instanceof PremiumUi.ArrowDisc
                    || Boolean.TRUE.equals(t.getTag(TrequoUi.TAG_PRIMARY_ACTION))) {
                // Primary action in this world: accent editorial pill (true
                // pill radius, lit tone shift, real states), ink label with
                // a legible disabled step. Was radius 100/28 flat fill.
                v.setBackground(TrequoButtons.primaryBackground(v.getContext(), w.accent));
                if (end instanceof PremiumUi.ArrowDisc) {
                    ((PremiumUi.ArrowDisc) end).recolor(w.onAccent, w.accent);
                }
                t.setTextColor(TrequoButtons.labelColors(w.onAccent,
                        TrequoButtons.withAlpha(w.onAccent, 0.45f)));
                return;
            }
            if (Boolean.TRUE.equals(t.getTag(TrequoUi.TAG_SECONDARY_ACTION))) {
                // Secondary: ghost hairline pill. Was a 16dp-radius
                // rectangle -- the "old basic button" the owner flagged.
                v.setBackground(TrequoButtons.secondaryBackground(v.getContext(), w.controlRim()));
                t.setTextColor(TrequoButtons.labelColors(w.fg,
                        TrequoButtons.withAlpha(w.fg, 0.40f)));
                return;
            }
            if (Boolean.TRUE.equals(t.getTag(TrequoUi.TAG_DESTRUCTIVE_ACTION))) {
                // Destructive keeps its error treatment in every world.
                return;
            }
        }
        boolean on = onAccent || accentHere;
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int c = t.getCurrentTextColor();
            if (on && c != 0 && Color.alpha(c) > 200 && (c == TrequoTheme.onAccent() || c == PremiumUi.INK_ON_GOLD || c == PremiumUi.TIFO_INK)) {
                t.setTextColor(w.onAccent);
            } else if (c == TrequoTheme.TEXT) t.setTextColor(w.fg);
            else if (c == TrequoTheme.TEXT_SECONDARY) t.setTextColor(alpha(w.fg, 0.75f));
            else if (c == TrequoTheme.TEXT_MUTED) t.setTextColor(w.muted());
            else if (isAccentFill(c)) t.setTextColor(w.accent);
            if (t.getHintTextColors() != null && t.getCurrentHintTextColor() == TrequoTheme.TEXT_MUTED) t.setHintTextColor(w.muted());
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) reskin(g.getChildAt(i), w, on);
        }
    }

    private static int countViews(View v) {
        int n = 1;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countViews(g.getChildAt(i));
        }
        return n;
    }
}
