package com.pitchcraft.coach;

import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Lesson-UI wiring for {@link LessonGlossary} (fix-all lane 3): term
 * chips on the lesson surface (tap -> explainer card in place, cream
 * selected state named in words, TalkBack label naming term + action) and the
 * next-step card on the assessment result (next lesson / next stage /
 * Lesson13: term cells at the 64dp floor, opened explainer framed as its
 * own square plaque, next-step headline in the exhibit serif;
 * terminal artefact, with artefact + feedback prompt and a route on —
 * never a dead end). Exhibit room (Lesson5): square hairline plaque
 * on the room ground, square term rows (selected = cream frame +
 * cream words, gold 0 here, never a slab), muted heads; visible text stays
 * short, full explainer is the plaque's content description.
 */
final class LessonGlossaryPanel {

    private LessonGlossaryPanel() {}

    private static boolean german(MainActivity a) {
        return a.chrome("en", "de").equals("de")
                || "de".equals(Locale.getDefault().getLanguage())
                        && a.chromeLang != null && a.chromeLang.isEmpty();
    }

    /** Term chips + explainer slot. No-op when the lesson has no terms. */
    static void addTerms(MainActivity a, String lessonId) {
        if (a == null || lessonId == null) return;
        LessonGlossary g = LessonGlossary.load(a);
        List<LessonGlossary.Term> terms = g.termsForLesson(lessonId);
        if (terms.isEmpty()) return;
        boolean german = german(a);
        // Exhibit plaque, not a glass card: square hairline frame
        // on the room ground, muted head (cream marks selection).
        LinearLayout card = MockUi.col(a);
        card.setTag("lesson-glossary-plaque");
        android.graphics.drawable.GradientDrawable plaqueBg =
                new android.graphics.drawable.GradientDrawable();
        plaqueBg.setColor(ExhibitRoom.GROUND);
        plaqueBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        card.setBackground(plaqueBg);
        card.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 16));
        TextView head = a.text(a.getString(R.string.glossary_kicker),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        TrequoA11y.heading(head);
        card.addView(head);
        card.addView(a.text(a.getString(R.string.glossary_hint),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        LinearLayout explainer = new LinearLayout(a);
        explainer.setOrientation(LinearLayout.VERTICAL);
        explainer.setTag("lesson-glossary-explainer");
        // Chips wrap in rows: no horizontal scroll, 64dp targets. Column
        // count drops at 320dp / XL so a long German compound wraps whole
        // instead of ellipsising away the wording that distinguishes it.
        int cols = chipColumns(a.getResources().getConfiguration().screenWidthDp,
                a.getResources().getConfiguration().fontScale);
        final java.util.List<TextView> chips = new java.util.ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < terms.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                card.addView(row);
            }
            final LessonGlossary.Term term = terms.get(i);
            TextView chip = a.text(term.termLabel(german),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, true);
            chip.setGravity(Gravity.CENTER);
            chips.add(chip);
            chip.setMinHeight(PremiumUi.dp(a, 64));
            chip.setPadding(PremiumUi.dp(a, 10), PremiumUi.dp(a, 8),
                    PremiumUi.dp(a, 10), PremiumUi.dp(a, 8));
            chip.setTag("lesson-glossary-term");
            chip.setBackground(termBackground(a, false));
            chip.setContentDescription(a.getString(
                    R.string.glossary_term_talkback, term.termLabel(german)));
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> {
                for (TextView other : chips) {
                    boolean on = other == chip;
                    other.setSelected(on);
                    // Selected term: cream frame + cream words on
                    // the room ground, state named for TalkBack.
                    other.setBackground(termBackground(a, on));
                    other.setTextColor(on ? PremiumUi.CREAM
                            : TrequoTheme.TEXT_SECONDARY);
                    String label = other.getText().toString();
                    other.setContentDescription(on
                            ? label + (german ? ", ausgew\u00e4hlt" : ", selected")
                            : a.getString(R.string.glossary_term_talkback, label));
                }
                explainer.removeAllViews();
                // Opened term reads as its own framed plaque inside the
                // room, not loose lines under the index cells.
                android.graphics.drawable.GradientDrawable explainerBg =
                        new android.graphics.drawable.GradientDrawable();
                explainerBg.setColor(ExhibitRoom.GROUND);
                explainerBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                        PremiumUi.CREAM);
                explainer.setBackground(explainerBg);
                explainer.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12),
                        PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
                LinearLayout.LayoutParams explainerLp =
                        new LinearLayout.LayoutParams(-1, -2);
                explainerLp.topMargin = PremiumUi.dp(a, 12);
                explainer.setLayoutParams(explainerLp);
                List<String> lines = term.explainerLines(german, lessonId);
                TextView title = a.text(lines.get(0),
                        TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
                title.setTypeface(TrequoType.headlineUpright(a));
                TrequoA11y.heading(title);
                explainer.addView(title);
                explainer.addView(a.text(lines.get(1),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
                for (int li = 2; li < lines.size(); li++)
                    explainer.addView(a.text(lines.get(li),
                            TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
                explainer.setContentDescription(String.join(". ", lines));
                TrequoA11y.announce(explainer, lines.get(0));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(PremiumUi.dp(a, 3), PremiumUi.dp(a, 3),
                    PremiumUi.dp(a, 3), PremiumUi.dp(a, 3));
            row.addView(chip, lp);
        }
        card.addView(explainer);
        LinearLayout.LayoutParams cardLp =
                new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(card, cardLp);
    }

    /** Square term row frame: hairline on the room ground; the
     *  selected term's frame and words are cream, gold 0. */
    private static android.graphics.drawable.GradientDrawable
            termBackground(MainActivity a, boolean selected) {
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(ExhibitRoom.GROUND);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, selected ? 2 : 1)),
                selected ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
        return bg;
    }

    /** Chip columns: 3 at design width/scale, 2 at 320dp or large text,
     *  1 at XL where even half width ellipsises German compounds. */
    static int chipColumns(int widthDp, float fontScale) {
        if (fontScale >= 1.85f) return 1;
        if ((widthDp > 0 && widthDp < 360) || fontScale > 1.3f) return 2;
        return 3;
    }

    /**
     * Next-step card for the assessment result. Returns true when a card
     * was added (licence lessons); legacy lessons keep the existing
     * next-lesson button only. The route on is always present: next
     * lesson, or Analyse/masterclasses at the terminal artefact.
     */
    static boolean addNextStepCard(MainActivity a, String lessonId) {
        if (a == null || lessonId == null) return false;
        LessonGlossary.NextStep step = LessonGlossary.load(a).nextStepFor(lessonId);
        if (step == null) return false;
        boolean german = german(a);
        // Exhibit plaque (Lesson4): square hairline frame on the
        // room ground, muted head -- gold once stays on the
        // result screen's knowledge value, no boxed card.
        LinearLayout card = MockUi.col(a);
        card.setTag("lesson-next-step-plaque");
        android.graphics.drawable.GradientDrawable plaque =
                new android.graphics.drawable.GradientDrawable();
        plaque.setColor(ExhibitRoom.GROUND);
        plaque.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        card.setBackground(plaque);
        card.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 16));
        List<String> lines = step.cardLines(german);
        TextView head = a.text(lines.get(0),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        TrequoA11y.heading(head);
        card.addView(head);
        for (int i = 1; i < lines.size(); i++) {
            TextView line = a.text(lines.get(i),
                    i == 1 ? TrequoTheme.TEXT_HEADING : TrequoTheme.TEXT_BODY,
                    i == 1 ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, i == 1);
            // The next step is the exhibit headline: serif, wraps whole.
            if (i == 1) {
                line.setTypeface(TrequoType.headlineUpright(a));
                line.setEllipsize(null);
                TrequoA11y.heading(line);
            }
            card.addView(line);
        }
        card.setContentDescription(String.join(". ", lines));
        LinearLayout.LayoutParams cardLp =
                new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(card, cardLp);
        if (!step.terminal()) {
            final String nextId = step.nextId;
            TextView go = TrequoUi.primaryButton(a,
                    a.getString(R.string.glossary_next_open, nextId),
                    () -> a.openLesson(nextId));
            go.setTag("lesson-next-step-cta");
            ExhibitRoom.exhibitCta(go, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            go.setContentDescription(a.getString(
                    R.string.glossary_next_talkback, nextId));
            a.body.addView(go);
        } else {
            // Terminal routes as hairline exhibit rows, not pills:
            // labels, descriptions and handlers unchanged.
            TextView engines = TrequoUi.primaryButton(a,
                    a.getString(R.string.engines_entry_short),
                    () -> a.showPage("engines"));
            engines.setTag("lesson-next-step-engines");
            ExhibitRoom.exhibitCta(engines, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            engines.setContentDescription(
                    a.getString(R.string.engines_entry_desc));
            a.body.addView(engines);
            TextView masterclasses = TrequoUi.primaryButton(a,
                    a.getString(R.string.glossary_masterclasses),
                    () -> a.showPage("masterclasses"));
            masterclasses.setTag("lesson-next-step-masterclasses");
            ExhibitRoom.exhibitCta(masterclasses, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            masterclasses.setContentDescription(
                    a.getString(R.string.glossary_masterclasses_desc));
            a.body.addView(masterclasses);
        }
        return true;
    }
}
