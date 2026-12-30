package com.pitchcraft.coach;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * The reader teach-back card (teach-back + quiz debrief lane, 12 Dec 2026), placed at the end
 * of the editorial article. 1 GUIDED (worked example + sentence starters, first teach-backs)
 * → 2 TRY ON MY OWN (starters fade to unaided) → 3 FEEDBACK (the deterministic rubric in
 * {@link TeachBack}, labelled as such, citing his own words).
 *
 * <p>Typed only: the reader has no voice path today and none is claimed. The Coach K challenge
 * is a separate labelled AI handoff — the prompt is shown in a selectable field to take to
 * Coach K; no reply is generated or faked here, because the reader has no Coach K endpoint.
 * A weak teach-back schedules one retrieval retry for tomorrow via {@link TeachBack#record};
 * a due retry for this lesson is named at the top of the card.
 */
final class TeachBackView {

    static final String TAG = "editorial.teachBack";

    private TeachBackView() {
    }

    static View create(Context c, JSONObject lesson, String lessonId, KeyValueStore store) {
        if (c == null || lesson == null || lessonId == null || lessonId.trim().isEmpty()
                || store == null) {
            return null;
        }
        final int ivory = EditorialReaderActivity.IVORY;
        final int dark = EditorialReaderActivity.DARK;
        final int accent = TrequoTheme.accent();
        int pad = TrequoTheme.space(c, 4);

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag(TAG);
        box.setPadding(pad, pad, pad, pad);
        // Square hairline cell (one-piece grammar; was a rounded plate).
        box.setBackground(TrequoUi.fill(c, dark, 0, PremiumUi.IVORY_20, 1));

        // Quiet label: sentence case, untracked, muted (was tracked
        // caps in accent; accent stays on the due-retry line below).
        TextView label = TrequoUi.text(c, PremiumUi.sentenceCase("TEACH IT BACK"),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        label.setLetterSpacing(0f);
        box.addView(label);

        int scaffold = TeachBack.scaffoldFor(TeachBack.count(store));
        TextView intro = TrequoUi.text(c,
                "Close the lesson in your head and teach the idea back in your own words — "
                        + "typed, from memory. " + TeachBack.scaffoldLabel(scaffold) + ".",
                15, ivory, false);
        intro.setLineSpacing(0f, 1.15f);
        intro.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
        box.addView(intro);

        long now = System.currentTimeMillis();
        if (!RetrievalRetry.dueForLesson(store, lessonId, now).isEmpty()) {
            TextView due = TrequoUi.text(c,
                    "A retrieval retry for this lesson is due now. Teaching it back today "
                            + "counts as a fresh first attempt.",
                    15, accent, true);
            due.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
            box.addView(due);
        }

        if (scaffold == TeachBack.GUIDED) {
            TextView example = TrequoUi.text(c, TeachBack.workedExample(), 14, ivory, false);
            example.setLineSpacing(0f, 1.15f);
            example.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
            box.addView(example);
        }
        if (scaffold != TeachBack.UNAIDED) {
            StringBuilder starters = new StringBuilder("Sentence starters:\n");
            for (String s : TeachBack.sentenceStarters()) starters.append("•  ").append(s).append('\n');
            TextView starterView = TrequoUi.text(c, starters.toString().trim(), 14, ivory, false);
            starterView.setLineSpacing(0f, 1.15f);
            starterView.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
            box.addView(starterView);
        }

        final EditText input = new EditText(c);
        input.setHint("Teach it back: the idea, why it works, one example, the cost, "
                + "and what you would coach.");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(4);
        input.setTextColor(ivory);
        input.setHintTextColor(TrequoTheme.TEXT_MUTED);
        input.setTypeface(TrequoType.body(c));
        input.setLetterSpacing(0f); // quiet type: no tracked body/hint
        input.setBackground(TrequoUi.fieldBackground(c, TrequoTheme.FIELD_FILL,
                TrequoTheme.FIELD_BORDER));
        int fieldPad = TrequoTheme.space(c, 3);
        input.setPadding(fieldPad, fieldPad, fieldPad, fieldPad);
        input.setContentDescription(input.getContext().getString(R.string.cd_your_teach_back));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, -2);
        inputParams.topMargin = TrequoTheme.space(c, 3);
        box.addView(input, inputParams);

        final TextView feedback = TrequoUi.text(c, "", 15, ivory, false);
        feedback.setLineSpacing(0f, 1.15f);
        feedback.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
        feedback.setVisibility(View.GONE);

        final EditText coachPrompt = new EditText(c);
        coachPrompt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        coachPrompt.setTextColor(ivory);
        coachPrompt.setTypeface(TrequoType.body(c));
        coachPrompt.setLetterSpacing(0f);
        coachPrompt.setBackground(TrequoUi.fieldBackground(c, TrequoTheme.FIELD_FILL,
                TrequoTheme.FIELD_BORDER));
        coachPrompt.setPadding(fieldPad, fieldPad, fieldPad, fieldPad);
        coachPrompt.setContentDescription("Coach K challenge prompt, AI judgement, "
                + "to take to Coach K");
        coachPrompt.setVisibility(View.GONE);
        LinearLayout.LayoutParams promptParams = new LinearLayout.LayoutParams(-1, -2);
        promptParams.topMargin = TrequoTheme.space(c, 3);

        final Button commit = TrequoUi.actionButton(new Button(c),
                "Commit teach-back", false, TrequoTheme.TEXT, () -> { });
        commit.setContentDescription(commit.getContext().getString(R.string.cd_commit_teach_back));
        commit.setMinHeight(Math.round(52 * c.getResources().getDisplayMetrics().density));
        LinearLayout.LayoutParams commitParams = new LinearLayout.LayoutParams(-1, -2);
        commitParams.topMargin = TrequoTheme.space(c, 3);
        commit.setOnClickListener(v -> {
            String text = input.getText() == null ? "" : input.getText().toString().trim();
            if (text.isEmpty()) {
                feedback.setText(feedback.getContext().getString(R.string.lint_b_teach_back_write_first));
                feedback.setVisibility(View.VISIBLE);
                return;
            }
            TeachBack.Result result = TeachBack.grade(lesson, lessonId, text, scaffold);
            long retryDue = TeachBack.record(store, text, result, System.currentTimeMillis());
            StringBuilder sb = new StringBuilder(result.feedback());
            if (retryDue > 0) {
                sb.append("\n").append(RetrievalRetry.scheduledLine(retryDue));
            } else if (retryDue < 0) {
                sb.append("\nThis teach-back could not be recorded on this device, so it is "
                        + "not in your portfolio evidence.");
            } else {
                sb.append("\nRecorded as portfolio evidence (teach-back "
                        + TeachBack.count(store) + " on this device).");
            }
            feedback.setText(sb.toString());
            feedback.setVisibility(View.VISIBLE);
            coachPrompt.setText(TeachBack.coachKPrompt(lesson, text, result));
            coachPrompt.setVisibility(View.VISIBLE);
            commit.setEnabled(false);
            input.setEnabled(false);
        });
        box.addView(commit, commitParams);
        box.addView(feedback);
        box.addView(coachPrompt, promptParams);
        return box;
    }
}
