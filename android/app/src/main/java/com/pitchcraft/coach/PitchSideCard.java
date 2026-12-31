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
 * pitch view) and it fills the framed stage inside a mat. With no diagram
 * the cue itself becomes the framed hero plate (serif, centred) rather
 * than leaving an empty stage — hero void 0, nothing invented. Gold is
 * spent once, as the hairline frame of the Next plaque. Visible words
 * above the fold stay <=25 (setup <=6, cue <=12, minutes, Next, Details);
 * full text stays in content descriptions. Colours come from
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

    /** Visible words capped; the full text stays in the content description. */
    static String visibleWords(String value, int maxWords) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return text;
        String[] words = text.split(" ");
        if (words.length <= maxWords) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < maxWords; i++) {
            if (i > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.append("\u2026").toString();
    }

    /** Cap cue size so a long German compound fits whole, never below the 20sp floor. */
    static float cueSpFor(String value) {
        int longest = 0;
        if (value != null) {
            for (String word : value.trim().split("\\s+")) {
                longest = Math.max(longest, word.length());
            }
        }
        if (longest > 18) return 20f;
        if (longest > 14) return 21f;
        return CUE_SP;
    }

    /** Whole-word wrapping only: no hyphenation, balanced lines (DE breaks 0). */
    private static void wholeWords(TextView view) {
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        view.setIncludeFontPadding(true);
    }

    /** Entrance pose moves (rise + settle) and rests exact; reduced motion unchanged. */
    private static void entrance(View view, long delayMs) {
        if (view == null || TrequoTheme.reduceMotion(view.getContext())) return;
        view.setAlpha(0f);
        view.setTranslationY(PremiumUi.dp(view.getContext(), 28));
        view.setScaleX(.985f);
        view.setScaleY(.985f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.max(0, delayMs))
                .setDuration(TrequoTheme.MOTION_PAGE_MS)
                .start();
    }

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
        // Framed hero with a 12dp mat; no diagram -> the cue itself is
        // the hero plate, so the stage is never an empty void.
        FrameLayout.LayoutParams heroParams = new FrameLayout.LayoutParams(-1, -1);
        heroParams.setMargins(PremiumUi.dp(ctx, 12), PremiumUi.dp(ctx, 12),
                PremiumUi.dp(ctx, 12), PremiumUi.dp(ctx, 12));
        if (diagram != null) {
            stage.addView(diagram, heroParams);
        } else {
            TextView heroCue = text(ctx, visibleWords(step.cue, 12),
                    cueSpFor(step.cue) + 6f, TrequoTheme.TEXT, false);
            heroCue.setTag(TAG_CUE);
            heroCue.setTypeface(Typeface.SERIF, Typeface.BOLD);
            heroCue.setGravity(Gravity.CENTER);
            heroCue.setLineSpacing(0f, 1.12f);
            heroCue.setContentDescription(step.cue);
            wholeWords(heroCue);
            stage.addView(heroCue, heroParams);
        }
        card.addView(stage, new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(ctx, diagram != null ? 240 : 196)));

        // 2 · Setup line: players / area. Short by design, but at 320dp /
        // XL font it wraps whole instead of ellipsizing the area away.
        TextView setup = text(ctx, visibleWords(step.setup, 6), 15f,
                TrequoTheme.TEXT_SECONDARY, false);
        setup.setTag(TAG_SETUP);
        setup.setContentDescription(step.setup);
        setup.setEllipsize(null);
        wholeWords(setup);
        setup.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams setupParams = new LinearLayout.LayoutParams(-1, -2);
        setupParams.topMargin = PremiumUi.dp(ctx, 16);
        card.addView(setup, setupParams);

        // 3 · The ONE cue, serif, arm's length — below a diagram hero;
        // without a diagram it already is the hero plate above.
        if (diagram != null) {
            TextView cue = text(ctx, visibleWords(step.cue, 12),
                    cueSpFor(step.cue), TrequoTheme.TEXT, false);
            cue.setTag(TAG_CUE);
            cue.setTypeface(Typeface.SERIF, Typeface.BOLD);
            cue.setLineSpacing(0f, 1.12f);
            cue.setContentDescription(step.cue);
            wholeWords(cue);
            LinearLayout.LayoutParams cueParams = new LinearLayout.LayoutParams(-1, -2);
            cueParams.topMargin = PremiumUi.dp(ctx, 6);
            card.addView(cue, cueParams);
        }

        // 4+5 · Cream minute numeral in words + the one gold primary: Next.
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = PremiumUi.dp(ctx, 18);

        if (step.minutes > 0) {
            TextView minutes = text(ctx, String.valueOf(step.minutes),
                    MINUTE_NUMERAL_SP, TrequoTheme.TEXT, true);
            minutes.setTypeface(Typeface.SERIF, Typeface.BOLD);
            minutes.setTag(TAG_MINUTES);
            minutes.setContentDescription(step.minutes + (german ? " Minuten" : " minutes"));
            row.addView(minutes);
            TextView minLabel = text(ctx, german ? " Minuten" : " minutes", 15f,
                    TrequoTheme.TEXT_MUTED, false);
            minLabel.setEllipsize(null);
            wholeWords(minLabel);
            minLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(minLabel);
        }

        View spacer = new View(ctx);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView next = text(ctx, nextLabel == null || nextLabel.isEmpty()
                        ? (german ? "Weiter" : "Next") : nextLabel,
                17f, TrequoTheme.TEXT, true);
        next.setTag(TAG_NEXT);
        next.setGravity(Gravity.CENTER);
        wholeWords(next);
        // Exhibit plaque way-on: gold spent once, as its hairline
        // frame; cream text, square, never a gold slab or pill.
        android.graphics.drawable.GradientDrawable nextFrame = fill(TrequoTheme.SURFACE, 0);
        nextFrame.setStroke(PremiumUi.dp(ctx, 1), TrequoTheme.accent());
        next.setBackground(nextFrame);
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
            wholeWords(details);

            TextView toggle = text(ctx, ctx.getString(R.string.lint_b_details),
                    14f, TrequoTheme.TEXT_MUTED, true);
            wholeWords(toggle);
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
        entrance(card, 0);
        entrance(stage, 40);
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
