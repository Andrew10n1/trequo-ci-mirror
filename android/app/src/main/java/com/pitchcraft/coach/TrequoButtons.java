package com.pitchcraft.coach;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/**
 * The one button system (owner, 22 Dec 2026: "still button are old and basic").
 *
 * <p>Before this class every builder invented its own control: the secondary
 * action was a flat lavender pill the same height and weight as the primary,
 * MockUi.reskin quietly turned it into a 16dp-radius rectangle, chips were
 * mono-uppercase plates at radii 24/28/10, the pro-tool toolbar action was a
 * small-radius raised rectangle, and pressed/focused/disabled were an alpha
 * copy plus a white ripple (invisible on gold, gold-on-gold focus rim).
 *
 * <p>Now there are exactly three action treatments and one chip treatment,
 * all on the CraftGate radius ladder (pill = 999 for anything tappable):
 * <ul>
 *   <li><b>Primary</b> — the screen's one bright moment: 56dp editorial pill,
 *       a lit top edge over a tone shift inside the gold (never a hue
 *       gradient), ink Hanken semibold label with slight tracking, and the
 *       trailing ink arrow disc. One per screen.</li>
 *   <li><b>Secondary</b> — quiet chrome: 52dp ghost pill, translucent fill,
 *       cream hairline rim, cream label. It never competes with primary.</li>
 *   <li><b>Destructive</b> — 52dp error-tint pill, error rim and label.</li>
 *   <li><b>Chip</b> — 48dp selectable pill: cream fill + ink label + check
 *       mark when selected, ghost hairline when not; {@code setSelected}
 *       carries the state to TalkBack.</li>
 * </ul>
 *
 * <p>Every treatment builds real pressed / focused / selected / disabled
 * drawables (fill and rim change, not just alpha), a pill-clipped ripple in
 * a colour that reads on the fill, and press motion comes from
 * {@link TrequoTheme#pressFeedback} (scale + rim, never stock ripple-only).
 * Stock Material Button chrome (all-caps, state-list animator elevation,
 * background tint, default min width) is stripped wherever a real
 * {@link android.widget.Button} is styled, so no screen can fall back to
 * the platform look. Labels, handlers and semantics stay the caller's.
 */
final class TrequoButtons {

    private TrequoButtons() {
    }

    enum Kind { PRIMARY, SECONDARY, DESTRUCTIVE }

    // Geometry: one ladder. Primary 56, secondary/destructive 52, chips and
    // every other tappable at least the 48dp touch floor.
    static final int PRIMARY_H_DP = 56;
    static final int SECONDARY_H_DP = 52;
    static final int CHIP_H_DP = 48;
    static final float PRIMARY_LABEL_SP = TrequoTheme.TEXT_CONTROL;
    static final float SECONDARY_LABEL_SP = TrequoTheme.TEXT_CONTROL;
    static final float CHIP_LABEL_SP = 14f;
    static final float LABEL_TRACKING = 0.02f;
    static final int ARROW_DISC_DP = 36;

    // Primary gold tone shift (top lit edge -> base -> foot). One hue, three
    // tones: material, not a gradient wash.
    static final int GOLD_TOP = PremiumUi.BUTTON_GOLD_TOP;
    static final int GOLD_BASE = PremiumUi.TIFO_GOLD;
    static final int GOLD_FOOT = PremiumUi.BUTTON_GOLD_FOOT;
    static final int GOLD_RIM = PremiumUi.BUTTON_GOLD_RIM;

    static int withAlpha(int color, float a) {
        int alpha = Math.max(0, Math.min(255, Math.round(255f * a)));
        return (alpha << 24) | (color & PremiumUi.RGB_MASK);
    }

    /** Shift {@code top} toward {@code bottom} by {@code a} (0..1), opaque out.
     *  Callers pass small fractions for a slight lighten/darken (e.g. a cream
     *  chip 10% toward white at the top, 5% toward black at the foot); the
     *  previous weighting inverted that, rendering selected chips as a
     *  white-to-black gradient with the ink label lost in the foot
     *  (CI #1095 rd-new-board pixel inspection). */
    static int blend(int top, int bottom, float a) {
        float t = Math.max(0f, Math.min(1f, a));
        int r = Math.round(Color.red(top) * (1f - t) + Color.red(bottom) * t);
        int g = Math.round(Color.green(top) * (1f - t) + Color.green(bottom) * t);
        int b = Math.round(Color.blue(top) * (1f - t) + Color.blue(bottom) * t);
        return PremiumUi.ALPHA_100 | (r << 16) | (g << 8) | b;
    }

    // ---- backgrounds -------------------------------------------------------

    /** The one surface factory (P1-08): kits build plates through
     *  here instead of hand-rolling GradientDrawables per builder. */
    static GradientDrawable surface(Context c, int fill, int rim, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        int a = Color.alpha(fill);
        if (a > 0 && a < 0xE0) {
            int top = Color.argb(Math.min(255, Math.round(a * 1.7f)),
                    Color.red(fill), Color.green(fill), Color.blue(fill));
            int bottom = Color.argb(Math.round(a * 0.55f),
                    Color.red(fill), Color.green(fill), Color.blue(fill));
            d.setColors(new int[]{top, bottom});
            d.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        } else {
            d.setColor(fill);
        }
        d.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (rim != 0) d.setStroke(Math.max(1, PremiumUi.dp(c, 1)), rim);
        return d;
    }

    /** DESIGN-GATE 2026-12-28: flat rectangular, radius 4, zero pills. */
    static final float ACTION_RADIUS_DP = 4f;

    private static GradientDrawable pill(Context c, int fill, int rim, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(PremiumUi.dp(c, ACTION_RADIUS_DP));
        if (strokeDp > 0 && rim != 0) {
            d.setStroke(Math.max(1, PremiumUi.dp(c, strokeDp)), rim);
        }
        return d;
    }

    /** Shared two-tone gradient surface: pills and glass cards build
     *  through here instead of hand-rolling their own drawable. */
    static Drawable gradientSurface(Context c, int top, int foot, int rim,
                                    int strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColors(new int[]{top, foot});
        d.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        d.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (strokeDp > 0 && rim != 0) {
            d.setStroke(Math.max(1, PremiumUi.dp(c, strokeDp)), rim);
        }
        return d;
    }

    private static Drawable pillGradient(Context c, int top, int foot, int rim, int strokeDp) {
        // Flat fill only: no gradient wash on actions (DESIGN-GATE).
        return pill(c, top, rim, strokeDp);
    }

    /**
     * Stateful pill background. {@code gradient} is {top, foot} or null for a
     * flat {@code fill}. Pressed deepens/lifts the fill and brightens the
     * rim, focused/selected get a 2dp rim in {@code focusRim}, disabled
     * drops to a faint plate. Ripple is clipped to the pill by a mask.
     */
    static Drawable background(Context c, int[] gradient, int fill, int rim,
                               int focusRim, int ripple) {
        boolean ghost = gradient == null && Color.alpha(fill) < 0x80;
        int pressedFill = ghost ? withAlpha(PremiumUi.WHITE, 0.16f)
                : blend(fill, PremiumUi.BLACK, 0.10f);
        int disabledFill = ghost ? withAlpha(PremiumUi.WHITE, 0.04f)
                : withAlpha(blend(fill, PremiumUi.GROUND, 0.45f), 0.55f);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},
                gradient != null
                        ? pillGradient(c, withAlpha(blend(gradient[0], PremiumUi.GROUND, 0.5f), 0.6f),
                                withAlpha(blend(gradient[1], PremiumUi.GROUND, 0.5f), 0.6f),
                                withAlpha(rim, 0.25f), 1)
                        : pill(c, disabledFill, withAlpha(rim, 0.30f), 1));
        states.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_focused},
                gradient != null
                        ? pillGradient(c, blend(gradient[0], PremiumUi.BLACK, 0.08f),
                                blend(gradient[1], PremiumUi.BLACK, 0.12f), focusRim, 2)
                        : pill(c, pressedFill, focusRim, 2));
        states.addState(new int[]{android.R.attr.state_pressed},
                gradient != null
                        ? pillGradient(c, blend(gradient[0], PremiumUi.BLACK, 0.08f),
                                blend(gradient[1], PremiumUi.BLACK, 0.12f),
                                withAlpha(rim, 0.9f), 1)
                        : pill(c, pressedFill, withAlpha(rim, 0.95f), 1));
        states.addState(new int[]{android.R.attr.state_focused},
                gradient != null ? pillGradient(c, gradient[0], gradient[1], focusRim, 2)
                        : pill(c, fill, focusRim, 2));
        states.addState(new int[]{android.R.attr.state_selected},
                gradient != null ? pillGradient(c, gradient[0], gradient[1], focusRim, 2)
                        : pill(c, fill, focusRim, 2));
        states.addState(new int[]{},
                gradient != null ? pillGradient(c, gradient[0], gradient[1], rim, 1)
                        : pill(c, fill, rim, 1));
        GradientDrawable mask = pill(c, PremiumUi.WHITE, 0, 0);
        return new RippleDrawable(ColorStateList.valueOf(ripple), states, mask);
    }

    /** Primary background in any world accent: tone shift derived from the accent. */
    static Drawable primaryBackground(Context c, int accent) {
        if (accent == PremiumUi.TIFO_GOLD) {
            return background(c, new int[]{GOLD_TOP, GOLD_FOOT}, GOLD_BASE,
                    withAlpha(GOLD_RIM, 0.85f), PremiumUi.CREAM,
                    withAlpha(PremiumUi.TIFO_INK, 0.18f));
        }
        return background(c,
                new int[]{blend(accent, PremiumUi.WHITE, 0.16f), blend(accent, PremiumUi.BLACK, 0.10f)},
                accent, withAlpha(blend(accent, PremiumUi.WHITE, 0.45f), 0.85f),
                PremiumUi.CREAM, withAlpha(PremiumUi.BLACK, 0.18f));
    }

    /** Secondary ghost background: translucent fill, hairline rim. */
    static Drawable secondaryBackground(Context c, int hairline) {
        return background(c, null, withAlpha(PremiumUi.WHITE, 0.07f), hairline,
                PremiumUi.CREAM, withAlpha(PremiumUi.WHITE, 0.16f));
    }

    /** Destructive background: error tint plate, error rim. */
    static Drawable destructiveBackground(Context c) {
        return background(c, null, PremiumUi.ERROR_TINT,
                withAlpha(PremiumUi.ERROR, 0.55f), PremiumUi.ERROR_TEXT,
                withAlpha(PremiumUi.ERROR, 0.22f));
    }

    /**
     * Legacy {@link TrequoUi#withStates} upgrade: same contract, but the
     * focused/selected rim is a real 2dp stroke (was 4px gold, invisible on
     * gold), pressed brightens the rim instead of only dimming alpha, and
     * the ripple is clipped to the shape.
     */
    static Drawable wrapStates(Context c, Drawable base) {
        return wrapStates(c.getResources().getDisplayMetrics().density, base);
    }

    static Drawable wrapStates(float density, Drawable base) {
        Drawable.ConstantState cs = base.getConstantState();
        if (cs == null) return base;
        Drawable enabled = cs.newDrawable().mutate();
        Drawable disabled = cs.newDrawable().mutate();
        disabled.setAlpha(90);
        Drawable pressed = cs.newDrawable().mutate();
        pressed.setAlpha(225);
        if (pressed instanceof GradientDrawable) {
            ((GradientDrawable) pressed).setStroke(Math.max(1, Math.round(density)),
                    withAlpha(PremiumUi.CREAM, 0.55f));
        }
        Drawable focused = cs.newDrawable().mutate();
        if (focused instanceof GradientDrawable) {
            ((GradientDrawable) focused).setStroke(Math.max(1, Math.round(2 * density)), PremiumUi.CREAM);
        }
        Drawable selected = cs.newDrawable().mutate();
        if (selected instanceof GradientDrawable) {
            ((GradientDrawable) selected).setStroke(Math.max(1, Math.round(2 * density)), PremiumUi.CREAM);
        }
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{android.R.attr.state_selected}, selected);
        states.addState(new int[]{}, enabled);
        Drawable mask = cs.newDrawable().mutate();
        if (mask instanceof GradientDrawable) {
            GradientDrawable m = (GradientDrawable) mask;
            m.setColor(PremiumUi.WHITE);
            m.setStroke(0, 0);
        } else {
            mask = null;
        }
        return new RippleDrawable(
                ColorStateList.valueOf(withAlpha(PremiumUi.WHITE, 0.16f)), states, mask);
    }

    // ---- label + stock stripping ------------------------------------------

    /** Label colours with a legible disabled step (never alpha-only). */
    static ColorStateList labelColors(int label, int disabledLabel) {
        return new ColorStateList(
                new int[][]{{-android.R.attr.state_enabled},
                        {android.R.attr.state_pressed}, {}},
                new int[]{disabledLabel, label, label});
    }

    /** Remove every trace of stock Material Button chrome. */
    static void stripStock(TextView b) {
        if (b instanceof android.widget.Button) {
            android.widget.Button button = (android.widget.Button) b;
            button.setAllCaps(false);
            button.setStateListAnimator(null);
            button.setBackgroundTintList(null);
            button.setElevation(0f);
            button.setMinimumWidth(0);
            button.setMinWidth(0);
        }
    }

    // ---- the three action treatments ---------------------------------------

    /**
     * Style {@code b} as an action of {@code kind}. Geometry, type,
     * background, arrow and states are owned here; label text, handler,
     * role and layout params stay with the caller.
     *
     * @param accent      primary fill (world accent or TIFO gold)
     * @param onAccent    primary label/disc ink
     * @param ghostLabel  secondary label colour
     * @param hairline    secondary rim colour
     */
    static void styleAction(TextView b, Kind kind, int accent, int onAccent,
                            int ghostLabel, int hairline) {
        Context c = b.getContext();
        stripStock(b);
        b.setGravity(Gravity.CENTER);
        b.setLetterSpacing(LABEL_TRACKING);
        // Three lines before ellipsis: long action labels (next-evidence
        // tasks) ellipsized at 1.3x fontScale with a two-line cap.
        b.setMaxLines(3);
        b.setEllipsize(TextUtils.TruncateAt.END);
        switch (kind) {
            case PRIMARY: {
                b.setTypeface(TrequoType.sansSemibold(c));
                b.setTextSize(TypedValue.COMPLEX_UNIT_SP, PRIMARY_LABEL_SP);
                b.setTextColor(labelColors(onAccent,
                        withAlpha(blend(onAccent, PremiumUi.GROUND, 0.35f), 0.75f)));
                b.setBackground(primaryBackground(c, accent));
                int h = PremiumUi.dp(c, PRIMARY_H_DP);
                b.setMinHeight(h);
                b.setMinimumHeight(h);
                b.setPadding(PremiumUi.dp(c, 24), PremiumUi.dp(c, 8), PremiumUi.dp(c, 10), PremiumUi.dp(c, 8));
                PremiumUi.ArrowDisc arrow = new PremiumUi.ArrowDisc(
                        c.getResources().getDisplayMetrics().density);
                arrow.recolor(onAccent, accent);
                b.setCompoundDrawablesWithIntrinsicBounds(null, null, arrow, null);
                b.setCompoundDrawablePadding(PremiumUi.dp(c, 12));
                arrow.attachNudge(b);
                break;
            }
            case DESTRUCTIVE: {
                b.setTypeface(TrequoType.sansSemibold(c));
                b.setTextSize(TypedValue.COMPLEX_UNIT_SP, SECONDARY_LABEL_SP);
                b.setTextColor(labelColors(PremiumUi.ERROR_TEXT,
                        withAlpha(PremiumUi.ERROR_TEXT, 0.45f)));
                b.setBackground(destructiveBackground(c));
                int h = PremiumUi.dp(c, SECONDARY_H_DP);
                b.setMinHeight(h);
                b.setMinimumHeight(h);
                b.setPadding(PremiumUi.dp(c, 24), PremiumUi.dp(c, 8), PremiumUi.dp(c, 24), PremiumUi.dp(c, 8));
                b.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
                break;
            }
            case SECONDARY:
            default: {
                b.setTypeface(TrequoType.sansMedium(c));
                b.setTextSize(TypedValue.COMPLEX_UNIT_SP, SECONDARY_LABEL_SP);
                b.setTextColor(labelColors(ghostLabel,
                        withAlpha(ghostLabel, 0.40f)));
                b.setBackground(secondaryBackground(c, hairline));
                int h = PremiumUi.dp(c, SECONDARY_H_DP);
                b.setMinHeight(h);
                b.setMinimumHeight(h);
                b.setPadding(PremiumUi.dp(c, 24), PremiumUi.dp(c, 8), PremiumUi.dp(c, 24), PremiumUi.dp(c, 8));
                b.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
                break;
            }
        }
        b.setClickable(true);
        b.setFocusable(true);
        TrequoA11y.buttonRole(b);
    }

    // ---- chips --------------------------------------------------------------

    /**
     * Style {@code chip} as a selectable pill. Selected is a cream plate
     * with ink label and a check mark; unselected is the ghost hairline.
     * {@code setSelected} is set here so TalkBack announces the state; the
     * spoken name (group, value) stays the caller's content description.
     */
    static void styleChip(TextView chip, boolean on, int selectedFill, int selectedInk,
                          int ghostLabel, int hairline) {
        Context c = chip.getContext();
        stripStock(chip);
        chip.setSelected(on);
        chip.setGravity(Gravity.CENTER);
        // Multiline layout + maxLines=1 + label re-set below is the
        // combination that renders chip glyphs (CI #1101 board chips
        // legible; setSingleLine(true) blanked every chip in CI #1103
        // rd-new-board, so do not flip this without a render check).
        chip.setSingleLine(false);
        chip.setMaxLines(1);
        chip.setEllipsize(null);
        chip.setLetterSpacing(0.01f);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, CHIP_LABEL_SP);
        chip.setTypeface(on ? TrequoType.sansSemibold(c) : TrequoType.sansMedium(c));
        int h = PremiumUi.dp(c, CHIP_H_DP);
        chip.setMinHeight(h);
        chip.setMinimumHeight(h);
        chip.setMinWidth(PremiumUi.dp(c, CHIP_H_DP));
        chip.setMinimumWidth(PremiumUi.dp(c, CHIP_H_DP));
        // DESIGN-GATE: zero chip-boxes. Text + underline when
        // selected (non-colour cue), quiet text otherwise.
        chip.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
        chip.setPadding(PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8), 0);
        if (on) {
            chip.setTextColor(ghostLabel); // world ink: cream fill would vanish on paper
            chip.setBackground(underline(c, PremiumUi.ACCENT_VIOLET));
        } else {
            chip.setTextColor(ghostLabel);
            chip.setBackground(null);
        }
        chip.setClickable(true);
        chip.setFocusable(true);
        TrequoA11y.checkableRole(chip, false, chip::isSelected);
        // Re-set the label after styling: chips rendered as blank pills
        // (check only, no glyphs) in CI #1097 rd-new-board while their
        // measured width included the text -- stale text layout after
        // typeface/size/ellipsize changes, same failure the dock-label
        // render pin documents. Re-setting invalidates the layout.
        CharSequence label = chip.getText();
        if (label != null && label.length() > 0) chip.setText(label);
        chip.setIncludeFontPadding(true);
    }

    /** Bottom underline for a selected text chip/tab. */
    static android.graphics.drawable.Drawable underline(Context c, int color) {
        android.graphics.drawable.ColorDrawable line =
                new android.graphics.drawable.ColorDrawable(color);
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{line});
        layers.setLayerHeight(0, Math.max(2, PremiumUi.dp(c, 2)));
        layers.setLayerGravity(0, Gravity.BOTTOM);
        layers.setLayerInset(0, PremiumUi.dp(c, 6), 0, PremiumUi.dp(c, 6), 0);
        return layers;
    }

    /** Small drawn check for the selected chip (never a text glyph). */
    static final class CheckMark extends Drawable {
        private final float d;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        CheckMark(float d, int color) {
            this.d = d;
            this.color = color;
        }

        @Override public int getIntrinsicWidth() { return Math.round(16 * d); }
        @Override public int getIntrinsicHeight() { return Math.round(16 * d); }

        @Override public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(2.2f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(cx - 6 * d, cy + 0.5f * d);
            path.lineTo(cx - 2 * d, cy + 4.5f * d);
            path.lineTo(cx + 6 * d, cy - 4.5f * d);
            canvas.drawPath(path, p);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Quiet trailing chevron for route pills (drawn, muted, never a glyph). */
    static final class Chevron extends Drawable {
        private final float d;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Chevron(float d, int color) {
            this.d = d;
            this.color = color;
        }

        @Override public int getIntrinsicWidth() { return Math.round(14 * d); }
        @Override public int getIntrinsicHeight() { return Math.round(14 * d); }

        @Override public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(2f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(cx - 3 * d, cy - 5 * d);
            path.lineTo(cx + 3 * d, cy);
            path.lineTo(cx - 3 * d, cy + 5 * d);
            canvas.drawPath(path, p);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
