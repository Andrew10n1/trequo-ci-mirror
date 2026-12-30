package com.pitchcraft.coach;

import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lane 6 (2026-12-22): graded artefact assignment + mastery map inside the
 * expanded track card (LearnTrackPanel), for every track — not only the four
 * licence-stage capstones. Artefact editor, rubric self-check (tap cycles
 * –/0/1/2/3, descriptor shown), computed grade, Coach K mentor-style
 * feedback through the existing endpoint, and the evidence map fusing quiz
 * retrieval, predict self-assessment and the artefact grade for this track's
 * lessons.
 *
 * <p>Exhibit plaque room (Learn4 whole-family redesign,
 * 2026-12-30, base 5aa46c44): this panel was the last generic
 * shared chrome inside the expanded track — shared disclosure,
 * boxed rubric buttons, boxed save/Coach K buttons and a boxed
 * editor under Learn3's plaque structure rows. It now speaks
 * the same grammar: shared plaque disclosures, display grade
 * statement, unboxed editor on a hairline, rubric criteria as
 * 56dp plaque rows, save/Coach K as plaque actions, no gold
 * below the hero frame. Artefact, rubric cycle, grade, Coach K
 * prompt/send-on-tap, storage and mastery rules unchanged.
 *
 * <p>Honest labels come from {@link GradedAssignment#LABEL_EN} and
 * {@link MasteryMap#LABEL_EN}: self-graded, AI tutor, no human mentor, no
 * credential. The Coach K button states that the artefact is sent to Coach K;
 * nothing is sent until it is tapped.
 */
final class GradedAssignmentPanel {
    private GradedAssignmentPanel() {}

    static void add(MainActivity a, LinearLayout details, JSONObject track) {
        if (a == null || details == null || track == null) return;
        final boolean german = "de".equals(Locale.getDefault().getLanguage());
        final String trackId = track.optString("id", "");
        if (trackId.isEmpty()) return;
        final GradedAssignment.Assignment assignment = GradedAssignment.forTrack(
                trackId, track.optString("name", ""), track.optInt("num", 0),
                track.optString("capstone", ""));
        final KeyValueStore kv = new StoreKeyValue(a.store);
        final GradedAssignment.Submission sub = GradedAssignment.load(kv, trackId);

        LearnHubBlocks.plaqueDisclosure(a, details,
                a.getString(R.string.coaching_graded_title) + " · " + assignment.title(german),
                assignment.brief(german) + "\n\n"
                        + (german ? GradedAssignment.LABEL_DE : GradedAssignment.LABEL_EN),
                "learn-artefact-disclosure");

        final TextView grade = new TextView(a);
        grade.setTag("learn-artefact-grade");
        grade.setText(gradeText(sub, german));
        TrequoA11y.liveRegion(grade);
        grade.setTextSize(17);
        grade.setTypeface(TrequoType.display(a));
        grade.setTextColor(PremiumUi.CREAM);
        grade.setLineSpacing(0f, 1.15f);
        grade.setBackground(LearnHubBlocks.hairlineTopBackground(a));
        grade.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        details.addView(grade);

        final EditText artefact = a.edit(a.getString(R.string.coaching_graded_artefact_hint));
        artefact.setSingleLine(false);
        artefact.setMinLines(4);
        artefact.setGravity(Gravity.TOP | Gravity.START);
        artefact.setText(sub.artefact);
        artefact.setContentDescription(
                a.getString(R.string.coaching_graded_artefact_hint));
        // Unboxed writing surface on the room ground: hairline
        // rule above, cream words, quiet hint. Input behaviour,
        // hint and spoken label are the shared editor's, kept.
        artefact.setTag("learn-artefact-editor");
        artefact.setBackground(LearnHubBlocks.hairlineTopBackground(a));
        artefact.setTextColor(PremiumUi.CREAM);
        artefact.setHintTextColor(TrequoTheme.TEXT_MUTED);
        artefact.setTextSize(16);
        artefact.setTypeface(TrequoType.sans(a));
        artefact.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        details.addView(artefact);

        // Rubric self-check: one cycling plaque row per criterion,
        // descriptor of the chosen score shown in the row so the
        // score is never bare. Tap cycle and save are unchanged.
        final TextView[] rubricRows = new TextView[GradedAssignment.CRITERIA];
        for (int i = 0; i < GradedAssignment.CRITERIA; i++) {
            final int index = i;
            TextView row = new TextView(a);
            row.setTag("learn-artefact-rubric");
            row.setText(rubricLabel(index, sub.scores[index], german));
            row.setTextSize(17);
            row.setTypeface(TrequoType.display(a));
            row.setTextColor(PremiumUi.CREAM);
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setMinHeight(PremiumUi.dp(a,
                    LearnHubSizing.ARTEFACT_ROW_MIN_DP));
            row.setMinimumHeight(PremiumUi.dp(a,
                    LearnHubSizing.ARTEFACT_ROW_MIN_DP));
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            row.setBackground(LearnHubBlocks.hairlineTopBackground(a));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(
                    rubricLabel(index, sub.scores[index], german));
            row.setOnClickListener(v -> {
                sub.scores[index] = sub.scores[index] >= GradedAssignment.MAX_SCORE
                        ? -1 : sub.scores[index] + 1;
                sub.artefact = artefact.getText().toString();
                GradedAssignment.save(kv, trackId, sub);
                rubricRows[index].setText(rubricLabel(index, sub.scores[index], german));
                rubricRows[index].setContentDescription(
                        rubricLabel(index, sub.scores[index], german));
                grade.setText(gradeText(sub, german));
            });
            TrequoTheme.pressFeedback(row);
            rubricRows[i] = row;
            details.addView(row);
        }

        final TextView coachReply = new TextView(a);
        coachReply.setTag("learn-artefact-coach-reply");
        coachReply.setTextSize(15);
        coachReply.setTypeface(TrequoType.sans(a));
        coachReply.setTextColor(TrequoTheme.TEXT_SECONDARY);
        coachReply.setLineSpacing(0f, 1.2f);
        coachReply.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        if (!sub.coachKReply.trim().isEmpty()) {
            coachReply.setText(a.getString(R.string.ui_two_lines,
                    a.getString(R.string.coaching_graded_coachk_reply), sub.coachKReply));
        }

        details.addView(LearnHubBlocks.plaqueAction(a,
                a.getString(R.string.coaching_graded_save), () -> {
            sub.artefact = artefact.getText().toString();
            sub.markSubmitted(System.currentTimeMillis());
            boolean saved = GradedAssignment.save(kv, trackId, sub);
            grade.setText(gradeText(sub, german));
            a.toast(saved
                    ? a.getString(R.string.coaching_graded_saved)
                    : a.getString(R.string.coaching_export_failed));
        }));

        final boolean[] coachInFlight = {false};
        details.addView(LearnHubBlocks.plaqueAction(a,
                a.getString(R.string.coaching_graded_coachk), () -> {
            if (coachInFlight[0]) return; // one feedback request at a time
            sub.artefact = artefact.getText().toString();
            GradedAssignment.save(kv, trackId, sub);
            if (!sub.artefactReady()) {
                a.toast(String.join(" ", sub.missing(german)));
                return;
            }
            coachInFlight[0] = true;
            final String sentArtefact = sub.artefact;
            coachReply.setText(a.getString(R.string.coaching_graded_coachk_waiting));
            String prompt = CoachKFeedbackPrompt.build(assignment, sub, german);
            a.coachAsk().ask(prompt,
                    reply -> {
                        coachInFlight[0] = false;
                        sub.coachKReply = reply == null ? "" : reply;
                        GradedAssignment.save(kv, trackId, sub);
                        // Edited while waiting: the reply judges the sent
                        // text, and says so instead of pretending otherwise.
                        boolean stale = !sentArtefact.equals(
                                artefact.getText().toString());
                        String replyHead = a.getString(R.string.coaching_graded_coachk_reply);
                        if (stale) replyHead = a.getString(R.string.ui_two_lines, replyHead,
                                a.getString(R.string.coaching_graded_coachk_stale));
                        coachReply.setText(a.getString(R.string.ui_two_lines,
                                replyHead, sub.coachKReply));
                    },
                    error -> {
                        coachInFlight[0] = false;
                        coachReply.setText(a.getString(R.string.ui_two_parts,
                                a.getString(R.string.coaching_graded_coachk_failed),
                                error == null || error.isEmpty() ? ""
                                        : a.getString(R.string.ui_leading_space, error)));
                    });
        }));
        details.addView(coachReply);

        // Mastery map for this track: quiz retrieval + predict self-report
        // across the track's lessons, plus this artefact's grade.
        MasteryMap.Map map = masteryForTrack(a, kv, track, sub);
        StringBuilder mapText = new StringBuilder();
        for (String line : map.lines(german)) {
            if (mapText.length() > 0) mapText.append('\n');
            mapText.append(line);
        }
        MasteryMap.Evidence weakest = map.weakest();
        if (weakest != null) {
            mapText.append('\n').append(a.getString(
                    R.string.learn_artefact_next_step,
                    MasteryMap.sourceName(weakest.source, german)));
        }
        LearnHubBlocks.plaqueDisclosure(a, details,
                a.getString(R.string.coaching_mastery_title),
                mapText.toString(), "learn-artefact-disclosure");
    }

    /**
     * Grade line plus the Phase 4 next action (weakest criterion, delta vs
     * previous submission) and the Phase 6 artefact-shape signals. The
     * deterministic nextStep() wording is not repeated here: nextAction
     * already names the same weakest criterion with its next descriptor.
     */
    private static String gradeText(GradedAssignment.Submission sub, boolean german) {
        StringBuilder sb = new StringBuilder(sub.gradeLine(german));
        if (sub.percent() >= 0) sb.append("\n").append(sub.nextAction(german));
        for (String signal : sub.artefactSignals(german)) {
            sb.append("\n").append(signal);
        }
        return sb.toString();
    }

    private static String rubricLabel(int index, int score, boolean german) {
        String name = GradedAssignment.criterionName(index, german);
        if (score < 0) return name + ": –/3";
        return name + ": " + score + "/3 · "
                + GradedAssignment.descriptor(index, score, german);
    }

    private static MasteryMap.Map masteryForTrack(MainActivity a, KeyValueStore kv,
                                                  JSONObject track,
                                                  GradedAssignment.Submission sub) {
        List<String[]> quizOutcomes = new ArrayList<>();
        List<String> predictSelf = new ArrayList<>();
        QuizPredictStore.ensureLoaded(a);
        JSONArray lessons = track.optJSONArray("lessons");
        if (lessons != null) {
            for (int i = 0; i < lessons.length(); i++) {
                JSONObject lesson = lessons.optJSONObject(i);
                if (lesson == null) continue;
                String lessonId = lesson.optString("id", "");
                if (lessonId.isEmpty()) continue;
                for (JSONObject e : LearnRetrieval.entriesForLesson(kv, lessonId)) {
                    quizOutcomes.add(new String[]{
                            ConceptMastery.conceptId(lessonId, e.optInt("q", -1)),
                            lessonId, e.optBoolean("correct", false) ? "1" : "0"});
                }
                for (QuizPredictStore.Item item : QuizPredictStore.forLesson(lessonId)) {
                    String self = QuizPredictStore.selfAssessment(kv, item.id);
                    if (!self.isEmpty()) predictSelf.add(self);
                }
            }
        }
        return MasteryMap.of(MasteryMap.quiz(quizOutcomes),
                MasteryMap.predict(predictSelf), MasteryMap.artefact(sub));
    }
}
