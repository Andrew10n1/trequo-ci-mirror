package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Inline knowledge checks for the Editorial reader, taken from the lesson's own quiz questions (no new content).
 * Up to three questions appear after paragraphs 1, 3 and 5; a question shows once, its answer is stored by the reader.
 */
final class ReaderQuizChecks implements KnowledgeCheckHook {
    static final String TAG = "editorial.knowledgeCheck";
    private volatile CurriculumRepository curriculum;

    ReaderQuizChecks(Context c) {
        // Bugscan lane 2 (P1 ANR): constructed on the main thread, so never
        // parse here. A cold parse loads async; checks appear once it lands
        // (createCheck returns null until then — no check, never a block).
        curriculum = CurriculumLoader.peek();
        if (curriculum == null) {
            CurriculumLoader.loadAsync(c, new CurriculumLoader.Callback() {
                @Override public void onReady(CurriculumRepository repo) { curriculum = repo; }
                @Override public void onError(Throwable error) { /* no curriculum, so no inline checks */ }
            });
        }
    }

    /** Which quiz question follows this paragraph, or -1. Paragraph 1, 3, 5 map to questions 0, 1, 2. */
    static int questionFor(int paragraph) {
        if (paragraph < 1 || paragraph > 5 || paragraph % 2 == 0) return -1;
        return paragraph / 2;
    }

    @Override public View createCheck(Context c, String lessonId, int afterParagraphIndex, AnswerSink sink) {
        int q = questionFor(afterParagraphIndex);
        if (q < 0) return null;
        JSONObject lesson = curriculum == null ? null : curriculum.lesson(lessonId);
        JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
        JSONObject item = quiz == null ? null : quiz.optJSONObject(q);
        if (item == null) return null;
        JSONArray opts = item.optJSONArray("opts");
        int correct = item.optInt("correct", -1);
        if (!validItem(item, opts, correct)) return null;
        final String checkId = "q" + q;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag(TAG);
        final int dark = EditorialReaderActivity.DARK, ivory = EditorialReaderActivity.IVORY;
        final int accent = TrequoTheme.accent();
        int pad = TrequoTheme.space(c, 4);
        box.setPadding(pad, pad, pad, pad);
        // Square hairline cell (one-piece grammar; was a rounded plate).
        box.setBackground(TrequoUi.fill(c, dark, 0, PremiumUi.IVORY_20, 1));
        // DE parity + difficulty band (derived default, honesty label as
        // content description — same contract as the lesson quiz in LearnHub).
        int band = QuizDifficulty.of(item, null);
        // Quiet label: sentence case, untracked (was tracked caps).
        TextView label = TrequoUi.text(c, PremiumUi.sentenceCase(
                checkLabel(MetricExplainerView.german()))
                + " · " + QuizDifficulty.bandLabel(band),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        label.setContentDescription(QuizDifficulty.LABEL);
        label.setLetterSpacing(0f);
        box.addView(label);
        // One question, huge type (ui-redesign-d): the question is the
        // screen, options are quiet hairline rows under it.
        TextView question = TrequoUi.text(c, item.optString("q"),
                questionSp(c.getResources().getConfiguration().fontScale), ivory, false);
        question.setTypeface(TrequoType.display(c));
        question.setLineSpacing(0f, 1.08f);
        question.setIncludeFontPadding(true);
        question.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        box.addView(question);
        final TextView result = TrequoUi.text(c, "", 15, ivory, false);
        result.setTypeface(TrequoType.body(c), Typeface.ITALIC);
        result.setLineSpacing(0f, 1.08f);
        result.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
        result.setVisibility(View.GONE);
        final boolean[] done = {sink.isAnswered(checkId)};
        final TextView[] marks = new TextView[opts.length()];
        final TextView[] rows = new TextView[opts.length()];
        for (int i = 0; i < opts.length(); i++) {
            final int choice = i;
            LinearLayout line = new LinearLayout(c);
            line.setOrientation(LinearLayout.HORIZONTAL);
            // Top-aligned so the letter sits on the option's first
            // baseline at every fontScale (XL rows wrapped to 3 lines
            // and centre gravity floated the letter mid-row).
            line.setGravity(android.view.Gravity.TOP);
            line.setMinimumHeight(Math.round(52 * c.getResources().getDisplayMetrics().density));
            line.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
            View rule = new View(c);
            rule.setBackgroundColor(PremiumUi.IVORY_20);
            box.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(c.getResources().getDisplayMetrics().density))));
            TextView letter = TrequoUi.text(c, String.valueOf((char) ('A' + i)), 17, TrequoTheme.TEXT_MUTED, true);
            letter.setTypeface(TrequoType.display(c));
            letter.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            letter.setIncludeFontPadding(true);
            marks[i] = letter;
            line.addView(letter, new LinearLayout.LayoutParams(TrequoTheme.space(c, 7), -2));
            TextView option = TrequoUi.text(c, opts.optString(i), 17, ivory, false);
            option.setLineSpacing(0f, 1.18f);
            option.setIncludeFontPadding(true);
            rows[i] = option;
            line.addView(option, new LinearLayout.LayoutParams(0, -2, 1f));
            line.setClickable(true);
            TrequoA11y.buttonRole(line);
            line.setFocusable(true);
            line.setContentDescription((char) ('A' + i) + ". " + opts.optString(i));
            View.OnClickListener pick = v -> {
                if (done[0]) return;
                done[0] = true;
                boolean right = choice == correct;
                sink.onAnswered(checkId, right);
                reveal(marks, rows, correct, choice, accent);
                // Quiz debrief (12 Dec 2026): the inline check gets the same debrief as the
                // lesson quiz — misconception named (authored labelled, generic labelled,
                // never invented), correct reasoning after commit. No confidence tap or
                // retry here: the inline check is a reading check, the lesson quiz owns those.
                QuizDebrief.Debrief debrief = QuizDebrief.debrief(item, choice, 0, null,
                        MetricExplainerView.german());
                if (debrief == null) {
                    result.setText(right
                            ? result.getContext().getString(R.string.lint_b_quiz_correct_why,
                                    item.optString("why"))
                            : result.getContext().getString(R.string.lint_b_quiz_not_this_one,
                                    opts.optString(correct), item.optString("why")));
                } else {
                    StringBuilder sb = new StringBuilder(debrief.headline);
                    for (String debriefLine : debrief.lines) sb.append("\n").append(debriefLine);
                    result.setText(sb.toString());
                }
                result.setVisibility(View.VISIBLE);
            };
            line.setOnClickListener(pick);
            option.setOnClickListener(pick);
            box.addView(line, new LinearLayout.LayoutParams(-1, -2));
        }
        if (done[0]) {
            reveal(marks, rows, correct, -1, accent);
            result.setText(result.getContext().getString(R.string.lint_b_quiz_answered_earlier,
                        opts.optString(correct), item.optString("why")));
            result.setVisibility(View.VISIBLE);
        }
        box.addView(result);
        return box;
    }

    /** Question size: 28sp at 1.0x, capped so XL never clips or
     *  pushes every option off-screen. Pure, pinned. */
    static float questionSp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.max(22f, Math.min(28f, 44f / scale));
    }

    static String checkLabel(boolean german) {
        return german ? "PR\u00dcFE DICH SELBST" : "CHECK YOURSELF";
    }

    /** A check with a blank or duplicated option can never be answered fairly — show none. */
    static boolean validItem(JSONObject item, JSONArray opts, int correct) {
        if (item == null || opts == null || opts.length() < 2
                || correct < 0 || correct >= opts.length()
                || item.optString("q").trim().isEmpty()) return false;
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < opts.length(); i++) {
            String opt = opts.optString(i, "").trim();
            if (opt.isEmpty() || !seen.add(opt.toLowerCase(java.util.Locale.ROOT))) return false;
        }
        return true;
    }

    /** After answering: a tick on the correct line, a cross on a wrong pick, the other lines dim. Colour is never the only cue. */
    private static void reveal(TextView[] marks, TextView[] rows, int correct, int chosen, int accent) {
        for (int i = 0; i < marks.length; i++) {
            if (i == correct) {
                marks[i].setText(marks[i].getContext().getString(R.string.lint_b_mark_correct));
                // Verdict in words + cream: gold is the way-on only,
                // never the correct-answer state.
                marks[i].setTextColor(PremiumUi.CREAM);
                rows[i].setTypeface(rows[i].getTypeface(), Typeface.BOLD);
            } else if (i == chosen) {
                marks[i].setText(marks[i].getContext().getString(R.string.lint_b_mark_wrong));
                marks[i].setTextColor(PremiumUi.QUIZ_MISS);
            } else {
                marks[i].setTextColor(PremiumUi.QUIZ_IDLE_MARK);
                rows[i].setTextColor(PremiumUi.QUIZ_IDLE_ROW);
            }
        }
    }
}
