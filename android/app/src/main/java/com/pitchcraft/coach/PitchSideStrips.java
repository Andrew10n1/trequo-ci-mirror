package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/**
 * Pitch-side strips for Learn / Analyse / Create + the session hurry view
 * (design audit 14 Dec 2026, section 3).
 *
 * <p>Desk-only material stays at the desk: Learn's track tables, progress,
 * collections and feed never become the landing burden pitch-side — the
 * next-lesson card only. Analyse pitch-side is log-event only (minute + tag,
 * two taps); the observation forms are desk work. Create keeps its chapter
 * plates and giant minute numerals, but route explanations, consistency
 * checks and model critique move behind "More". One primary per screen.
 *
 * <p>Exhibit room (Lesson13): every strip is a square hairline plaque on
 * the room ground, never a rounded card; selection is cream frame + cream
 * words named in full EN+DE, gold spent once per strip on the way-on
 * (Open lesson) and nowhere else; 64dp floors; state in visible words,
 * never colour or TalkBack alone.
 */
final class PitchSideStrips {

    static final String TAG_LEARN_CARD = "pitchside.learnNext";
    static final String TAG_LEARN_OPEN = "pitchside.learnOpen";
    static final String TAG_QUICK_LOG = "pitchside.quickLog";
    static final String TAG_MORE_TOGGLE = "pitchside.moreToggle";
    static final String TAG_MORE_BODY = "pitchside.moreBody";
    static final String TAG_QUICK_STATE = "pitchside.quickLogState";
    static final String TAG_CHIP = "pitchside.chip";

    private static boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    /** Square hairline plaque frame on the room ground (no radius). */
    private static android.graphics.drawable.GradientDrawable plaque(Context ctx) {
        android.graphics.drawable.GradientDrawable bg = PitchSideCard.fill(TrequoTheme.BG, 0);
        bg.setStroke(Math.max(1, PremiumUi.dp(ctx, 1)), TrequoTheme.BORDER);
        return bg;
    }

    private PitchSideStrips() {}

    // ---------------------------------------------------------------- Learn

    /**
     * The whole pitch-side Learn surface: the next-lesson card and nothing
     * else. Title at reading size (the hub truncates it to one ellipsized
     * caption line — audit lens 2), one primary to open it.
     */
    static LinearLayout learnNextLessonStrip(Context ctx, String section, String title,
                                            String standfirst, Runnable openLesson) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setTag(TAG_LEARN_CARD);
        card.setBackground(plaque(ctx));
        int pad = PremiumUi.dp(ctx, 18);
        card.setPadding(pad, pad, pad, pad);
        card.setContentDescription((german() ? "N\u00e4chste Lektion: " : "Next lesson: ") + title);

        if (section != null && !section.trim().isEmpty()) {
            TextView kicker = PitchSideCard.text(ctx, section.trim(),
                    12f, TrequoTheme.TEXT_MUTED, true);
            card.addView(kicker);
        }
        TextView headline = PitchSideCard.text(ctx, title == null ? "" : title.trim(),
                24f, TrequoTheme.TEXT, true);
        headline.setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD);
        headline.setMaxLines(2);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = PremiumUi.dp(ctx, 6);
        card.addView(headline, hp);

        if (standfirst != null && !standfirst.trim().isEmpty()) {
            TextView stand = PitchSideCard.text(ctx, standfirst.trim(), 15f, TrequoTheme.TEXT_SECONDARY, false);
            stand.setMaxLines(2);
            stand.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
            sp.topMargin = PremiumUi.dp(ctx, 6);
            card.addView(stand, sp);
        }

        TextView open = PitchSideCard.text(ctx,
                german() ? "Lektion \u00f6ffnen" : "Open lesson",
                16f, TrequoTheme.onAccent(), true);
        open.setTag(TAG_LEARN_OPEN);
        open.setGravity(Gravity.CENTER);
        open.setBackground(PitchSideCard.fill(TrequoTheme.accent(), 0));
        open.setMinHeight(PremiumUi.dp(ctx, 64));
        open.setClickable(true);
        TrequoA11y.buttonRole(open);
        open.setFocusable(true);
        open.setContentDescription((german() ? "Lektion \u00f6ffnen: " : "Open lesson: ") + title);
        if (openLesson != null) open.setOnClickListener(v -> openLesson.run());
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
        op.topMargin = PremiumUi.dp(ctx, 16);
        card.addView(open, op);
        return card;
    }

    // -------------------------------------------------------------- Analyse

    /**
     * Two-tap quick-log state: tap a minute, tap a tag, logged. Either order
     * works (tag first, then minute) — pitch-side the coach taps whichever
     * they know first. Completing resets for the next event; re-tapping the
     * same chip before completion just re-selects, never double-logs.
     */
    static final class QuickLog {
        interface OnLog { void logged(int minute, String tag); }

        private final OnLog onLog;
        private int minute = -1;
        private String tag;
        private int taps;
        private String lastLogged;

        QuickLog(OnLog onLog) { this.onLog = onLog; }

        void tapMinute(int value) {
            if (value < 1 || value > 120) return; // same bound as AnalyseHub.renderMatchLog
            taps++;
            minute = value;
            maybeLog();
        }

        void tapTag(String value) {
            if (value == null || value.trim().isEmpty()) return;
            taps++;
            tag = value.trim();
            maybeLog();
        }

        private void maybeLog() {
            if (minute < 0 || tag == null) return;
            int m = minute;
            String t = tag;
            lastLogged = m + " \u00b7 " + t;
            minute = -1;
            tag = null;
            if (onLog != null) onLog.logged(m, t);
        }

        int selectedMinute() { return minute; }
        String selectedTag() { return tag; }
        int taps() { return taps; }
        String lastLogged() { return lastLogged; }
        boolean awaitingTag() { return minute >= 0 && tag == null; }
        boolean awaitingMinute() { return tag != null && minute < 0; }
    }

    /**
     * Quick-log entry: minute chips + tag chips, nothing else. No form, no
     * player/receiver fields — those stay in the desk match log. The second
     * tap logs and the chips clear, ready for the next moment.
     */
    static LinearLayout analyseQuickLog(Context ctx, List<Integer> minutes, List<String> tags,
                                        QuickLog.OnLog onLog) {
        QuickLog state = new QuickLog(onLog);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag(TAG_QUICK_LOG);
        box.setBackground(plaque(ctx));
        int pad = PremiumUi.dp(ctx, 18);
        box.setPadding(pad, pad, pad, pad);

        TextView prompt = PitchSideCard.text(ctx,
                german() ? "Moment festhalten" : "Log the moment", 20f, TrequoTheme.TEXT, true);
        prompt.setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD);
        box.addView(prompt);
        TextView hint = PitchSideCard.text(ctx, german()
                ? "Minute, dann Marke. Zwei Tipper." : "Minute, then tag. Two taps.",
                14f, TrequoTheme.TEXT_MUTED, false);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = PremiumUi.dp(ctx, 4);
        box.addView(hint, hintParams);

        // State in visible words: what is chosen, what is still owed,
        // and what was just logged -- never colour alone.
        TextView stateLine = PitchSideCard.text(ctx, "", 14f, TrequoTheme.TEXT_SECONDARY, true);
        stateLine.setTag(TAG_QUICK_STATE);
        stateLine.setEllipsize(null);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, -2);
        stateParams.topMargin = PremiumUi.dp(ctx, 8);
        box.addView(stateLine, stateParams);

        LinearLayout minuteRow = chipRow(ctx);
        LinearLayout tagRow = chipRow(ctx);
        // Chips repaint from state so selection is visible one-handed.
        Runnable repaint = () -> {
            paintChips(ctx, minuteRow, state.selectedMinute() < 0 ? null : String.valueOf(state.selectedMinute()));
            paintChips(ctx, tagRow, state.selectedTag());
            stateLine.setText(quickStateWords(state));
        };
        if (minutes != null) for (Integer m : minutes) {
            if (m == null) continue;
            TextView chip = chip(ctx, String.valueOf(m),
                    (german() ? "Minute " : "Minute ") + m);
            chip.setOnClickListener(v -> { state.tapMinute(m); repaint.run(); });
            minuteRow.addView(chip);
        }
        if (tags != null) for (String t : tags) {
            if (t == null || t.trim().isEmpty()) continue;
            TextView chip = chip(ctx, t.trim(),
                    (german() ? "Marke " : "Tag ") + t.trim());
            chip.setOnClickListener(v -> { state.tapTag(t); repaint.run(); });
            tagRow.addView(chip);
        }
        box.addView(minuteRow);
        box.addView(tagRow);
        repaint.run();
        return box;
    }

    /** Quick-log state in full words EN+DE for the visible state line. */
    static String quickStateWords(QuickLog state) {
        boolean de = german();
        if (state.awaitingTag())
            return de ? "Minute " + state.selectedMinute() + " gew\u00e4hlt. Jetzt eine Marke w\u00e4hlen."
                    : "Minute " + state.selectedMinute() + " chosen. Now choose a tag.";
        if (state.awaitingMinute())
            return de ? "Marke " + state.selectedTag() + " gew\u00e4hlt. Jetzt eine Minute w\u00e4hlen."
                    : "Tag " + state.selectedTag() + " chosen. Now choose a minute.";
        if (state.lastLogged() != null)
            return de ? "Festgehalten: " + state.lastLogged() + ". N\u00e4chsten Moment w\u00e4hlen."
                    : "Logged: " + state.lastLogged() + ". Choose the next moment.";
        return de ? "Eine Minute und eine Marke w\u00e4hlen."
                : "Choose a minute and a tag.";
    }

    private static LinearLayout chipRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(ctx, 12);
        row.setLayoutParams(p);
        return row;
    }

    private static TextView chip(Context ctx, String label, String description) {
        TextView chip = PitchSideCard.text(ctx, label, 16f, TrequoTheme.TEXT, true);
        chip.setGravity(Gravity.CENTER);
        chip.setTag(TAG_CHIP);
        chip.setMinHeight(PremiumUi.dp(ctx, 64));
        chip.setMinWidth(PremiumUi.dp(ctx, 64));
        chip.setPadding(PremiumUi.dp(ctx, 14), 0, PremiumUi.dp(ctx, 14), 0);
        chip.setClickable(true);
        TrequoA11y.buttonRole(chip);
        chip.setFocusable(true);
        chip.setContentDescription(description);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = PremiumUi.dp(ctx, 8);
        chip.setLayoutParams(p);
        return chip;
    }

    private static void paintChips(Context ctx, LinearLayout row, String selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView chip = (TextView) child;
            boolean on = selected != null && selected.equals(chip.getText().toString());
            chip.setSelected(on);
            // Square index cell: selected = cream frame + cream words,
            // gold 0 here; state also named for TalkBack.
            android.graphics.drawable.GradientDrawable bg =
                    PitchSideCard.fill(TrequoTheme.BG, 0);
            bg.setStroke(Math.max(1, PremiumUi.dp(ctx, on ? 2 : 1)),
                    on ? PremiumUi.CREAM : TrequoTheme.BORDER);
            chip.setBackground(bg);
            chip.setTextColor(on ? PremiumUi.CREAM : TrequoTheme.TEXT);
            String base = chip.getContentDescription() == null ? ""
                    : chip.getContentDescription().toString()
                            .replace(", selected", "").replace(", ausgew\u00e4hlt", "");
            chip.setContentDescription(on
                    ? base + (german() ? ", ausgew\u00e4hlt" : ", selected") : base);
        }
    }

    // --------------------------------------------------------------- Create

    /**
     * Create "More" drawer: route explanation, consistency checks and model
     * critique — desk reading, collapsed at rest behind one plain toggle so
     * the chapter plates and minute numerals lead pitch-side.
     */
    static LinearLayout createMoreDrawer(Context ctx, String route, String consistency, String critique) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setTag(TAG_MORE_BODY);
        body.setVisibility(View.GONE);
        addMoreSection(ctx, body, german() ? "Weg" : "Route", route);
        addMoreSection(ctx, body, german() ? "Stimmigkeit" : "Consistency", consistency);
        addMoreSection(ctx, body, german() ? "Kritik" : "Critique", critique);

        TextView toggle = PitchSideCard.text(ctx,
                german() ? "Mehr" : "More", 15f, TrequoTheme.TEXT, true);
        toggle.setTag(TAG_MORE_TOGGLE);
        toggle.setMinHeight(PremiumUi.dp(ctx, 64));
        toggle.setBackground(plaque(ctx));
        toggle.setPadding(PremiumUi.dp(ctx, 16), 0, PremiumUi.dp(ctx, 16), 0);
        toggle.setEllipsize(null);
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setClickable(true);
        TrequoA11y.buttonRole(toggle);
        toggle.setFocusable(true);
        toggle.setContentDescription(toggle.getContext().getString(R.string.cd_show_route_consistency_critique));
        toggle.setOnClickListener(v -> {
            boolean show = body.getVisibility() != View.VISIBLE;
            body.setVisibility(show ? View.VISIBLE : View.GONE);
            toggle.setText(toggle.getContext().getString(
                        show ? R.string.lint_b_less : R.string.lint_b_more));
            toggle.setContentDescription(show ? toggle.getContext().getString(R.string.cd_hide_route_consistency_critique) : toggle.getContext().getString(R.string.cd_show_route_consistency_critique));
        });
        box.addView(toggle);
        box.addView(body);
        return box;
    }

    private static void addMoreSection(Context ctx, LinearLayout body, String label, String text) {
        if (text == null || text.trim().isEmpty()) return;
        TextView head = PitchSideCard.text(ctx, label,
                12f, TrequoTheme.TEXT_MUTED, true);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = PremiumUi.dp(ctx, 14);
        body.addView(head, hp);
        TextView prose = PitchSideCard.text(ctx, text.trim(), 14f, TrequoTheme.TEXT_SECONDARY, false);
        prose.setLineSpacing(0f, 1.3f);
        body.addView(prose);
    }

    // ------------------------------------------------------ Session hurry

    /**
     * Session plan hurry view ("Take to pitch"): one chapter at a time as a
     * {@link PitchSideCard}; Next advances, the last Next finishes. The
     * diagram factory supplies a fresh diagram view per step (a
     * {@code DrillDiagramView} in the app) or null for the empty plate.
     */
    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class SessionHurryView extends FrameLayout {
        interface DiagramFactory { View diagramFor(int index, PitchSideCard.Step step); }

        private final List<PitchSideCard.Step> steps;
        private final DiagramFactory diagrams;
        private final Runnable onFinish;
        private int index;

        SessionHurryView(Context ctx, List<PitchSideCard.Step> steps,
                         DiagramFactory diagrams, Runnable onFinish) {
            super(ctx);
            this.steps = steps == null ? java.util.Collections.emptyList() : steps;
            this.diagrams = diagrams;
            this.onFinish = onFinish;
            show(0);
        }

        int currentIndex() { return index; }
        int stepCount() { return steps.size(); }

        private void show(int at) {
            removeAllViews();
            if (steps.isEmpty()) return;
            index = Math.max(0, Math.min(at, steps.size() - 1));
            boolean last = index == steps.size() - 1;
            View diagram = diagrams == null ? null : diagrams.diagramFor(index, steps.get(index));
            addView(PitchSideCard.create(getContext(), steps.get(index), diagram,
                    last ? (german() ? "Fertig" : "Finish")
                            : (german() ? "Weiter" : "Next"),
                    () -> {
                        if (last) { if (onFinish != null) onFinish.run(); }
                        else show(index + 1);
                    }), new LayoutParams(-1, -2));
        }
    }
}
