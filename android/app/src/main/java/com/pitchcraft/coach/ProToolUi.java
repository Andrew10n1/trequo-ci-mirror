package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Small programmatic-View kit for the pro-tool screens (tactical board, Game Model studio, Coach K
 * entry points): dark glass plates, fine borders, monospaced numbers, 48 dp touch targets. Colours
 * come from {@link TrequoTheme} only, so a theme change reaches every screen that uses it.
 */
/** Kit freeze (P1-08): no new chip/button/row factories here; new
 *  controls come from TrequoButtons + TrequoUi + PremiumShell.
 *  Budgets pinned by tools/check-code-gates.py. */
final class ProToolUi {
    static final int TOUCH_DP = 48;
    private static TrequoWorld world = TrequoWorld.BOARD;

    /** Selects the colour world the next views are drawn in (set once per screen, on the UI thread). */
    static void use(TrequoWorld w) {
        world = w == null ? TrequoWorld.BOARD : w;
    }

    static TrequoWorld world() { return world; }
    static int bg() { return world.bg; }
    static int fg() { return world.fg; }
    static int accent() { return world.accent; }
    static int onAccent() { return world.onAccent; }
    static int muted() { return world.muted(); }
    static int secondary() { return blend(world.fg, world.bg, 0.78f); }
    static int hairline() { return world.hairline(); }
    /** Tappable rim at 3:1 (P2-02); hairline stays for rules. */
    static int controlRim() { return world.controlRim(); }
    static int surface() { return world.surface(); }
    static int raised() { return blend(world.fg, world.bg, 0.10f); }

    private static int blend(int top, int bottom, float a) {
        int r = Math.round(android.graphics.Color.red(top) * a + android.graphics.Color.red(bottom) * (1f - a));
        int g = Math.round(android.graphics.Color.green(top) * a + android.graphics.Color.green(bottom) * (1f - a));
        int b = Math.round(android.graphics.Color.blue(top) * a + android.graphics.Color.blue(bottom) * (1f - a));
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    private ProToolUi() {
    }

    static GradientDrawable plate(Context c, int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) d.setStroke(Math.max(1, PremiumUi.dp(c, 1)), stroke);
        return d;
    }

    /** Quiet chrome label: sentence-case, untracked, like PremiumUi captions
     *  -- callers author sentence case ("Create · Drill", "Your answer") and
     *  the old all-caps + tracking transform shouted over the plate content.
     *  Mixed-case labels pass through PremiumUi.sentenceCase untouched, so
     *  names keep their case; caller colour (muted/accent/semantic) is kept. */
    static TextView label(Context c, String text, int color) {
        TextView t = new TextView(c);
        t.setText(PremiumUi.sentenceCase(text));
        t.setTextColor(color);
        t.setTextSize(PremiumUi.LABEL_SP);
        t.setAllCaps(false);
        t.setLetterSpacing(0f);
        t.setTypeface(TrequoType.sansSemibold(c));
        return t;
    }

    static TextView text(Context c, String text, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setLineSpacing(PremiumUi.dp(c, 2), 1.05f);
        t.setTypeface(bold ? TrequoType.sansSemibold(c) : TrequoType.sans(c));
        return t;
    }

    /** Monospaced readout, for metres, minutes and counts. */
    static TextView mono(Context c, String text, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setTypeface(TrequoType.mono(c));
        return t;
    }

    /** Display headline in the italic serif of the design system. */
    static TextView display(Context c, String text, float sp, int color) {
        TextView t = text(c, text, sp, color, false);
        t.setTypeface(TrequoType.display(c));
        return t;
    }

    /**
     * Selectable chip pill, 48dp: cream plate + ink label + check when on,
     * ghost hairline when off (TrequoButtons). Selected state is set, so
     * TalkBack announces it; was a flat white/translucent plate, radius 24,
     * with no selected state at all.
     */
    static TextView chip(Context c, String text, boolean on, Runnable action) {
        TextView t = new TextView(c);
        t.setText(text);
        TrequoButtons.styleChip(t, on, PremiumUi.CREAM, PremiumUi.TIFO_INK,
                ProToolUi.secondary(), ProToolUi.controlRim());
        TrequoA11y.buttonRole(t);
        t.setContentDescription(text);
        if (action != null) t.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(t);
        return t;
    }

    /**
     * Quiet toolbar action: ghost hairline pill, 48dp. Was a small-radius
     * raised rectangle -- the stock toolbar button look.
     */
    static TextView action(Context c, String text, String description, Runnable action) {
        TextView t = new TextView(c);
        t.setText(text);
        TrequoButtons.styleAction(t, TrequoButtons.Kind.SECONDARY,
                PremiumUi.TIFO_GOLD, PremiumUi.TIFO_INK, ProToolUi.fg(), ProToolUi.controlRim());
        int h = PremiumUi.dp(c, TOUCH_DP);
        t.setMinHeight(h);
        t.setMinimumHeight(h);
        t.setMinWidth(h);
        t.setMinimumWidth(h);
        t.setPadding(PremiumUi.dp(c, 16), 0, PremiumUi.dp(c, 16), 0);
        t.setTextSize(TrequoButtons.CHIP_LABEL_SP);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(description == null ? text : description);
        if (action != null) t.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(t);
        return t;
    }

    /** Text-link back button (a real Button, 48dp, stock chrome stripped). */
    static android.widget.Button backButton(Context c, String label, Runnable action) {
        android.widget.Button b = new android.widget.Button(c);
        TrequoButtons.stripStock(b);
        b.setText(label);
        b.setTextColor(TrequoButtons.labelColors(muted(),
                TrequoButtons.withAlpha(muted(), 0.45f)));
        b.setTextSize(PremiumUi.CAPTION_SP);
        b.setTypeface(TrequoType.sansMedium(c));
        b.setLetterSpacing(TrequoButtons.LABEL_TRACKING);
        b.setBackground(TrequoButtons.background(c, null, PremiumUi.TRANSPARENT, 0,
                PremiumUi.CREAM, TrequoButtons.withAlpha(PremiumUi.WHITE, 0.14f)));
        b.setMinHeight(PremiumUi.dp(c, TOUCH_DP));
        b.setMinimumHeight(PremiumUi.dp(c, TOUCH_DP));
        b.setMinimumWidth(PremiumUi.dp(c, TOUCH_DP));
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, 16), 0);
        b.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(b);
        return b;
    }

    static void setEnabled(View v, boolean enabled) {
        // State drawables + label colours carry the disabled look; alpha is
        // only a final dim so the control never reads enabled-but-faded.
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.85f);
    }

    static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    static LinearLayout column(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        return r;
    }

    static HorizontalScrollView hscroll(Context c, View content) {
        HorizontalScrollView h = new HorizontalScrollView(c);
        h.setHorizontalScrollBarEnabled(false);
        // Not a TalkBack/keyboard stop (redfix86): the rail is
        // unlabelled and its chips are the stops. When the chips
        // fit the width the container is not scrollable, so the
        // focusWalk pure-scroll exemption does not apply and it
        // failed as unlabelled focusable (train86 modelstudio
        // HorizontalScrollView bounds=Rect(53, 259 - 1027, 385)).
        // Same rule as RoutePills and the shell pageScroll;
        // touch scroll and a11y scroll actions are unaffected.
        h.setFocusable(false);
        h.setFocusableInTouchMode(false);
        h.addView(content);
        return h;
    }

    static LinearLayout.LayoutParams lp(int w, int h, Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(PremiumUi.dp(c, l), PremiumUi.dp(c, t), PremiumUi.dp(c, r), PremiumUi.dp(c, b));
        return p;
    }

    /** A dark glass panel with a fine border. */
    static LinearLayout glass(Context c) {
        LinearLayout p = column(c);
        p.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 12), PremiumUi.dp(c, 16), PremiumUi.dp(c, 12));
        p.setBackground(plate(c, ProToolUi.surface(), ProToolUi.controlRim(), PremiumUi.RADIUS_DP));
        return p;
    }

    /** Fact or interpretation tag: facts in the success colour, readings in the info colour. */
    static TextView tag(Context c, String text, boolean fact) {
        TextView t = text(c, text, 12, fact ? TrequoTheme.SUCCESS : TrequoTheme.INFO, true);
        t.setPadding(PremiumUi.dp(c, 8), PremiumUi.dp(c, 2), PremiumUi.dp(c, 8), PremiumUi.dp(c, 2));
        int base = fact ? TrequoTheme.SUCCESS : TrequoTheme.INFO;
        t.setBackground(plate(c, (base & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_15, (base & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_40, 4));
        t.setMinHeight(PremiumUi.dp(c, 32));
        t.setGravity(Gravity.CENTER);
        return t;
    }

}
