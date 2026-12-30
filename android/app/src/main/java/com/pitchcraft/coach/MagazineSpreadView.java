package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

/**
 * Lesson spread as one exhibit room (Lesson7, 2026-12-30): the
 * Understand / Do / Check modes join entry/stage/decide/apply/
 * quiz/result/transfer in the family genre -- muted kicker, huge
 * serif headline, square hairline plaques on the room ground,
 * numbered indexes, hairline ways on with the gold arrow once
 * per screen. The broadcast grammar is deleted from this surface:
 * ghost numeral, gold kicker/rule, mode rail with gold underline,
 * cue deck drawers, pitch-backdrop scoreboards with condensed
 * numerals and segmented progress, evidence dots, section heads
 * and primary/secondary button slabs. Modes, listener actions,
 * stored evidence, honesty labels and every authored word are
 * unchanged; only the grammar carrying them is new.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class MagazineSpreadView extends LinearLayout {

    interface Listener {
        void onSpreadBack();
        void onSpreadMode(int mode);
        void onSpreadTakeToPractice();
        void onSpreadRetakeAssessment();
        void onSpreadOpenTransferCheck();
    }

    static final class CheckState {
        int quizRight;
        int quizTotal;
        boolean hasQuiz;
        String principle = "";
        int transferPasses;
        int transferFirstAttempts;
        boolean transferred;
        boolean hasNextTransferItem;
        boolean nextItemAttempted;
    }

    private final Context context;
    private final MagazineSpread.Spread spread;
    private final CheckState check;
    private final int mode;
    private final Listener listener;

    MagazineSpreadView(Context context, MagazineSpread.Spread spread, CheckState check,
                       int mode, Listener listener) {
        super(context);
        this.context = context;
        this.spread = spread;
        this.check = check == null ? new CheckState() : check;
        this.mode = mode;
        this.listener = listener;
        setOrientation(VERTICAL);
        setPadding(0, 0, 0, PremiumUi.dp(context, PremiumUi.SECTION_GAP_DP));
        build();
    }

    private boolean german() { return AppLanguage.german(context); }

    private void build() {
        addBack();
        addHeader();
        String[] labels = {string(R.string.spread_mode_understand),
                string(R.string.spread_mode_try), string(R.string.spread_mode_check)};
        addSpaced(modeIndex(labels), PremiumUi.BLOCK_GAP_DP,
                PremiumUi.SECTION_GAP_DP);
        if (mode == MagazineSpread.MODE_DO) buildDo();
        else if (mode == MagazineSpread.MODE_CHECK) buildCheck();
        else buildUnderstand();
    }

    /** Back in words, never an arrow alone. */
    private void addBack() {
        TextView back = TrequoUi.text(context,
                "\u2190  " + string(R.string.spread_back),
                16, TrequoTheme.TEXT_MUTED, false);
        back.setTag("lesson-spread-back");
        back.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        back.setMinimumHeight(PremiumUi.dp(context, 56));
        back.setContentDescription(string(R.string.spread_back));
        back.setClickable(true);
        TrequoA11y.buttonRole(back);
        back.setFocusable(true);
        back.setOnClickListener(v -> listener.onSpreadBack());
        addView(back, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Room header: muted kicker, serif headline wrapping whole at
     *  411/320/XL/320-DE, quiet standfirst in full words, short
     *  hairline rule. No ghost numeral, no gold. */
    private void addHeader() {
        LinearLayout header = MockUi.col(context);
        header.setTag("lesson-spread-header");
        if (!spread.kicker.trim().isEmpty()) {
            header.addView(MockUi.kicker(context, spread.kicker,
                    TrequoTheme.TEXT_MUTED));
        }
        TextView head = MockUi.disp(context, spread.headline, 40,
                TrequoTheme.TEXT);
        head.setTag("lesson-spread-headline");
        ExhibitRoom.exhibitHeadline(head, 40);
        head.setPadding(0, PremiumUi.dp(context, 10), 0, 0);
        TrequoA11y.heading(head);
        header.addView(head);
        if (!spread.standfirst.trim().isEmpty()
                && !spread.standfirst.trim().equals(spread.headline.trim())) {
            TextView stand = TrequoUi.text(context, spread.standfirst,
                    17, TrequoTheme.TEXT_SECONDARY, false);
            stand.setLineSpacing(0f, 1.3f);
            stand.setPadding(0, PremiumUi.dp(context, 10),
                    PremiumUi.dp(context, 8), 0);
            header.addView(stand, new LinearLayout.LayoutParams(-1, -2));
        }
        header.addView(rule(40, 2, 14, 6));
        addView(header, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Modes as a numbered exhibit index in one plaque, selection
     *  in words, not a rail with a gold underline. */
    private View modeIndex(String[] labels) {
        LinearLayout index = plaque("lesson-spread-modes");
        for (int i = 0; i < labels.length; i++) {
            if (i > 0) index.addView(rule(-1, 1, 0, 0));
            final int selectedMode = i;
            boolean selected = i == mode;
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(context, 56));
            row.setTag("lesson-spread-mode-" + i);
            TextView numeral = TrequoUi.text(context,
                    String.format(Locale.ROOT, "%02d", i + 1), 14,
                    TrequoTheme.TEXT_MUTED, false);
            numeral.setMinWidth(PremiumUi.dp(context, 40));
            numeral.setMinimumWidth(PremiumUi.dp(context, 40));
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout copy = MockUi.col(context);
            TextView name = TrequoUi.text(context, labels[i], 17,
                    selected ? TrequoTheme.TEXT
                            : TrequoTheme.TEXT_SECONDARY, false);
            name.setTypeface(TrequoType.headlineUpright(context));
            copy.addView(name);
            if (selected) {
                copy.addView(TrequoUi.text(context,
                        german() ? "Ausgew\u00e4hlt" : "Selected", 13,
                        TrequoTheme.TEXT_MUTED, false));
            }
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setContentDescription(labels[i]
                    + (selected ? ", selected" : ""));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setOnClickListener(v -> listener.onSpreadMode(selectedMode));
            index.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        return index;
    }

    private void buildUnderstand() {
        if (spread.heroVisualSpec != null && ConceptVisualView.validate(spread.heroVisualSpec) == null) {
            ConceptVisualView visual = new ConceptVisualView(context);
            if (visual.setSpec(spread.heroVisualSpec)) {
                addSpaced(StudyReaderStage.sceneStage(context, 1, 1, spread.headline, visual, 400),
                        0, PremiumUi.BLOCK_GAP_DP);
                String citation = LearnHubText.visualCitation(spread.heroVisualSpec);
                if (!citation.isEmpty()) {
                    addSpaced(notePlaque("lesson-spread-source",
                            string(R.string.spread_source), citation),
                            0, PremiumUi.BLOCK_GAP_DP);
                }
            }
        }
        if (!spread.pullQuote.isEmpty()) {
            LinearLayout quote = plaque("lesson-spread-principle");
            quote.addView(MockUi.kicker(context,
                    string(R.string.spread_principle),
                    TrequoTheme.TEXT_MUTED));
            TextView q = TrequoUi.text(context,
                    StudyReaderStage.shortCaption(spread.pullQuote),
                    PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, false);
            q.setTypeface(TrequoType.headlineUpright(context));
            q.setLineSpacing(0f, 1.15f);
            q.setPadding(0, PremiumUi.dp(context, 10),
                    PremiumUi.dp(context, 8), PremiumUi.dp(context, 4));
            q.setContentDescription(spread.pullQuote);
            quote.addView(q, new LinearLayout.LayoutParams(-1, -2));
            if (!spread.pullQuoteAttribution.isEmpty()) {
                TextView attr = TrequoUi.text(context,
                        spread.pullQuoteAttribution, 14,
                        TrequoTheme.TEXT_MUTED, false);
                attr.setPadding(0, PremiumUi.dp(context, 8), 0,
                        PremiumUi.dp(context, 8));
                quote.addView(attr, new LinearLayout.LayoutParams(-1, -2));
            }
            addSpaced(quote, PremiumUi.BLOCK_GAP_DP, PremiumUi.BLOCK_GAP_DP);
            if (StudyReaderStage.wordCount(spread.pullQuote) > 12) {
                addSpaced(disclosure("lesson-spread-full-quote",
                        string(R.string.spread_full_quote), spread.pullQuote),
                        0, PremiumUi.BLOCK_GAP_DP);
            }
        }
        for (MagazineSpread.Note note : spread.analystNotes) {
            addSpaced(disclosure("lesson-spread-note",
                    string(R.string.spread_note_marker) + " \u00b7 " + note.label,
                    note.text), 0, PremiumUi.BLOCK_GAP_DP);
        }
    }

    private void buildDo() {
        addSectionHeader("02", string(R.string.spread_try_this),
                "lesson-spread-do-headline");
        if (spread.tryThis.isEmpty()) {
            addView(notePlaque("lesson-spread-try-empty",
                    string(R.string.spread_try_label),
                    string(R.string.spread_try_empty)));
            return;
        }
        // Cues in full words as a numbered index, never drawers the
        // learner must open one by one to read the task.
        LinearLayout cues = plaque("lesson-spread-cues");
        int shown = 0;
        for (int i = 0; i < spread.tryThis.size(); i++) {
            String cue = spread.tryThis.get(i) == null ? ""
                    : spread.tryThis.get(i).trim();
            if (cue.isEmpty()) continue;
            if (shown > 0) cues.addView(rule(-1, 1, 0, 0));
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(context, 56));
            row.setPadding(0, PremiumUi.dp(context, 10),
                    PremiumUi.dp(context, 4), PremiumUi.dp(context, 10));
            row.setTag("lesson-spread-cue-" + shown);
            TextView numeral = TrequoUi.text(context,
                    String.format(Locale.ROOT, "%02d", i + 1), 14,
                    TrequoTheme.TEXT_MUTED, false);
            numeral.setMinWidth(PremiumUi.dp(context, 40));
            numeral.setMinimumWidth(PremiumUi.dp(context, 40));
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(-2, -2));
            TextView words = TrequoUi.text(context, cue, 17,
                    TrequoTheme.TEXT, false);
            words.setTypeface(TrequoType.headlineUpright(context));
            words.setLineSpacing(0f, 1.25f);
            row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
            cues.addView(row, new LinearLayout.LayoutParams(-1, -2));
            shown++;
        }
        addView(cues, new LinearLayout.LayoutParams(-1, -2));
        TextView action = cta(string(R.string.spread_take_to_practice),
                "lesson-spread-practice", true,
                () -> listener.onSpreadTakeToPractice());
        addSpaced(action, PremiumUi.SECTION_GAP_DP, 0);
    }

    private void buildCheck() {
        addSectionHeader("03", string(R.string.spread_check_yourself),
                "lesson-spread-check-headline");
        addSpaced(scorePlaque("lesson-spread-assessment-score",
                string(R.string.spread_assessment),
                check.hasQuiz ? check.quizRight : 0,
                Math.max(1, check.quizTotal),
                check.hasQuiz ? "" : string(R.string.spread_not_taken)),
                0, PremiumUi.BLOCK_GAP_DP);
        if (check.principle.isEmpty()) {
            addView(notePlaque("lesson-spread-no-transfer",
                    string(R.string.spread_transfer),
                    string(R.string.spread_no_transfer)));
        } else {
            String state = check.transferred
                    ? string(R.string.spread_transferred, check.principle)
                    : string(R.string.spread_not_transferred, check.principle);
            addSpaced(scorePlaque("lesson-spread-transfer-score",
                    string(R.string.spread_transfer),
                    check.transferPasses, TransferProtocol.PASSES_TO_TRANSFER,
                    state + " \u00b7 " + string(R.string.spread_first_attempt_passes)),
                    0, PremiumUi.BLOCK_GAP_DP);
            TextView evidence = TrequoUi.text(context,
                    string(R.string.spread_transfer_evidence), 14,
                    TrequoTheme.TEXT_MUTED, false);
            evidence.setTag("lesson-spread-transfer-evidence");
            evidence.setLineSpacing(0f, 1.3f);
            evidence.setPadding(0, 0, PremiumUi.dp(context, 8),
                    PremiumUi.dp(context, 8));
            addView(evidence, new LinearLayout.LayoutParams(-1, -2));
            addSpaced(disclosure("lesson-spread-first-attempt",
                    string(R.string.spread_first_attempt),
                    string(R.string.spread_first_attempt_note)),
                    0, PremiumUi.BLOCK_GAP_DP);
            TextView action = cta(
                    check.hasNextTransferItem
                            ? (check.nextItemAttempted ? string(R.string.spread_review_transfer)
                                    : string(R.string.spread_start_transfer))
                            : string(R.string.spread_transfer_done),
                    "lesson-spread-transfer", true,
                    () -> listener.onSpreadOpenTransferCheck());
            action.setEnabled(check.hasNextTransferItem);
            action.setAlpha(check.hasNextTransferItem ? 1f : .55f);
            addSpaced(action, PremiumUi.SECTION_GAP_DP, PremiumUi.BLOCK_GAP_DP);
        }
        TextView retake = cta(string(R.string.spread_retake_assessment),
                "lesson-spread-retake", false,
                () -> listener.onSpreadRetakeAssessment());
        addSpaced(retake, PremiumUi.BLOCK_GAP_DP, 0);
    }

    /** Section header in the room grammar: muted numeral kicker,
     *  serif title, short hairline rule. */
    private void addSectionHeader(String numeral, String title, String tag) {
        addView(MockUi.kicker(context, numeral, TrequoTheme.TEXT_MUTED));
        TextView head = MockUi.disp(context, title, 30, TrequoTheme.TEXT);
        head.setTag(tag);
        ExhibitRoom.exhibitHeadline(head, 30);
        head.setPadding(0, PremiumUi.dp(context, 8), 0, 0);
        TrequoA11y.heading(head);
        addView(head);
        addView(rule(40, 2, 12, 12));
    }

    /** Evidence as a framed plaque: muted label, serif fraction in
     *  words, state in full (never ellipsised), one hairline
     *  segment per required pass. No pitch backdrop, no condensed
     *  scoreboard numerals, no gold. */
    private View scorePlaque(String tag, String label, int value,
                             int total, String state) {
        LinearLayout plaque = plaque(tag);
        plaque.addView(MockUi.kicker(context, label,
                TrequoTheme.TEXT_MUTED));
        TextView fraction = TrequoUi.text(context,
                value + " / " + total, 34, TrequoTheme.TEXT, false);
        fraction.setTypeface(TrequoType.headlineUpright(context));
        fraction.setFontFeatureSettings("tnum");
        fraction.setPadding(0, PremiumUi.dp(context, 8), 0, 0);
        plaque.addView(fraction, new LinearLayout.LayoutParams(-1, -2));
        if (state != null && !state.trim().isEmpty()) {
            TextView stateView = TrequoUi.text(context, state.trim(), 15,
                    TrequoTheme.TEXT_MUTED, false);
            stateView.setLineSpacing(0f, 1.3f);
            stateView.setPadding(0, PremiumUi.dp(context, 6),
                    PremiumUi.dp(context, 8), PremiumUi.dp(context, 4));
            plaque.addView(stateView, new LinearLayout.LayoutParams(-1, -2));
        }
        LinearLayout segments = new LinearLayout(context);
        segments.setOrientation(HORIZONTAL);
        segments.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int slots = Math.max(1, total);
        for (int i = 0; i < slots; i++) {
            View segment = new View(context);
            segment.setBackgroundColor(i < value
                    ? TrequoTheme.TEXT : PremiumUi.HAIRLINE);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    0, Math.max(1, PremiumUi.dp(context, 2)), 1f);
            if (i > 0) sp.leftMargin = PremiumUi.dp(context, 6);
            segments.addView(segment, sp);
        }
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(-1, -2);
        segLp.topMargin = PremiumUi.dp(context, 12);
        segLp.bottomMargin = PremiumUi.dp(context, 12);
        plaque.addView(segments, segLp);
        plaque.setContentDescription(label + ": " + value + " of " + total
                + (state == null || state.trim().isEmpty()
                        ? "" : ". " + state.trim()));
        return plaque;
    }

    /** Way-on: exhibit hairline CTA, 56dp floor, words visible,
     *  gold arrow only when gold=true (once per screen). */
    private TextView cta(String label, String tag, boolean gold,
                         Runnable action) {
        TextView cta = TrequoUi.primaryButton(context, label, action);
        cta.setTag(tag);
        ExhibitRoom.exhibitCta(cta, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, gold);
        cta.setContentDescription(label);
        return cta;
    }

    /** Square hairline plaque on the room ground. */
    private LinearLayout plaque(String tag) {
        LinearLayout plaque = MockUi.col(context);
        plaque.setTag(tag);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ExhibitRoom.GROUND);
        bg.setStroke(Math.max(1, PremiumUi.dp(context, 1)),
                PremiumUi.HAIRLINE);
        plaque.setBackground(bg);
        plaque.setPadding(PremiumUi.dp(context, 20),
                PremiumUi.dp(context, 8), PremiumUi.dp(context, 20),
                PremiumUi.dp(context, 8));
        return plaque;
    }

    /** Quiet fact plaque: muted kicker + words, copy verbatim. */
    private View notePlaque(String tag, String label, String copy) {
        LinearLayout plaque = plaque(tag);
        plaque.addView(MockUi.kicker(context, label,
                TrequoTheme.TEXT_MUTED));
        TextView body = TrequoUi.text(context, copy == null ? "" : copy,
                16, TrequoTheme.TEXT_SECONDARY, false);
        body.setLineSpacing(0f, 1.3f);
        body.setPadding(0, PremiumUi.dp(context, 8),
                PremiumUi.dp(context, 8), PremiumUi.dp(context, 12));
        plaque.addView(body, new LinearLayout.LayoutParams(-1, -2));
        return plaque;
    }

    /** Disclosure as exhibit plaque: muted title + quiet +/-,
     *  details hidden until tapped, TalkBack expand/collapse in
     *  words EN+DE. Gold stays on the way-on. */
    private View disclosure(String tag, String title, String value) {
        LinearLayout plaque = plaque(tag);
        LinearLayout heading = new LinearLayout(context);
        heading.setOrientation(HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(PremiumUi.dp(context, 56));
        TextView label = TrequoUi.text(context, title, 16,
                TrequoTheme.TEXT, false);
        label.setTypeface(TrequoType.headlineUpright(context));
        label.setLineSpacing(0f, 1.2f);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView toggle = TrequoUi.text(context, "+", 20,
                TrequoTheme.TEXT_MUTED, false);
        toggle.setGravity(Gravity.CENTER);
        toggle.setMinWidth(PremiumUi.dp(context, 48));
        toggle.setMinimumWidth(PremiumUi.dp(context, 48));
        toggle.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(toggle, new LinearLayout.LayoutParams(-2, -2));
        plaque.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        TextView details = TrequoUi.text(context,
                value == null ? "" : value, 16,
                TrequoTheme.TEXT_SECONDARY, false);
        details.setLineSpacing(0f, 1.3f);
        details.setPadding(0, PremiumUi.dp(context, 4),
                PremiumUi.dp(context, 8), PremiumUi.dp(context, 12));
        details.setVisibility(View.GONE);
        plaque.addView(details, new LinearLayout.LayoutParams(-1, -2));
        plaque.setContentDescription(title + (german()
                ? ". Tippen zum Ausklappen." : ". Tap to expand."));
        TrequoA11y.heading(plaque);
        plaque.setClickable(true);
        TrequoA11y.buttonRole(plaque);
        plaque.setFocusable(true);
        plaque.setOnClickListener(v -> {
            boolean open = details.getVisibility() != View.VISIBLE;
            details.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(open ? "\u2212" : "+");
            plaque.setContentDescription(title + (open
                    ? (german() ? ". Tippen zum Einklappen."
                            : ". Tap to collapse.")
                    : (german() ? ". Tippen zum Ausklappen."
                            : ". Tap to expand.")));
        });
        return plaque;
    }

    private View rule(int widthDp, int heightDp, int topDp, int bottomDp) {
        View rule = new View(context);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                widthDp < 0 ? -1 : PremiumUi.dp(context, widthDp),
                Math.max(1, PremiumUi.dp(context, heightDp)));
        lp.setMargins(0, PremiumUi.dp(context, topDp), 0,
                PremiumUi.dp(context, bottomDp));
        rule.setLayoutParams(lp);
        return rule;
    }

    private String string(int res) {
        return context.getString(res);
    }

    private String string(int res, Object... args) {
        return context.getString(res, args);
    }

    private void addSpaced(View child, int topDp, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(context, topDp);
        p.bottomMargin = PremiumUi.dp(context, bottomDp);
        addView(child, p);
    }

}
