package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * R2 replacement spread (12 Dec 2026), built from zero after the owner rejected the
 * rendered app as text-heavy/basic and then asked for a completely new app presentation.
 *
 * <p>This is not the old magazine layout patched: the legacy kicker/headline/standfirst
 * stack, segmented switch, concept card, analyst-note paragraphs, numbered text list and
 * check data table are deleted. The replacement is a broadcast feature built on R4
 * {@link PremiumUi}: ghost chapter numeral, 44sp feature headline, numbered chapter rail,
 * scene stage, cue deck and evidence scoreboards. Data, modes, listener actions, stored
 * evidence and honesty labels are unchanged.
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

    private void build() {
        addBack();
        addView(StudyReaderStage.featureHeader(context, spread.kicker, spread.headline,
                spread.standfirst, mode + 1));
        String[] labels = {string(R.string.spread_mode_understand),
                string(R.string.spread_mode_try), string(R.string.spread_mode_check)};
        addSpaced(StudyReaderStage.modeRail(context, labels, mode, listener::onSpreadMode),
                PremiumUi.BLOCK_GAP_DP, PremiumUi.SECTION_GAP_DP);
        if (mode == MagazineSpread.MODE_DO) buildDo();
        else if (mode == MagazineSpread.MODE_CHECK) buildCheck();
        else buildUnderstand();
    }

    private void addBack() {
        TextView back = TrequoUi.text(context, "←", 28, TrequoTheme.TEXT_MUTED, true);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription(string(R.string.spread_back));
        back.setClickable(true);
        TrequoA11y.buttonRole(back);
        back.setFocusable(true);
        back.setOnClickListener(v -> listener.onSpreadBack());
        addView(back, new LinearLayout.LayoutParams(PremiumUi.dp(context, PremiumUi.TOUCH_DP), PremiumUi.dp(context, PremiumUi.TOUCH_DP)));
    }

    private void buildUnderstand() {
        if (spread.heroVisualSpec != null && ConceptVisualView.validate(spread.heroVisualSpec) == null) {
            ConceptVisualView visual = new ConceptVisualView(context);
            if (visual.setSpec(spread.heroVisualSpec)) {
                addSpaced(StudyReaderStage.sceneStage(context, 1, 1, spread.headline, visual, 400),
                        0, PremiumUi.BLOCK_GAP_DP);
                String citation = LearnHubText.visualCitation(spread.heroVisualSpec);
                if (!citation.isEmpty()) {
                    addView(StudyReaderStage.detail(context, string(R.string.spread_source), citation, citation, false));
                }
            }
        }
        if (!spread.pullQuote.isEmpty()) {
            LinearLayout quote = new LinearLayout(context);
            quote.setOrientation(VERTICAL);
            quote.setPadding(PremiumUi.dp(context, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(context, 24), PremiumUi.dp(context, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(context, 24));
            quote.setBackgroundColor(PremiumUi.DEEP);
            quote.addView(PremiumUi.kicker(context, string(R.string.spread_principle)));
            TextView q = TrequoUi.text(context, StudyReaderStage.shortCaption(spread.pullQuote),
                    PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
            q.setTypeface(EditorialUi.display(context));
            q.setLineSpacing(0, 1.02f);
            q.setContentDescription(spread.pullQuote);
            LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, -2);
            qp.topMargin = PremiumUi.dp(context, 12);
            quote.addView(q, qp);
            if (!spread.pullQuoteAttribution.isEmpty()) {
                TextView attr = PremiumUi.kicker(context, spread.pullQuoteAttribution);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
                ap.topMargin = PremiumUi.dp(context, 16);
                quote.addView(attr, ap);
            }
            addSpaced(quote, PremiumUi.BLOCK_GAP_DP, PremiumUi.BLOCK_GAP_DP);
            if (StudyReaderStage.wordCount(spread.pullQuote) > 12) {
                addView(StudyReaderStage.detail(context, string(R.string.spread_full_quote), spread.pullQuote,
                        spread.pullQuote, false));
            }
        }
        for (MagazineSpread.Note note : spread.analystNotes) {
            addView(StudyReaderStage.detail(context,
                    string(R.string.spread_note_marker) + " · " + note.label,
                    note.text, note.text, false));
        }
    }

    private void buildDo() {
        addView(PremiumUi.sectionHead(context, "02", string(R.string.spread_try_this)));
        if (spread.tryThis.isEmpty()) {
            addView(StudyReaderStage.detail(context, string(R.string.spread_try_label),
                    string(R.string.spread_try_empty), string(R.string.spread_try_empty), true));
            return;
        }
        addView(StudyReaderStage.cueDeck(context, spread.tryThis));
        TextView action = TrequoUi.primaryButton(context, string(R.string.spread_take_to_practice),
                () -> listener.onSpreadTakeToPractice());
        action.setContentDescription(string(R.string.spread_take_to_practice));
        action.setMinHeight(PremiumUi.dp(context, PremiumUi.TOUCH_DP));
        addSpaced(action, PremiumUi.SECTION_GAP_DP, 0);
    }

    private void buildCheck() {
        addView(PremiumUi.sectionHead(context, "03", string(R.string.spread_check_yourself)));
        addSpaced(StudyReaderStage.scoreboard(context, string(R.string.spread_assessment),
                check.hasQuiz ? check.quizRight : 0, Math.max(1, check.quizTotal),
                check.hasQuiz ? "" : string(R.string.spread_not_taken)),
                0, PremiumUi.BLOCK_GAP_DP);
        if (check.principle.isEmpty()) {
            addView(StudyReaderStage.detail(context, string(R.string.spread_transfer),
                    string(R.string.spread_no_transfer), string(R.string.spread_no_transfer), false));
        } else {
            String state = check.transferred
                    ? string(R.string.spread_transferred, check.principle)
                    : string(R.string.spread_not_transferred, check.principle);
            addSpaced(StudyReaderStage.scoreboard(context, string(R.string.spread_transfer),
                    check.transferPasses, TransferProtocol.PASSES_TO_TRANSFER,
                    state + " · " + string(R.string.spread_first_attempt_passes)),
                    0, PremiumUi.BLOCK_GAP_DP);
            addView(PremiumUi.evidenceDots(context, check.transferPasses,
                    TransferProtocol.PASSES_TO_TRANSFER, string(R.string.spread_transfer_evidence)));
            addView(StudyReaderStage.detail(context, string(R.string.spread_first_attempt),
                    string(R.string.spread_first_attempt_note),
                    string(R.string.spread_first_attempt_note), false));
            TextView action = TrequoUi.primaryButton(context,
                    check.hasNextTransferItem
                            ? (check.nextItemAttempted ? string(R.string.spread_review_transfer)
                                    : string(R.string.spread_start_transfer))
                            : string(R.string.spread_transfer_done),
                    () -> listener.onSpreadOpenTransferCheck());
            action.setContentDescription(action.getText());
            action.setEnabled(check.hasNextTransferItem);
            action.setAlpha(check.hasNextTransferItem ? 1f : .55f);
            action.setMinHeight(PremiumUi.dp(context, PremiumUi.TOUCH_DP));
            addSpaced(action, PremiumUi.SECTION_GAP_DP, PremiumUi.BLOCK_GAP_DP);
        }
        TextView retake = TrequoUi.secondaryButton(context, string(R.string.spread_retake_assessment),
                () -> listener.onSpreadRetakeAssessment());
        retake.setContentDescription(string(R.string.spread_retake_assessment));
        retake.setMinHeight(PremiumUi.dp(context, PremiumUi.TOUCH_DP));
        addSpaced(retake, PremiumUi.BLOCK_GAP_DP, 0);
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
