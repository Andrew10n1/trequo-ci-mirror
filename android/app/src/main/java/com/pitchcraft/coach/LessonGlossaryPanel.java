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
 *
 * Lesson18 whole-family Exhibit redesign: the explainer is the
 * framed hero plate first (mat, serif, never an empty void -- it
 * opens on the tap-a-term prompt), the term index sits below it,
 * gold 0 in the panel (gold once stays on the screen's way-on),
 * visible words capped (head <=4, hero prompt <=8, term <=3,
 * explainer title <=4 / body <=14 / extra <=8, next-step head
 * <=3 / headline <=8 / line <=10 / route <=4; first viewport
 * <=25, full text in content descriptions), DE whole-word
 * wrapping only, 64dp term rows, entrance and reveal motion
 * that rests exact.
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
        String headText = a.getString(R.string.glossary_kicker);
        String hintText = a.getString(R.string.glossary_hint);
        TextView head = a.text(visibleWords(headText, 4),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        head.setContentDescription(headText + ". " + hintText);
        wholeWords(head);
        TrequoA11y.heading(head);
        card.addView(head);
        // Framed hero plate first, never a void: it opens on the
        // tap-a-term prompt, a tapped term replaces the prompt in
        // the same frame. The term index sits below the hero.
        LinearLayout explainer = new LinearLayout(a);
        explainer.setOrientation(LinearLayout.VERTICAL);
        explainer.setTag("lesson-glossary-explainer");
        android.graphics.drawable.GradientDrawable heroBg =
                new android.graphics.drawable.GradientDrawable();
        heroBg.setColor(ExhibitRoom.GROUND);
        heroBg.setStroke(Math.max(1, PremiumUi.dp(a, 1)),
                PremiumUi.HAIRLINE);
        explainer.setBackground(heroBg);
        explainer.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
        explainer.setMinimumHeight(PremiumUi.dp(a, 96));
        LinearLayout.LayoutParams heroLp =
                new LinearLayout.LayoutParams(-1, -2);
        heroLp.topMargin = PremiumUi.dp(a, 12);
        heroLp.bottomMargin = PremiumUi.dp(a, 12);
        explainer.setLayoutParams(heroLp);
        TextView prompt = a.text(visibleWords(hintText, 8),
                heroSpFor(hintText,
                        a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT, false);
        prompt.setTag("lesson-glossary-hero-prompt");
        prompt.setTypeface(TrequoType.headlineUpright(a));
        prompt.setContentDescription(hintText);
        wholeWords(prompt);
        explainer.addView(prompt);
        card.addView(explainer);
        // Chips wrap in rows: no horizontal scroll, 64dp targets. Column
        // count drops at 320dp / XL so a long German compound wraps whole
        // instead of ellipsising away the wording that distinguishes it.
        int cols = chipColumns(a.getResources().getConfiguration().screenWidthDp,
                a.getResources().getConfiguration().fontScale);
        final java.util.List<TextView> chips = new java.util.ArrayList<>();
        final java.util.List<String> fullLabels = new java.util.ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < terms.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                card.addView(row);
            }
            final LessonGlossary.Term term = terms.get(i);
            String fullLabel = term.termLabel(german);
            fullLabels.add(fullLabel);
            TextView chip = a.text(visibleWords(fullLabel, 3),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, true);
            chip.setGravity(Gravity.CENTER);
            wholeWords(chip);
            chips.add(chip);
            chip.setMinHeight(PremiumUi.dp(a, 64));
            chip.setPadding(PremiumUi.dp(a, 10), PremiumUi.dp(a, 8),
                    PremiumUi.dp(a, 10), PremiumUi.dp(a, 8));
            chip.setTag("lesson-glossary-term");
            chip.setBackground(termBackground(a, false));
            chip.setContentDescription(a.getString(
                    R.string.glossary_term_talkback, fullLabel));
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> {
                for (int ci = 0; ci < chips.size(); ci++) {
                    TextView other = chips.get(ci);
                    boolean on = other == chip;
                    other.setSelected(on);
                    // Selected term: cream frame + cream words on
                    // the room ground, state named for TalkBack.
                    other.setBackground(termBackground(a, on));
                    other.setTextColor(on ? PremiumUi.CREAM
                            : TrequoTheme.TEXT_SECONDARY);
                    String label = fullLabels.get(ci);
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
                explainerLp.bottomMargin = PremiumUi.dp(a, 12);
                explainer.setLayoutParams(explainerLp);
                List<String> lines = term.explainerLines(german, lessonId);
                TextView title = a.text(visibleWords(lines.get(0), 4),
                        heroSpFor(lines.get(0),
                                a.getResources().getConfiguration().fontScale),
                        TrequoTheme.TEXT, true);
                title.setTypeface(TrequoType.headlineUpright(a));
                title.setContentDescription(lines.get(0));
                wholeWords(title);
                TrequoA11y.heading(title);
                explainer.addView(title);
                TextView body = a.text(visibleWords(lines.get(1), 14),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
                body.setContentDescription(lines.get(1));
                wholeWords(body);
                explainer.addView(body);
                for (int li = 2; li < lines.size(); li++) {
                    TextView extra = a.text(visibleWords(lines.get(li), 8),
                            TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                    extra.setContentDescription(lines.get(li));
                    wholeWords(extra);
                    explainer.addView(extra);
                }
                explainer.setContentDescription(String.join(". ", lines));
                TrequoA11y.announce(explainer, lines.get(0));
                entrance(explainer, 0);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(PremiumUi.dp(a, 3), PremiumUi.dp(a, 3),
                    PremiumUi.dp(a, 3), PremiumUi.dp(a, 3));
            row.addView(chip, lp);
        }
        LinearLayout.LayoutParams cardLp =
                new LinearLayout.LayoutParams(-1, -2);
        cardLp.topMargin = PremiumUi.dp(a, 16);
        a.body.addView(card, cardLp);
        entrance(explainer, 40);
        entrance(card, 0);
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
        TextView head = a.text(visibleWords(lines.get(0), 3),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        head.setContentDescription(lines.get(0));
        wholeWords(head);
        TrequoA11y.heading(head);
        card.addView(head);
        for (int i = 1; i < lines.size(); i++) {
            // The next step is the exhibit headline: serif hero,
            // visible words capped, full line spoken.
            TextView line = a.text(
                    visibleWords(lines.get(i), i == 1 ? 8 : 10),
                    i == 1 ? heroSpFor(lines.get(i),
                            a.getResources().getConfiguration().fontScale)
                            : TrequoTheme.TEXT_BODY,
                    i == 1 ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, i == 1);
            line.setContentDescription(lines.get(i));
            wholeWords(line);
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
        entrance(card, 0);
        if (!step.terminal()) {
            final String nextId = step.nextId;
            TextView go = TrequoUi.primaryButton(a,
                    visibleWords(a.getString(
                            R.string.glossary_next_open, nextId), 4),
                    () -> a.openLesson(nextId));
            go.setTag("lesson-next-step-cta");
            ExhibitRoom.exhibitCta(go, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            wholeWords(go);
            go.setContentDescription(a.getString(
                    R.string.glossary_next_talkback, nextId));
            a.body.addView(go);
            entrance(go, 40);
        } else {
            // Terminal routes as hairline exhibit rows, not pills:
            // labels, descriptions and handlers unchanged.
            TextView engines = TrequoUi.primaryButton(a,
                    visibleWords(a.getString(
                            R.string.engines_entry_short), 4),
                    () -> a.showPage("engines"));
            engines.setTag("lesson-next-step-engines");
            ExhibitRoom.exhibitCta(engines, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            wholeWords(engines);
            engines.setContentDescription(
                    a.getString(R.string.engines_entry_desc));
            a.body.addView(engines);
            entrance(engines, 40);
            TextView masterclasses = TrequoUi.primaryButton(a,
                    visibleWords(a.getString(
                            R.string.glossary_masterclasses), 4),
                    () -> a.showPage("masterclasses"));
            masterclasses.setTag("lesson-next-step-masterclasses");
            ExhibitRoom.exhibitCta(masterclasses, TrequoTheme.TEXT,
                    PremiumUi.HAIRLINE, false);
            wholeWords(masterclasses);
            masterclasses.setContentDescription(
                    a.getString(R.string.glossary_masterclasses_desc));
            a.body.addView(masterclasses);
            entrance(masterclasses, 80);
        }
        return true;
    }

    /** Visible words capped whole; full text stays in the content
     *  description. Pure, pinned. */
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

    /** DE compounds never break mid-word: long words step the hero
     *  size down (floor kept). Pure, pinned. */
    static float heroSpFor(String value, float fontScale) {
        int longest = 0;
        if (value != null) {
            for (String word : value.trim().split("\\s+")) {
                longest = Math.max(longest, word.length());
            }
        }
        float cap = longest > 18 ? 18f : longest > 14 ? 20f : 24f;
        float base = Math.max(18f, Math.min(24f, 32f / Math.max(0.5f, fontScale)));
        return Math.min(base, cap);
    }

    /** Whole-word wrapping only: no hyphenation, balanced lines. */
    private static void wholeWords(TextView view) {
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        view.setIncludeFontPadding(true);
    }

    /** Entrance/reveal pose moves (rise + settle) and rests exact;
     *  reduced motion unchanged. */
    private static void entrance(android.view.View view, long delayMs) {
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
}
