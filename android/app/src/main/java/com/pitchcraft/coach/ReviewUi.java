package com.pitchcraft.coach;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Set;

/**
 * Small view helpers for the Decision Trainer and Match Review screens (Nov 25 2026, Instinct).
 * Own copy of the palette so MainActivity stays untouched. Colours match MainActivity.
 */
final class ReviewUi {
    static final int BACKGROUND = TrequoTheme.BG;
    static final int NAVY = TrequoTheme.TEXT;
    static final int INK = TrequoTheme.TEXT_SECONDARY;
    static final int MUTED = TrequoTheme.TEXT_MUTED;
    static final int LIME = TrequoTheme.TEAM_HOME;
    static final int GREEN = TrequoTheme.SUCCESS;
    static final int ORANGE = TrequoTheme.WARNING;
    static final int RED = TrequoTheme.ERROR;

    private ReviewUi() {}

    static TextView text(Activity a, String value, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(PremiumUi.dp(a, 2), 1.08f);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setPadding(0, PremiumUi.dp(a, 3), 0, PremiumUi.dp(a, 4));
        return t;
    }

    static LinearLayout column(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static GradientDrawable box(Activity a, int fill, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(PremiumUi.dp(a, TrequoTheme.snapRadiusDp(radius)));
        d.setStroke(PremiumUi.dp(a, 1), stroke);
        return d;
    }

    /**
     * A card appended to parent; children are added to the returned column.
     * Delegates to the one solid-card builder ({@link TrequoUi#card}): REVIEW geometry
     * (16/12dp padding — the old 15dp horizontal pad snapped 1dp onto the spacing scale,
     * UX-1 Dec 2026 — 20dp radius, 8dp vertical margins).
     */
    static LinearLayout card(Activity a, LinearLayout parent, int accent) {
        return TrequoUi.card(a, TrequoUi.CardSize.REVIEW, accent, parent);
    }

    /**
     * A real Button in the one action geometry ({@link TrequoUi#actionButton}, UX-4):
     * primary gold/on-accent, secondary surface/border with this surface's NAVY label.
     */
    static Button button(Activity a, String label, boolean primary, Runnable action) {
        return TrequoUi.actionButton(new Button(a), label, primary, NAVY, action);
    }

    /** Group tab: accent label and a 3 dp accent underline when on, muted label when off (the AnalyseHub strip). */
    static Button tab(Activity a, String label, boolean on, Runnable action) {
        Button b = button(a, label, false, action);
        b.setTextColor(on ? TrequoTheme.accent() : TrequoTheme.TEXT_MUTED);
        b.setBackground(underline(a, on));
        b.setSelected(on);
        b.setContentDescription(label + (on ? ", selected" : ""));
        return b;
    }

    private static android.graphics.drawable.Drawable underline(Activity a, boolean on) {
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(on ? TrequoTheme.accent() : Color.TRANSPARENT);
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{bar});
        d.setLayerGravity(0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
        d.setLayerHeight(0, PremiumUi.dp(a, 3));
        return d;
    }

    static EditText edit(Activity a, String hint, String value, int lines) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setTextSize(TrequoTheme.TEXT_BODY);
        e.setMinLines(lines);
        e.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        e.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 10), PremiumUi.dp(a, 12), PremiumUi.dp(a, 10));
        e.setMinHeight(PremiumUi.dp(a, 48));
        e.setBackground(box(a, TrequoTheme.FIELD_FILL, 14, TrequoTheme.FIELD_BORDER));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, PremiumUi.dp(a, 6), 0, PremiumUi.dp(a, 6));
        e.setLayoutParams(p);
        return e;
    }

    static View spacer(Activity a, int h) {
        View v = new View(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, h)));
        return v;
    }

    // ---- Compact layout helpers (Nov 25 2026, Instinct). Local to the two review screens; MainActivity untouched. ----

    /**
     * Tighter card: smaller margins and padding than card(). Delegates to the one
     * solid-card builder ({@link TrequoUi#card}): COMPACT geometry (12/8dp padding —
     * the old 13/9dp pads snapped 1dp each onto the spacing scale, UX-1 Dec 2026 —
     * 20dp radius, 4dp vertical margins).
     */
    static LinearLayout compactCard(Activity a, LinearLayout parent, int accent) {
        return TrequoUi.card(a, TrequoUi.CardSize.COMPACT, accent, parent);
    }

    /** Back button and title on one row. */
    static void header(Activity a, LinearLayout parent, String title, Runnable onBack) {
        header(a, parent, "", title, onBack);
    }

    /** Back link on its own line, then a small kicker and a serif title. */
    static void header(Activity a, LinearLayout parent, String kicker, String title, Runnable onBack) {
        Button back = button(a, "\u2190 Back", false, onBack);
        back.setMinHeight(PremiumUi.dp(a, 48));
        back.setMinWidth(0);
        back.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        // back navigation is a text link app-wide
        back.setBackground(null);
        back.setTextColor(TrequoTheme.TEXT_MUTED);
        back.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
        parent.addView(back, new LinearLayout.LayoutParams(-2, -2));
        if (!kicker.isEmpty()) {
            TextView k = text(a, kicker, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
            k.setLetterSpacing(0.12f);
            parent.addView(k, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView t = TrequoA11y.heading(text(a, title, TrequoTheme.TEXT_TITLE, NAVY, true));
        t.setTypeface(TrequoType.display(a));
        parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Pill used in the horizontal picker. Touch target 48dp high. */
    static Button chip(Activity a, String label, boolean selected, Runnable action) {
        Button b = new Button(a);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(TrequoTheme.TEXT_BODY);
        b.setTextColor(selected ? TrequoTheme.accent() : TrequoTheme.TEXT_MUTED);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(box(a, TrequoTheme.SURFACE_RAISED, 24, selected ? TrequoTheme.accent() : TrequoTheme.BORDER));
        b.setMinHeight(PremiumUi.dp(a, 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 16), 0);
        b.setContentDescription(label + (selected ? ", selected" : ""));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    /** One row of chips that scrolls sideways; the selected chip is brought into view. Returns the chip row. */
    static HorizontalScrollView chipRow(Activity a, LinearLayout parent, String[] labels, int selected, java.util.function.IntConsumer onPick) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        // Not a focus stop (redfix86): unlabelled rail, chips are
        // the stops (see ProToolUi.hscroll).
        hs.setFocusable(false);
        hs.setFocusableInTouchMode(false);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button sel = null;
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Button b = chip(a, labels[i], i == selected, () -> onPick.accept(idx));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, 0, PremiumUi.dp(a, 8), 0);
            row.addView(b, p);
            if (i == selected) sel = b;
        }
        hs.addView(row);
        parent.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        final Button target = sel;
        if (target != null) hs.post(() -> hs.scrollTo(Math.max(0, target.getLeft() - PremiumUi.dp(a, 40)), 0));
        return hs;
    }

    /**
     * Tap-to-expand section. The header row is always visible and at least 48dp high; its content column is returned.
     * openKeys remembers which folds the user opened across repaints (key must be unique per fold on a screen).
     */
    static LinearLayout fold(Activity a, LinearLayout parent, Set<String> openKeys, String key, String title, String summary, boolean defaultOpen, int accent) {
        LinearLayout card = compactCard(a, parent, accent);
        final boolean[] open = {openKeys.contains(key) || (defaultOpen && !openKeys.contains("closed:" + key))};
        final TextView head = text(a, "", TrequoTheme.TEXT_HEADING, NAVY, true);
        head.setMinHeight(PremiumUi.dp(a, 48));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        final LinearLayout content = column(a);
        final String sum = summary == null || summary.isEmpty() ? "" : "\n" + summary;
        Runnable apply = () -> {
            String lead = (open[0] ? "\u25BE  " : "\u25B8  ") + title;
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(lead);
            if (!open[0] && !sum.isEmpty()) {
                int st = sb.length();
                sb.append(sum);
                sb.setSpan(new android.text.style.TypefaceSpan("sans-serif"), st, sb.length(), 0);
                sb.setSpan(new android.text.style.AbsoluteSizeSpan(14, true), st, sb.length(), 0);
                sb.setSpan(new android.text.style.ForegroundColorSpan(TrequoTheme.TEXT_MUTED), st, sb.length(), 0);
            }
            head.setText(sb);
            head.setContentDescription(head.getContext().getString(open[0] ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
            content.setVisibility(open[0] ? View.VISIBLE : View.GONE);
        };
        apply.run();
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            if (open[0]) { openKeys.add(key); openKeys.remove("closed:" + key); }
            else { openKeys.remove(key); openKeys.add("closed:" + key); }
            apply.run();
        });
        card.addView(head, new LinearLayout.LayoutParams(-1, -2));
        card.addView(content, new LinearLayout.LayoutParams(-1, -2));
        return content;
    }

    /** Scrolls the host ScrollView (MainActivity wraps body in one) so target's top sits just under the fixed header. */
    static void scrollToView(Activity a, LinearLayout body, View target) {
        body.post(() -> {
            ViewParent p = body.getParent();
            if (p instanceof ScrollView) ((ScrollView) p).smoothScrollTo(0, Math.max(0, body.getTop() + target.getTop() - PremiumUi.dp(a, 8)));
        });
    }

    static void scrollToTop(LinearLayout body) {
        body.post(() -> {
            ViewParent p = body.getParent();
            if (p instanceof ScrollView) ((ScrollView) p).scrollTo(0, 0);
        });
    }

    /** A magazine pull-quote: serif italic with a gold left rule. Lane E: Coach K suggestions, editor's lines. */
    static TextView pullQuote(Activity a, String value) {
        TextView t = EditorialUi.italic(a, value, TrequoTheme.TEXT_BODY + 1, EditorialUi.CREAM);
        t.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        t.setBackground(TrequoUi.fill(a, TrequoTheme.SURFACE_RAISED, 3, TrequoTheme.BORDER, 1));
        return t;
    }

    /** A figure caption: small muted text under a pitch diagram or radar. Lane E. */
    static TextView caption(Activity a, String value) {
        return text(a, value, TrequoTheme.TEXT_CAPTION, MUTED, false);
    }

    /** A magazine section head: gold kicker above a serif title — the Dweller article pattern. Lane E. */
    static LinearLayout sectionHead(Activity a, String kicker, String title) {
        LinearLayout wrap = column(a);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, 24);
        wrap.setLayoutParams(p);
        TextView k = text(a, kicker, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        k.setLetterSpacing(0.12f);
        wrap.addView(k);
        TextView t = TrequoA11y.heading(text(a, title, TrequoTheme.TEXT_TITLE, NAVY, true));
        t.setTypeface(TrequoType.display(a));
        wrap.addView(t);
        return wrap;
    }

    /**
     * Coach K challenge with real states (2026-11-26, Instinct; implemented, not compiled or run).
     * Needs the additive CoachAsk.ask(question, onReply, onError) default method, which does not exist in 76d4f8f.
     * The question is captured when the user taps, so Try again repeats that exact request. A late reply is dropped
     * when stillCurrent says the user has moved to another review or scenario. A failure never wipes a good earlier reply.
     *
     * Audit item 4 (10 Dec 2026): asks through CoachAsk.askStreaming, so a
     * reply fills in live as deltas arrive (a legacy CoachAsk delivers the
     * whole reply at once, as before). A failure shows the availability
     * state — offline, not set up, token rejected, busy, unavailable — as
     * its own sentence instead of one generic "did not answer".
     *
     * Route audit lane (b) slice 9: one ask in flight process-wide
     * (ASK_GATE, mirroring CoachKScreen's static askGate — these screens
     * are rebuilt per visit, so a per-box guard was bypassable by
     * double-tap or leave-and-return, spawning parallel Coach K asks
     * whose replies the ticket then dropped). A busy tap banners and
     * returns without bumping the ticket or wiping the box, so the
     * in-flight reply still lands. The gate releases first in every
     * terminal callback — before the still-current check, so a dropped
     * late reply cannot hold it — and on a synchronous askStreaming
     * failure, which is reported like a problem instead of crashing.
     */
    private static final SubmitGuard.Gate ASK_GATE = new SubmitGuard.Gate();

    static void askCoach(Activity a, CoachAsk coach, boolean configured, LinearLayout box, String question,
                         java.util.function.BooleanSupplier stillCurrent, String priorGood, java.util.function.Consumer<String> onGood) {
        if (!configured) {
            // Bump the ticket so a late reply cannot repaint over this card.
            box.setTag((box.getTag() instanceof Integer ? (Integer) box.getTag() : 0) + 1);
            box.removeAllViews();
            box.addView(TrequoUi.stateCard(a, "empty", "Coach K is not set up",
                    "Add the Coach K endpoint to use this. Your review and answers do not need it.", null, null));
            return;
        }
        if (!ASK_GATE.tryAcquire()) {
            ActivityStage.banner(a, "Coach K is already answering — wait for the reply, then ask again.");
            return;
        }
        // Each tap gets a ticket kept on the box. A reply from an earlier tap is dropped once a newer tap has started.
        final int ticket = (box.getTag() instanceof Integer ? (Integer) box.getTag() : 0) + 1;
        box.setTag(ticket);
        final java.util.function.BooleanSupplier current = () -> stillCurrent.getAsBoolean()
                && box.getTag() instanceof Integer && (Integer) box.getTag() == ticket;
        box.removeAllViews();
        box.addView(TrequoUi.stateCard(a, "loading", "Asking Coach K", "Waiting for a reply.", null, null));
        final StringBuilder streamed = new StringBuilder();
        final TextView[] live = new TextView[1];
        final java.util.function.Consumer<String> onProblem = problem -> {
            ASK_GATE.release();
            if (!current.getAsBoolean()) return;
            box.removeAllViews();
            if (priorGood != null && !priorGood.isEmpty()) box.addView(text(a, priorGood, TrequoTheme.TEXT_BODY, INK, false));
            CoachKAvailability.State state = CoachKAvailability.classifyMessage(problem);
            boolean german = AppLanguage.german(a);
            String detail = CoachKAvailability.message(state, german);
            if (priorGood != null && !priorGood.isEmpty()) detail = "The reply above is the earlier one. " + detail;
            box.addView(TrequoUi.stateCard(a, "error", CoachKAvailability.title(state, german), detail,
                    "Try again", () -> askCoach(a, coach, true, box, question, stillCurrent, priorGood, onGood)));
        };
        try {
        coach.askStreaming(question, delta -> {
            if (!current.getAsBoolean()) return;
            if (live[0] == null) {
                box.removeAllViews();
                live[0] = text(a, "", TrequoTheme.TEXT_BODY, INK, false);
                box.addView(live[0]);
            }
            streamed.append(delta);
            live[0].setText(streamed.toString());
        }, reply -> {
            ASK_GATE.release();
            if (!current.getAsBoolean()) return;
            box.removeAllViews();
            box.addView(text(a, reply, TrequoTheme.TEXT_BODY, INK, false));
            onGood.accept(reply);
        }, onProblem);
        } catch (RuntimeException e) {
            // A synchronous failure must not leave the ask gate held or
            // crash the tap; report it like a problem.
            onProblem.accept(e.getMessage());
        }
    }
}
