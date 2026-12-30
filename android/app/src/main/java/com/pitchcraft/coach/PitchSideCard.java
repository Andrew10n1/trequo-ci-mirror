package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pitch-side hurry card (design audit 14 Dec 2026, section 3 — first fix).
 *
 * <p>One-handed, hurry, glare: diagram, setup (players/area), ONE cue,
 * minutes, Next. Everything else lives in the details drawer behind a tap,
 * or is gone. This is the ownable pitch card from audit section 2 lens 7:
 * deep royal purple, gold minute numeral, diagram as canvas, one serif cue.
 * Premium and immersive, never text-heavy: at rest the card shows exactly
 * five things and one primary action (Next).
 *
 * <p>The diagram is a slot: callers pass a {@code DrillDiagramView} (or any
 * pitch view) and it fills the stage; with no diagram the stage stays an
 * empty purple pitch plate rather than inventing content. Colours come from
 * {@link TrequoTheme} tokens only — no literals, no palette decisions here.
 */
final class PitchSideCard {

    static final String TAG_DIAGRAM = "pitchside.diagram";
    static final String TAG_SETUP = "pitchside.setup";
    static final String TAG_CUE = "pitchside.cue";
    static final String TAG_MINUTES = "pitchside.minutes";
    static final String TAG_NEXT = "pitchside.next";
    static final String TAG_DETAILS_TOGGLE = "pitchside.detailsToggle";
    static final String TAG_DETAILS = "pitchside.details";

    /** Cue floor for arm's-length reading (audit section 1 pass check). */
    static final float CUE_SP = 22f;
    static final float MINUTE_NUMERAL_SP = 44f;

    private PitchSideCard() {}

    /** One step of a session / one drill, reduced to what hurry allows. */
    static final class Step {
        final String setup;   // players + area, one line, e.g. "16 players · 30×20 m"
        final String cue;     // the ONE coaching cue
        final int minutes;
        final String details; // desk text; drawer only, may be empty

        Step(String setup, String cue, int minutes, String details) {
            this.setup = setup == null ? "" : setup.trim();
            this.cue = cue == null ? "" : cue.trim();
            this.minutes = Math.max(0, minutes);
            this.details = details == null ? "" : details.trim();
        }
    }

    static LinearLayout create(Context ctx, Step step, View diagram, String nextLabel, Runnable onNext) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        // Exhibit plaque: square hairline frame on the room ground,
        // never a rounded card; gold spent once, on Next below.
        android.graphics.drawable.GradientDrawable cardFrame = fill(TrequoTheme.BG, 0);
        cardFrame.setStroke(PremiumUi.dp(ctx, 1), TrequoTheme.BORDER);
        card.setBackground(cardFrame);
        card.setPadding(PremiumUi.dp(ctx, 18), PremiumUi.dp(ctx, 18), PremiumUi.dp(ctx, 18), PremiumUi.dp(ctx, 18));

        // 1 · Diagram stage — the canvas, largest thing on the card.
        FrameLayout stage = new FrameLayout(ctx);
        stage.setTag(TAG_DIAGRAM);
        android.graphics.drawable.GradientDrawable stageFrame = fill(TrequoTheme.SURFACE, 0);
        stageFrame.setStroke(PremiumUi.dp(ctx, 1), TrequoTheme.BORDER);
        stage.setBackground(stageFrame);
        boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
        StringBuilder diagramSpoken = new StringBuilder(german ? "Übungsdiagramm" : "Drill diagram");
        if (!step.setup.isEmpty()) diagramSpoken.append(". ").append(step.setup);
        if (!step.cue.isEmpty()) diagramSpoken.append(". ").append(step.cue);
        if (step.minutes > 0) diagramSpoken.append(". ").append(step.minutes)
                .append(german ? " Minuten" : " minutes");
        stage.setContentDescription(diagramSpoken.toString());
        if (diagram != null) {
            stage.addView(diagram, new FrameLayout.LayoutParams(-1, -1));
        }
        card.addView(stage, new LinearLayout.LayoutParams(-1, PremiumUi.dp(ctx, 240)));

        // 2 · Setup line: players / area. Short by design, but at 320dp /
        // XL font it wraps whole instead of ellipsizing the area away.
        TextView setup = text(ctx, step.setup, 15f, TrequoTheme.TEXT_SECONDARY, false);
        setup.setTag(TAG_SETUP);
        setup.setEllipsize(null);
        setup.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams setupParams = new LinearLayout.LayoutParams(-1, -2);
        setupParams.topMargin = PremiumUi.dp(ctx, 16);
        card.addView(setup, setupParams);

        // 3 · The ONE cue, serif, arm's length.
        TextView cue = text(ctx, step.cue, CUE_SP, TrequoTheme.TEXT, false);
        cue.setTag(TAG_CUE);
        cue.setTypeface(Typeface.SERIF, Typeface.BOLD);
        cue.setLineSpacing(0f, 1.12f);
        LinearLayout.LayoutParams cueParams = new LinearLayout.LayoutParams(-1, -2);
        cueParams.topMargin = PremiumUi.dp(ctx, 6);
        card.addView(cue, cueParams);

        // 4+5 · Cream minute numeral in words + the one gold primary: Next.
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = PremiumUi.dp(ctx, 18);

        TextView minutes = text(ctx, String.valueOf(step.minutes), MINUTE_NUMERAL_SP, TrequoTheme.TEXT, true);
        minutes.setTag(TAG_MINUTES);
        minutes.setContentDescription(step.minutes + (german ? " Minuten" : " minutes"));
        row.addView(minutes);
        TextView minLabel = text(ctx, german ? " Minuten" : " minutes", 15f, TrequoTheme.TEXT_MUTED, false);
        minLabel.setEllipsize(null);
        minLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(minLabel);

        View spacer = new View(ctx);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView next = text(ctx, nextLabel == null || nextLabel.isEmpty()
                        ? (german ? "Weiter" : "Next") : nextLabel,
                17f, TrequoTheme.onAccent(), true);
        next.setTag(TAG_NEXT);
        next.setGravity(Gravity.CENTER);
        // Square gold way-on (the one gold), never a pill.
        next.setBackground(fill(TrequoTheme.accent(), 0));
        next.setMinHeight(PremiumUi.dp(ctx, 64));
        next.setMinWidth(PremiumUi.dp(ctx, 112));
        next.setEllipsize(null); // long DE next labels wrap, pill grows
        next.setPadding(PremiumUi.dp(ctx, 24), PremiumUi.dp(ctx, 8),
                PremiumUi.dp(ctx, 24), PremiumUi.dp(ctx, 8));
        next.setClickable(true);
        TrequoA11y.buttonRole(next);
        next.setFocusable(true);
        next.setContentDescription(next.getText());
        if (onNext != null) next.setOnClickListener(v -> onNext.run());
        row.addView(next);
        card.addView(row, rowParams);

        // Rest behind a tap: details drawer, collapsed at rest, never a
        // second primary (plain muted text toggle, no gold fill).
        if (!step.details.isEmpty()) {
            TextView details = text(ctx, step.details, 14f, TrequoTheme.TEXT_SECONDARY, false);
            details.setTag(TAG_DETAILS);
            details.setVisibility(View.GONE);
            details.setLineSpacing(0f, 1.3f);

            TextView toggle = text(ctx, "Details", 14f, TrequoTheme.TEXT_MUTED, true);
            toggle.setTag(TAG_DETAILS_TOGGLE);
            toggle.setMinHeight(PremiumUi.dp(ctx, 64));
            toggle.setEllipsize(null);
            toggle.setGravity(Gravity.CENTER_VERTICAL);
            toggle.setClickable(true);
            TrequoA11y.buttonRole(toggle);
            toggle.setFocusable(true);
            toggle.setContentDescription(toggle.getContext().getString(R.string.cd_show_details));
            toggle.setOnClickListener(v -> {
                boolean show = details.getVisibility() != View.VISIBLE;
                details.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(toggle.getContext().getString(
                        show ? R.string.lint_b_hide_details : R.string.lint_b_details));
                toggle.setContentDescription(show ? toggle.getContext().getString(R.string.lint_b_hide_details) : toggle.getContext().getString(R.string.cd_show_details));
            });
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-1, -2);
            toggleParams.topMargin = PremiumUi.dp(ctx, 8);
            card.addView(toggle, toggleParams);
            card.addView(details, new LinearLayout.LayoutParams(-1, -2));
        }
        return card;
    }

    static TextView text(Context ctx, String value, float sp, int colour, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colour);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    static GradientDrawable fill(int colour, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(radiusPx);
        return d;
    }
}
