package com.pitchcraft.coach;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Re-skins an already built page for the paper world (Profile and Settings, the only light screens).
 * The shared builders ({@link TrequoUi}, {@link TrequoTheme}) are dark-theme constants, so instead of forking
 * every builder this walks the finished view tree once: light text becomes ink, dark fills become paper cards
 * with a hairline, a card nested in a card loses its own box, and accent fills keep their colour.
 * Canvas-drawn views are not touched here; callers put those on an ink slab with {@link #slab}.
 */
final class PaperSkin {
    private PaperSkin() {
    }

    private static final TrequoWorld W = TrequoWorld.PROFILE;

    static void apply(View root) {
        walk(root, false);
    }

    private static double lum(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }

    private static boolean isDarkSurface(int c) {
        return Color.alpha(c) > 0 && lum(c) < 0.32;
    }

    /** Tag for a view (and its subtree) that is already designed for paper or sits on an ink slab. */
    static final String KEEP = "paper-keep";

    private static void walk(View v, boolean insideCard) {
        if (KEEP.equals(v.getTag())) return;
        boolean card = false;
        Drawable bg = v.getBackground();
        if (bg instanceof GradientDrawable && !(v instanceof ViewGroup) && thin(v)) {
            GradientDrawable rule = new GradientDrawable();
            rule.setColor(W.hairline());
            v.setBackground(rule); // coloured rules become hairlines
        } else if (bg instanceof GradientDrawable && !(v instanceof TextView && ((TextView) v).isClickable() && isAccentFill((GradientDrawable) bg))) {
            GradientDrawable g = (GradientDrawable) bg;
            android.content.res.ColorStateList cl = g.getColor();
            int fill = cl == null ? 0 : cl.getDefaultColor();
            if (cl != null && isDarkSurface(fill)) {
                card = true;
                if (insideCard) {
                    v.setBackground(null); // flat inside a card: no box in a box
                } else {
                    GradientDrawable p = new GradientDrawable();
                    p.setColor(lighten(W.bg));
                    p.setCornerRadius(g.getCornerRadius());
                    p.setStroke(Math.max(1, Math.round(v.getResources().getDisplayMetrics().density)), W.controlRim());
                    v.setBackground(p);
                }
            }
        } else if (bg instanceof ColorDrawable && isDarkSurface(((ColorDrawable) bg).getColor())) {
            v.setBackgroundColor(W.bg);
        } else if (bg instanceof ColorDrawable && !(v instanceof ViewGroup) && thin(v)) {
            v.setBackgroundColor(W.hairline()); // coloured rules become hairlines
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int c = t.getCurrentTextColor();
            Drawable tb = t.getBackground();
            boolean onAccentFill = tb instanceof GradientDrawable && isAccentFill((GradientDrawable) tb);
            boolean onOtherFill = tb != null && !(tb instanceof GradientDrawable) && !(tb instanceof ColorDrawable);
            if (onOtherFill && lum(c) > 0.35) {
                // Secondary action (dark pill with light text): an outlined ink pill, so the gold pill stays the one primary.
                GradientDrawable outline = new GradientDrawable();
                outline.setColor(Color.TRANSPARENT);
                float d = v.getResources().getDisplayMetrics().density;
                outline.setCornerRadius(40 * d);
                outline.setStroke(Math.max(1, Math.round(1.5f * d)), W.fg);
                t.setBackground(outline);
                t.setTextColor(W.fg);
            } else if (!onAccentFill) {
                double l = lum(c);
                if (c == TrequoTheme.accent()) t.setTextColor(W.fg); // secondary actions are ink on paper
                else if (l > 0.78) t.setTextColor(W.fg);
                else if (l > 0.35 && Color.alpha(c) > 0) t.setTextColor(W.muted());
            }
            quietKicker(t);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), insideCard || card);
        }
    }

    private static boolean thin(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        float d = v.getResources().getDisplayMetrics().density;
        return lp != null && lp.height > 0 && lp.height <= Math.round(3 * d);
    }

    /** Long tracked mono caps read as a catalogue: sentence-case sans instead. Short labels keep their kicker voice. */
    private static void quietKicker(TextView t) {
        CharSequence text = t.getText();
        if (text == null || text.length() < 20 || t.getLetterSpacing() < 0.05f) return;
        t.setAllCaps(false);
        t.setLetterSpacing(0f);
        t.setTypeface(TrequoType.sansMedium(t.getContext()));
        // Display-only: the stored string stays as written, so lookups and accessibility text do not change.
        t.setTransformationMethod(new android.text.method.TransformationMethod() {
            @Override public CharSequence getTransformation(CharSequence source, View view) {
                String lower = source.toString().toLowerCase(java.util.Locale.ROOT);
                return lower.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
            }
            @Override public void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction, android.graphics.Rect previouslyFocusedRect) {
            }
        });
    }

    /** A bright, saturated fill (the gold primary pill, accent chips) keeps its colour and its label. */
    private static boolean isAccentFill(GradientDrawable g) {
        android.content.res.ColorStateList cl = g.getColor();
        if (cl == null) return false;
        int c = cl.getDefaultColor();
        return lum(c) > 0.45 && Color.alpha(c) > 200;
    }

    private static int lighten(int c) {
        return Color.rgb(Math.min(255, Color.red(c) + 9), Math.min(255, Color.green(c) + 9), Math.min(255, Color.blue(c) + 9));
    }

    /** Wraps a canvas-drawn view in an ink slab so its light-on-dark drawing stays legible on paper. */
    static View slab(android.content.Context c, View inner) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        GradientDrawable d = new GradientDrawable();
        d.setColor(lighten(W.bg)); // dark world: slab is violet, not lavender paper
        d.setCornerRadius(24 * c.getResources().getDisplayMetrics().density);
        f.setBackground(d);
        f.setTag(KEEP);
        int pad = Math.round(8 * c.getResources().getDisplayMetrics().density);
        f.setPadding(pad, pad, pad, pad);
        f.addView(inner, new android.widget.FrameLayout.LayoutParams(-1, -2));
        return f;
    }
}
