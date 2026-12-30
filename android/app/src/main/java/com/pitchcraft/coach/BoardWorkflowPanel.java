package com.pitchcraft.coach;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Coaching workflow for a board scenario (Trequo spec 12: Problem, Objective, Setup, Solution, Simulation, Explanation,
 * Vulnerabilities, Alternatives). Each stage is optional free text stored with the scenario by PitchBoardView; Simulation is
 * the phase playback. The panel only edits text and never judges it.
 * Hub hook: add view() under the board, and call refresh() from the board change listener so a loaded scenario shows its text.
 *
 * Honesty/accessibility: every field carries its stage name as content description and label (the hint alone
 * disappears once text exists), the 600-character cap is stated before it silently truncates, and a live
 * progress line names how many stages are written and which empty stage is next. Copy is EN/DE resources;
 * the stored keys and the exported stage names in PitchBoardView are unchanged.
 */
final class BoardWorkflowPanel {
    /** Counter appears once the cap is close enough to matter, not on every empty field. */
    private static final int COUNTER_FROM = PitchBoardView.WORKFLOW_MAX - 100;

    private static final int[] STAGE_LABELS = {
            R.string.board_workflow_stage_problem, R.string.board_workflow_stage_objective,
            R.string.board_workflow_stage_setup, R.string.board_workflow_stage_solution,
            R.string.board_workflow_stage_explanation, R.string.board_workflow_stage_vulnerabilities,
            R.string.board_workflow_stage_alternatives};
    private static final int[] STAGE_HINTS = {
            R.string.board_workflow_hint_problem, R.string.board_workflow_hint_objective,
            R.string.board_workflow_hint_setup, R.string.board_workflow_hint_solution,
            R.string.board_workflow_hint_explanation, R.string.board_workflow_hint_vulnerabilities,
            R.string.board_workflow_hint_alternatives};

    private final Context context;
    private final PitchBoardView board;
    private final LinearLayout root;
    private final List<EditText> fields = new ArrayList<>();
    private final List<TextView> counters = new ArrayList<>();
    private final List<TextView> stageNums = new ArrayList<>();
    private final List<String> stageLabels = new ArrayList<>();
    private final boolean[] capAnnounced =
            new boolean[PitchBoardView.WORKFLOW_STAGES.length];
    private final TextView progress;
    private boolean refreshing;

    BoardWorkflowPanel(Context context, PitchBoardView board) {
        this.context = context;
        this.board = board;
        this.root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        View rule = new View(context);
        rule.setBackgroundColor(ProToolUi.hairline());
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(context, 1)));
        ruleLp.setMargins(0, PremiumUi.dp(context, 16), 0, PremiumUi.dp(context, 12));
        root.addView(rule, ruleLp);
        // Board5: workflow is room 09 of the one board index
        // (08 Coach K before it, 10 Analyse after), not a
        // second exhibit with its own title scale. Stages
        // are 9.1-9.7 under it, never a restarted 01-07.
        root.addView(BoardExhibit.sectionHead(context, "09",
                context.getString(R.string.board_workflow_title)));
        TextView subtitle = captionText(context.getString(R.string.board_workflow_subtitle));
        subtitle.setPadding(PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP),
                subtitle.getPaddingTop(), 0, subtitle.getPaddingBottom());
        BoardExhibit.caption(subtitle, TrequoTheme.TEXT_MUTED, 13);
        root.addView(subtitle);
        progress = TrequoA11y.liveRegion(captionText(""));
        progress.setPadding(PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP),
                progress.getPaddingTop(), 0, progress.getPaddingBottom());
        progress.setTag("board-workflow-progress");
        // Caption, not bold sans (board8): the live
        // progress line speaks the wall-label grammar;
        // words and live region unchanged.
        BoardExhibit.caption(progress, TrequoTheme.TEXT_SECONDARY, 13);
        root.addView(progress);
        for (int i = 0; i < PitchBoardView.WORKFLOW_STAGES.length; i++) {
            String[] stage = PitchBoardView.WORKFLOW_STAGES[i];
            String label = context.getString(STAGE_LABELS[i]);
            // Stage sub-index 9.1-9.7: muted numeral,
            // cream serif stage words, hairline above. The
            // label view itself stays the field's labelFor.
            LinearLayout stageHead = new LinearLayout(context);
            stageHead.setOrientation(LinearLayout.HORIZONTAL);
            stageHead.setGravity(android.view.Gravity.CENTER_VERTICAL);
            stageHead.setBackground(BoardExhibit.hairlineTop(context));
            stageHead.setPadding(0, PremiumUi.dp(context, 12), 0,
                    PremiumUi.dp(context, 4));
            TextView stageNum = BoardExhibit.numeral(context,
                    "9." + (i + 1));
            stageNum.setTag("board-workflow-index-" + stage[0]);
            stageNums.add(stageNum);
            stageLabels.add(label);
            stageHead.addView(stageNum, new LinearLayout.LayoutParams(
                    PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP), -2));
            TextView stageLabel = new TextView(context);
            stageLabel.setText(PremiumUi.sentenceCase(label));
            // 19dp DIP cap (board8), as the sheet rows:
            // stage words (Verletzlichkeiten) shrink whole
            // at 320/XL/DE instead of doubling in SP.
            BoardExhibit.caption(stageLabel, PremiumUi.CREAM, 19);
            stageLabel.setAllCaps(false);
            stageLabel.setLetterSpacing(0f);
            stageHead.addView(stageLabel,
                    new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(-1, -2);
            labelLp.setMargins(0, PremiumUi.dp(context, i == 0 ? 8 : 16), 0, 0);
            root.addView(stageHead, labelLp);
            if ("solution".equals(stage[0])) {
                TextView simulation = captionText(
                        context.getString(R.string.board_workflow_simulation));
                simulation.setPadding(
                        PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP),
                        simulation.getPaddingTop(), 0,
                        simulation.getPaddingBottom());
                BoardExhibit.caption(simulation, TrequoTheme.TEXT_MUTED, 13);
                root.addView(simulation);
            }
            final String key = stage[0];
            final int index = i;
            EditText field = new EditText(context);
            field.setId(View.generateViewId());
            stageLabel.setLabelFor(field.getId());
            field.setContentDescription(label);
            field.setTag("board-workflow-" + key);
            ActivityStage.styleInput(field);
            // Writing line, not a boxed well (board11):
            // one DIP serif voice via BoardExhibit, so
            // hint and typed words hold beside the capped
            // stage label at 320/XL/DE instead of doubling
            // in SP. The seven filled input boxes were the
            // scroll-end form grammar breaking the exhibit
            // room (rd-big-board-end at 349eeb4e).
            BoardExhibit.writingField(field);
            field.setPadding(PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP),
                    PremiumUi.dp(context, 8), 0, PremiumUi.dp(context, 12));
            field.setMinHeight(PremiumUi.dp(context, BoardExhibit.FIELD_MIN_DP));
            field.setHint(context.getString(STAGE_HINTS[i]));
            // Stage head is a doorway to its writing line
            // (board16): numeral + stage word were dead
            // ground above the field they name. Touching
            // the head focuses the field at its end; the
            // field keeps its labelFor/content description
            // as the single spoken stop, EN+DE unchanged.
            stageHead.setTag("board-workflow-head-" + key);
            final LinearLayout headRow = stageHead;
            BoardExhibit.doorway(headRow, () -> {
                field.requestFocus();
                field.setSelection(field.getText().length());
            });
            field.setMinLines(2);
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PitchBoardView.WORKFLOW_MAX)});
            field.setText(board.workflowText(key));
            TextView counter = captionText("");
            counter.setPadding(PremiumUi.dp(context, BoardExhibit.INDEX_NUMERAL_COL_DP),
                    counter.getPaddingTop(), 0, counter.getPaddingBottom());
            counter.setTag("board-workflow-counter-" + key);
            BoardExhibit.caption(counter, TrequoTheme.TEXT_MUTED, 12);
            field.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable s) {
                    if (!refreshing) board.setWorkflowText(key, s.toString());
                    updateCounter(index);
                    updateProgress();
                }
            });
            fields.add(field);
            counters.add(counter);
            root.addView(field);
            root.addView(counter);
            updateCounter(i);
        }
        updateProgress();
    }

    LinearLayout view() {
        return root;
    }

    /** Reloads the fields from the board, for example after a scenario was loaded or reset. */
    void refresh() {
        refreshing = true;
        try {
            for (int i = 0; i < fields.size(); i++) {
                String text = board.workflowText(PitchBoardView.WORKFLOW_STAGES[i][0]);
                if (!fields.get(i).getText().toString().equals(text)) fields.get(i).setText(text);
                updateCounter(i);
            }
        } finally {
            refreshing = false;
        }
        updateProgress();
    }

    /** States the cap before the length filter silently drops text; warns in words at the cap. */
    private void updateCounter(int index) {
        int length = fields.get(index).getText().length();
        TextView counter = counters.get(index);
        if (length >= PitchBoardView.WORKFLOW_MAX) {
            counter.setText(context.getResources().getQuantityString(R.plurals.board_workflow_limit,
                    PitchBoardView.WORKFLOW_MAX, PitchBoardView.WORKFLOW_MAX));
            counter.setTextColor(TrequoTheme.WARNING);
            counter.setVisibility(View.VISIBLE);
            // The cap truncates silently while typing
            // (board17): say it once, when it is reached,
            // instead of leaving it as a caption a
            // TalkBack writer may never revisit. The
            // counter itself stays a quiet caption, so
            // 500-600 does not chatter on every key.
            if (!capAnnounced[index]
                    && counter.isAttachedToWindow()) {
                capAnnounced[index] = true;
                TrequoA11y.announce(counter, counter.getText());
            }
        } else if (length >= COUNTER_FROM) {
            capAnnounced[index] = false;
            counter.setText(context.getResources().getQuantityString(R.plurals.board_workflow_counter,
                    length, length, PitchBoardView.WORKFLOW_MAX));
            counter.setTextColor(TrequoTheme.TEXT_MUTED);
            counter.setVisibility(View.VISIBLE);
        } else {
            capAnnounced[index] = false;
            counter.setText("");
            counter.setVisibility(View.GONE);
        }
    }

    /** Written-stage count plus the next empty stage, so the panel is never a silent dead end. */
    private void updateProgress() {
        int written = 0;
        String nextEmpty = null;
        for (int i = 0; i < fields.size(); i++) {
            boolean empty = fields.get(i).getText()
                    .toString().trim().isEmpty();
            // Written state in the index itself (board17):
            // the progress line counted stages, but each
            // 9.x head looked identical written or empty,
            // so finding the gaps meant reading every
            // field. A written stage's numeral turns
            // cream (empty stays muted, gold never), and
            // the field speaks its state after its name,
            // EN+DE, one stop as before.
            if (i < stageNums.size()) {
                stageNums.get(i).setTextColor(empty
                        ? ProToolUi.muted() : PremiumUi.CREAM);
            }
            if (i < stageLabels.size()) {
                fields.get(i).setContentDescription(
                        stageLabels.get(i) + ", "
                        + BoardExhibit.word(context,
                                empty ? "empty" : "written",
                                empty ? "leer"
                                        : "ausgef\u00fcllt"));
            }
            if (empty) {
                if (nextEmpty == null) nextEmpty = context.getString(STAGE_LABELS[i]);
            } else {
                written++;
            }
        }
        if (written == 0) {
            progress.setText(R.string.board_workflow_progress_none);
        } else if (nextEmpty == null) {
            progress.setText(context.getResources().getQuantityString(R.plurals.board_workflow_progress_all,
                    fields.size(), fields.size()));
        } else {
            progress.setText(context.getResources().getQuantityString(R.plurals.board_workflow_progress_some,
                    written, written, fields.size(), nextEmpty));
        }
    }

    /** Caption seed (board9): the panel's last sans
     *  factory (bold progress, SP sizes) is gone; every
     *  quiet word starts as a bare view and caption()
     *  gives it the wall-label grammar at its call site.
     *  Padding rhythm unchanged. */
    private TextView captionText(String value) {
        TextView t = new TextView(context);
        t.setText(value);
        int p = Math.round(context.getResources()
                .getDisplayMetrics().density * 4);
        t.setPadding(0, p, 0, p / 2);
        return t;
    }
}
