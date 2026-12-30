package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared component builders that read {@link TrequoTheme} tokens (Nov 26 2026, Instinct). */
final class TrequoUi {
    private TrequoUi() {
    }

    static TextView text(Context c, String value, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(bold ? TrequoType.sansMedium(c) : TrequoType.sans(c)); // Hanken 500/400, never Roboto bold
        return t;
    }

    /** Full-bleed plate width floor (display width): inert under an EXACTLY
     *  window, stops AT_MOST shrink-wrap into a narrow column (dlg-board-320xl). */
    static int fullBleedMinWidthPx(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }

    /**
     * Adds interaction states to a background (spec 04): pressed and focused show a ripple, disabled shows the
     * same shape dimmed. Falls back to the plain drawable if it cannot be copied. Instinct, 2026-11-26; not compiled or run.
     */
    /** View tag key: marks a secondary action button so a colour world can restyle it (see MockUi.reskin). */
    static final int TAG_SECONDARY_ACTION = 0x7f0b7c02;
    /** View tag key: marks a primary action button (see MockUi.reskin). */
    static final int TAG_PRIMARY_ACTION = 0x7f0b7c03;
    /** View tag key: marks a destructive action button (never reskinned to accent). */
    static final int TAG_DESTRUCTIVE_ACTION = 0x7f0b7c04;

    static android.graphics.drawable.Drawable withStates(android.graphics.drawable.Drawable base) {
        return TrequoButtons.wrapStates(
                android.content.res.Resources.getSystem().getDisplayMetrics().density, base);
    }

    /** Context-aware states: rim widths in real dp (prefer this overload). */
    static android.graphics.drawable.Drawable withStates(Context c,
                                                         android.graphics.drawable.Drawable base) {
        return TrequoButtons.wrapStates(c, base);
    }

    static GradientDrawable fill(Context c, int color, int radiusStep, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(TrequoTheme.radius(c, radiusStep));
        if (strokeDp > 0) d.setStroke(Math.round(strokeDp * c.getResources().getDisplayMetrics().density), strokeColor);
        return d;
    }

    /**
     * Size variants of the one solid-card builder ({@link #card}). Every solid card in the
     * app is one of these: the builder is the single place that decides card padding,
     * radius, margins and parent-adding, so the three former builders
     * ({@link #card}, ReviewUi.card, ReviewUi.compactCard) and the two content cells
     * (EditorialUi.statCard, EditorialUi.tile) can no longer drift apart.
     *
     * <p>Geometry is preserved per variant except for the 1&nbsp;dp snaps noted below, where
     * the old padding was off the spacing scale (UX-1, Dec 2026): the scale steps are
     * 4/8/12/16/24/32/40/48&nbsp;dp ({@link TrequoTheme#space}), so a 15&nbsp;dp pad becomes
     * 16 and 13/9&nbsp;dp become 12/8. Radius is 20&nbsp;dp (step 4) in every variant —
     * ReviewUi's snapped 18&nbsp;dp and 20&nbsp;dp both land there.
     */
    enum CardSize {
        /** TrequoUi.card geometry: 16dp padding all round, 20dp radius, no margins; the caller adds it. */
        STANDARD,
        /** ReviewUi.card geometry: 16/12dp padding (was 15/12 — 1dp snap), 20dp radius, 8dp vertical margins. */
        REVIEW,
        /** ReviewUi.compactCard geometry: 12/8dp padding (was 13/9 — 1dp snaps), 20dp radius, 4dp vertical margins. */
        COMPACT,
        /** EditorialUi.statCard geometry: a content cell — no background, no padding, no margins. */
        STAT,
        /** EditorialUi.tile geometry: a content cell — no background, no padding, no margins. */
        TILE,
        /** One-piece detail section: hairline on the page ground, no
         *  fill or radius (Settings detail pages, 27 Dec 2026). */
        SECTION
    }

    static LinearLayout card(Context c) {
        return card(c, CardSize.STANDARD, 0, null);
    }

    /** One solid card, sized by variant; {@code accent} 0 means the default border token. */
    static LinearLayout card(Context c, CardSize size) {
        return card(c, size, 0, null);
    }

    /** One solid card with an accent border (0 = {@link TrequoTheme#BORDER}). */
    static LinearLayout card(Context c, CardSize size, int accent) {
        return card(c, size, accent, null);
    }

    /**
     * One solid card, optionally appended to {@code parent} with the variant's vertical
     * margins — the ReviewUi.card/compactCard parent-adding behaviour, now owned here.
     */
    static LinearLayout card(Context c, CardSize size, int accent, LinearLayout parent) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int border = accent == 0 ? TrequoTheme.BORDER : accent;
        switch (size) {
            case REVIEW: {
                int h = TrequoTheme.space(c, 4);
                int v = TrequoTheme.space(c, 3);
                box.setPadding(h, v, h, v);
                box.setBackground(fill(c, TrequoTheme.SURFACE, 4, border, 1));
                break;
            }
            case COMPACT: {
                int h = TrequoTheme.space(c, 3);
                int v = TrequoTheme.space(c, 2);
                box.setPadding(h, v, h, v);
                box.setBackground(fill(c, TrequoTheme.SURFACE, 4, border, 1));
                break;
            }
            case SECTION: {
                float den = c.getResources().getDisplayMetrics().density;
                View hairline = new View(c);
                hairline.setBackgroundColor(border);
                hairline.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                        -1, Math.max(1, Math.round(den)));
                hlp.bottomMargin = Math.round(16 * den);
                box.addView(hairline, hlp);
                box.setPadding(0, Math.round(4 * den), 0, Math.round(4 * den));
                break;
            }
            case STAT:
            case TILE:
                // Content cells, deliberately bare: EditorialUi.statCard/tile put their
                // number+caption / kicker+title+detail straight in, with no card chrome.
                break;
            case STANDARD:
            default: {
                int p = TrequoTheme.space(c, 4);
                box.setPadding(p, p, p, p);
                box.setBackground(fill(c, TrequoTheme.SURFACE, 4, border, 1));
                break;
            }
        }
        if (parent != null) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            int vm = size == CardSize.REVIEW ? TrequoTheme.space(c, 2)
                    : size == CardSize.COMPACT ? TrequoTheme.space(c, 1) : 0;
            p.setMargins(0, vm, 0, vm);
            parent.addView(box, p);
        }
        return box;
    }

    /**
     * The one action-button builder. Geometry, type, states and motion are
     * owned by {@link TrequoButtons} (owner, 22 Dec 2026: buttons were "old
     * and basic" — flat lavender secondary at primary height/weight, alpha-
     * only pressed, invisible focus, stock Material chrome on real Buttons):
     * primary is the 56dp gold editorial pill with arrow disc, secondary the
     * quiet 52dp ghost hairline pill, destructive the error-tint pill. One
     * bright moment per screen; secondary never competes.
     *
     * <p>The view itself is the caller's, so flows whose tests and screen
     * readers expect a real {@link android.widget.Button} keep one (stock
     * chrome stripped), and TextView flows keep a TextView. Callers that
     * add the view with explicit LayoutParams override the standard
     * margins, as before.
     */
    static <T extends TextView> T actionButton(T b, String label, boolean primary,
                                               int secondaryLabelColor, Runnable action) {
        return actionButton(b, label,
                primary ? TrequoButtons.Kind.PRIMARY : TrequoButtons.Kind.SECONDARY,
                secondaryLabelColor, action);
    }

    /** Action button by kind, including the destructive treatment. */
    static <T extends TextView> T actionButton(T b, String label, TrequoButtons.Kind kind,
                                               int secondaryLabelColor, Runnable action) {
        b.setText(label);
        if (kind == TrequoButtons.Kind.PRIMARY) {
            b.setTag(TAG_PRIMARY_ACTION, Boolean.TRUE);
            PremiumUi.decorateGoldAction(b);
        } else {
            b.setTag(kind == TrequoButtons.Kind.DESTRUCTIVE
                    ? TAG_DESTRUCTIVE_ACTION : TAG_SECONDARY_ACTION, Boolean.TRUE);
            TrequoButtons.styleAction(b, kind, PremiumUi.TIFO_GOLD, PremiumUi.TIFO_INK,
                    secondaryLabelColor, PremiumUi.CONTROL_RIM);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        int vm = TrequoTheme.space(b.getContext(), 1);
        params.setMargins(0, vm, 0, vm);
        b.setLayoutParams(params);
        b.setClickable(true);
        b.setFocusable(true);
        TrequoA11y.buttonRole(b);
        b.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(b);
        return b;
    }

    /** The primary action as a TextView: solid gold, on-accent label (see {@link #actionButton}). */
    static TextView primaryButton(Context c, String label, Runnable action) {
        return actionButton(new TextView(c), label, true, TrequoTheme.accent(), action);
    }

    /** Demote a surplus gold primary to the quiet pill in place
     *  (P1-01): UiGrammar keeps the first primary per screen across
     *  every kit, later ones lose the gold, never the destination. */
    static void demotePrimary(TextView b) {
        if (b == null) return;
        b.setTag(TAG_PRIMARY_ACTION, null);
        b.setTag(TAG_SECONDARY_ACTION, Boolean.TRUE);
        TrequoButtons.styleAction(b, TrequoButtons.Kind.SECONDARY,
                PremiumUi.TIFO_GOLD, PremiumUi.TIFO_INK,
                TrequoTheme.TEXT, PremiumUi.CONTROL_RIM);
        if (b.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp =
                    (LinearLayout.LayoutParams) b.getLayoutParams();
            if (lp.width == -1) {
                lp.width = -2;
                lp.gravity = Gravity.START;
                b.setLayoutParams(lp);
            }
        }
    }

    /** Secondary action as a TextView: quiet ghost pill (see {@link #actionButton}). */
    static TextView secondaryButton(Context c, String label, Runnable action) {
        TextView b = actionButton(new TextView(c), label, false, TrequoTheme.TEXT, action);
        if (label.startsWith("\u2190")) {
            // Back navigation is a plain text link, not a boxed button:
            // still a 48dp target with a pill-clipped ripple and press motion.
            b.setBackground(TrequoButtons.background(c, null, PremiumUi.TRANSPARENT, 0,
                    PremiumUi.CREAM, TrequoButtons.withAlpha(PremiumUi.WHITE, 0.14f)));
            b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            b.setTextColor(TrequoButtons.labelColors(
                    TrequoTheme.TEXT_MUTED,
                    TrequoButtons.withAlpha(TrequoTheme.TEXT_MUTED, 0.45f)));
            int minH = PremiumUi.dp(c, TrequoButtons.CHIP_H_DP);
            b.setMinHeight(minH);
            b.setMinimumHeight(minH);
            b.setPadding(PremiumUi.dp(c, 4), PremiumUi.dp(c, 8),
                    PremiumUi.dp(c, 16), PremiumUi.dp(c, 8));
            b.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        }
        return b;
    }

    /** Destructive action as a TextView: error-tint pill, never the accent. */
    static TextView destructiveButton(Context c, String label, Runnable action) {
        return actionButton(new TextView(c), label, TrequoButtons.Kind.DESTRUCTIVE,
                PremiumUi.ERROR_TEXT, action);
    }

    /**
     * Section heading: same text builder, flagged as a TalkBack heading so heading
     * navigation lands on it (lane 10). Use for section titles, not body copy.
     */
    static TextView headingText(Context c, String value, float sp, int color) {
        return TrequoA11y.heading(text(c, value, sp, color, true));
    }

    /** Spec 04 non-interactive states. Kinds: "loading", "error", "empty". Text comes from the caller, so no fake data.
     *  A retry action is optional and only shown for loading failures. Announced to screen readers as one block. */
    @android.annotation.SuppressLint("InlinedApi")
    static LinearLayout stateCard(Context c, String kind, String title, String detail, String retryLabel, Runnable retry) {
        boolean error = "error".equals(kind);
        // Quiet state (ui-redesign-d): square hairline cell on the page
        // ground, no glass card — one grammar with lesson/quiz/search.
        // Error keeps its tint + border so state is never colour-only
        // in the title either.
        LinearLayout box = card(c, CardSize.STANDARD);
        box.setBackground(fill(c, error ? TrequoTheme.ERROR_TINT : TrequoTheme.BG, 0,
                error ? TrequoTheme.ERROR : TrequoTheme.BORDER, 1));
        if ("loading".equals(kind)) {
            android.widget.ProgressBar bar = new android.widget.ProgressBar(c);
            bar.setIndeterminate(true);
            bar.setIndeterminateTintList(
                    android.content.res.ColorStateList.valueOf(PremiumUi.GOLD));
            // The card itself announces the loading state; the spinner adds nothing for TalkBack.
            bar.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            box.addView(bar);
        }
        TextView stateTitle = TrequoA11y.heading(text(c, title, 26f, error ? TrequoTheme.ERROR_TEXT : EditorialUi.CREAM, false));
        stateTitle.setTypeface(EditorialUi.display(c));
        stateTitle.setLineSpacing(0f, 1.08f);
        stateTitle.setIncludeFontPadding(true);
        stateTitle.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        box.addView(stateTitle);
        if (detail != null && !detail.isEmpty()) {
            TextView stateDetail = text(c, detail, 15, EditorialUi.CREAM_MUTED, false);
            stateDetail.setLineSpacing(0f, 1.25f);
            stateDetail.setIncludeFontPadding(true);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-1, -2);
            dp2.topMargin = TrequoTheme.space(c, 2);
            box.addView(stateDetail, dp2);
        }
        if (retry != null && retryLabel != null) {
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = TrequoTheme.space(c, 3);
            box.addView(primaryButton(c, retryLabel, retry), rp); // next step is primary
        }
        // One TalkBack stop for the whole state — unless it carries a retry button,
        // which must stay separately reachable, so then only the description is set.
        // State cards replace content after async work (loading -> error/empty),
        // so the card is a polite live region: the new state is spoken in place.
        TrequoA11y.liveRegion(box);
        String spoken = title + (detail == null || detail.isEmpty() ? "" : ". " + detail);
        if (retry == null) TrequoA11y.group(box, spoken); else box.setContentDescription(spoken);
        return box;
    }

    /** Text field background with a visible focus ring (spec 04). A state list, so it never replaces the caller's focus listener. */
    static android.graphics.drawable.Drawable fieldBackground(Context c, int fillColor, int borderColor) {
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, fill(c, fillColor, 3, TrequoTheme.accent(), 2));
        states.addState(new int[]{}, fill(c, fillColor, 3, borderColor, 1));
        return states;
    }
}
