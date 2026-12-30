package com.pitchcraft.coach;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Visual-first rendering of one {@link FeedbackLoop.Result} (Lane D, 2026-12-03).
 *
 * <p>Composition, top to bottom: one-line verdict, the pitch visual (Lane A's
 * {@link FeedbackPitchView}: dots per event plotted by third on the shared TacticalPitch,
 * claimed third washed gold, distribution strip below — the one-line verdict shown beside
 * it), the rubric bars, and the Coach K challenge card docked NEXT TO the visual it refers
 * to — immediately after the pitch visual for a {@code pitch-zone:} anchor, immediately
 * below the named rubric-axis row for a {@code rubric:} anchor, and after the rubric for
 * every other anchor (scenario / match-review / undocked). No wall of text, no chat screen:
 * the challenge text is shown verbatim in that one compact card, and while it is still
 * travelling the slot reads "Coach K challenge coming…"; when Coach K is unavailable the
 * slot says so plainly (with a retry when the caller supplies one) and the visuals stay.
 *
 * <p>The "can the user tell whether their call was right by looking?" test: the pitch shows
 * the claim washed gold against the real dots and the one-line verdict names the outcome;
 * the rubric bars show all four axes at a glance, green / amber / red. Text is limited to
 * the verdict line, the pitch's one line, at most two short data lines, low-axis notes, and
 * the challenge itself.
 *
 * <p>Must be called on the UI thread (callers post via {@code Activity.runOnUiThread}).
 * Rebuilding the container on every {@link #show} keeps the view a pure function of the
 * result, so a late challenge simply re-renders the same card in place.
 */
final class FeedbackLoopView {

    private final Activity a;
    private final LinearLayout container;

    /** Creates the card inside {@code parent} and returns the view that fills it. */
    static FeedbackLoopView attach(Activity a, LinearLayout parent) {
        return new FeedbackLoopView(a, compactCard(a, parent, 0));
    }

    FeedbackLoopView(Activity a, LinearLayout container) {
        this.a = a;
        this.container = container;
    }

    boolean isAttached() {
        return container.isAttachedToWindow();
    }

    void show(FeedbackLoop.Result r) {
        show(r, null);
    }

    void show(FeedbackLoop.Result r, Runnable onRetry) {
        show(r, onRetry, null);
    }

    /**
     * Renders a {@link KnowledgeCheckFeedback.Result}: the verdict line, the rubric bars,
     * the reasoning challenge (or the plain unavailable note, with a retry when the
     * caller supplies one), the next step, and the practice task the answer earned.
     * A knowledge check has no logged match data behind it, so there is no pitch visual
     * here — the data check says TOO_THIN and the verdict line says so plainly.
     */
    void showKnowledgeCheck(KnowledgeCheckFeedback.Result r, Runnable onRetry, PracticeTask task) {
        container.removeAllViews();
        if (r == null) return;
        container.addView(text(a, "YOUR ANSWER, CHECKED", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
        container.addView(text(a, knowledgeVerdictLine(r), TrequoTheme.TEXT_BODY, knowledgeVerdictColor(r), true));
        if (r.rubric != null) {
            int total = r.rubric.observation + r.rubric.interpretation + r.rubric.falsification + r.rubric.principle;
            container.addView(text(a, "RUBRIC · " + total + "/40",
                    TrequoTheme.TEXT_LABEL, EditorialUi.CREAM, true));
            int[] scores = {r.rubric.observation, r.rubric.interpretation, r.rubric.falsification, r.rubric.principle};
            String[] notes = {r.rubric.observationNote, r.rubric.interpretationNote,
                    r.rubric.falsificationNote, r.rubric.principleNote};
            for (int i = 0; i < FeedbackLoop.RubricVisual.LABELS.length; i++) {
                addRubricRow(scores, notes, i);
            }
        }
        if (r.challenge != null) {
            container.addView(text(a, "COACH K CHALLENGES THIS", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, r.challenge.text, TrequoTheme.TEXT_BODY, INK, false));
        } else {
            container.addView(text(a, "COACH K CHALLENGES THIS", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, r.unavailableNote(), TrequoTheme.TEXT_BODY, MUTED, false));
            if (onRetry != null) {
                container.addView(button(a, "Try again", false, onRetry));
            }
            // Lane 6 deepening 5: the self-contained fallback — written by the app, never
            // by Coach K — so an unavailable Coach K still leaves the learner with
            // something to do, not a dead end. It is shown only with the unavailable
            // note, under its own heading, never as a challenge card.
            if (r.fallbackChallenge != null && !r.fallbackChallenge.trim().isEmpty()) {
                container.addView(text(a, "WHILE COACH K IS AWAY — DO IT YOURSELF",
                        TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
                container.addView(text(a, r.fallbackChallenge, TrequoTheme.TEXT_BODY, INK, false));
            }
        }
        if (r.nextStep != null && !r.nextStep.isEmpty()) {
            container.addView(text(a, r.nextStep, TrequoTheme.TEXT_BODY, INK, false));
        }
        if (task != null) {
            container.addView(text(a, "PRACTICE TASK", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, task.title + " — " + task.instruction + " Done when: " + task.check,
                    TrequoTheme.TEXT_BODY, INK, false));
        }
    }

    private static String knowledgeVerdictLine(KnowledgeCheckFeedback.Result r) {
        String verdict = r.verdict == null ? "" : String.valueOf(r.verdict);
        if ("TOO_THIN".equals(verdict)) {
            return (r.correct ? "Right" : "Wrong") + " — no match log behind this question, so the data check cannot judge it.";
        }
        if ("CONTRADICTS".equals(verdict)) {
            return (r.correct ? "Right" : "Wrong") + " — but the log disagrees with this answer.";
        }
        if ("SUPPORTS".equals(verdict)) {
            return (r.correct ? "Right" : "Wrong") + " — the log backs this answer.";
        }
        return (r.correct ? "Right" : "Wrong") + " — the log cannot settle this either way.";
    }

    private static int knowledgeVerdictColor(KnowledgeCheckFeedback.Result r) {
        if (!r.correct) return RED;
        if ("CONTRADICTS".equals(String.valueOf(r.verdict))) return RED;
        if ("SUPPORTS".equals(String.valueOf(r.verdict))) return GREEN;
        return ORANGE;
    }

    /**
     * Renders {@code r}. {@code onRetry} (may be null) is wired to a "Try again" button in the
     * challenge slot when Coach K was unavailable; a retry re-issues the same anchored request.
     * {@code task} is the practice task the run earned ({@code null} at stage 1, before it
     * exists): deepening 2 recorded the task in the store but never showed it on the
     * Decision Trainer or Match Review screens, so the learner never saw the thing they
     * were supposed to do next. It renders as the last block of the card, in the same
     * shape as the knowledge-check view's PRACTICE TASK section.
     */
    void show(FeedbackLoop.Result r, Runnable onRetry, PracticeTask task) {
        container.removeAllViews();
        if (r == null) return;
        container.addView(text(a, "YOUR CALL, CHECKED", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
        container.addView(text(a, verdictLine(r), TrequoTheme.TEXT_BODY, verdictColor(r), true));

        FeedbackLoop.ResolvedAnchor resolved = FeedbackLoop.resolveAnchor(
                r.challenge != null ? r.challenge.anchor : r.challengeAnchorRequested);

        // --- Pitch visual (Lane A): claim vs data, on the pitch. ---
        if (r.pitchModel != null) {
            FeedbackPitchView pitchView = new FeedbackPitchView(a);
            pitchView.setModel(r.pitchModel);
            container.addView(pitchView, new LinearLayout.LayoutParams(-1, -2));
            // The one-line verdict beside the view — that is the whole text (Lane A §2).
            if (r.pitchModel.oneLine != null && !r.pitchModel.oneLine.isEmpty()) {
                container.addView(text(a, r.pitchModel.oneLine, TrequoTheme.TEXT_BODY, INK, false));
            }
        }
        // The data lines behind the verdict, minus the closing line already shown as oneLine.
        if (r.dataCheck != null && r.dataCheck.lines != null) {
            int shown = 0;
            for (int i = 0; i < r.dataCheck.lines.size() && shown < 2; i++) {
                String line = r.dataCheck.lines.get(i);
                if (line == null || line.trim().isEmpty()) continue;
                if (r.pitchModel != null && line.equals(r.pitchModel.oneLine)) continue;
                container.addView(text(a, line, TrequoTheme.TEXT_CAPTION, MUTED, false));
                shown++;
            }
        }
        if (resolved.target == FeedbackLoop.DockTarget.PITCH_ZONE) {
            addChallengeBlock(r, onRetry, "COACH K · ON YOUR PITCH READ");
        }

        // --- Rubric visual: four bars, weakest axis named. ---
        if (r.rubricVisual != null) {
            container.addView(text(a, "RUBRIC · " + r.rubricTotal() + "/40",
                    TrequoTheme.TEXT_LABEL, EditorialUi.CREAM, true));
            for (int i = 0; i < FeedbackLoop.RubricVisual.LABELS.length; i++) {
                addRubricRow(r.rubricVisual.scores, r.rubricVisual.notes, i);
                if (resolved.target == FeedbackLoop.DockTarget.RUBRIC_AXIS
                        && FeedbackLoop.RubricVisual.AXES[i].equals(resolved.axis)) {
                    addChallengeBlock(r, onRetry,
                            (FeedbackRubricView.german() ? "COACH K · ZU DEINER ACHSE " : "COACH K · ON YOUR ")
                                    + FeedbackLoop.RubricVisual.labelFor(i, FeedbackRubricView.german())
                                            .toUpperCase(java.util.Locale.ROOT));
                }
            }
        }

        // --- Every other anchor docks beside the exercise as a whole: after the rubric. ---
        if (resolved.target == FeedbackLoop.DockTarget.EXERCISE) {
            addChallengeBlock(r, onRetry, "COACH K CHALLENGES THIS");
        }

        // --- The practice task this run earned: the thing the learner does next. ---
        if (task != null) {
            container.addView(text(a, "PRACTICE TASK", TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, task.title + " — " + task.instruction + " Done when: " + task.check,
                    TrequoTheme.TEXT_BODY, INK, false));
        }
    }

    private static String verdictLine(FeedbackLoop.Result r) {
        switch (r.verdictName()) {
            case "SUPPORTS":
                return "Data backs your read.";
            case "CONTRADICTS":
                return "Data contradicts your read — look at the pitch.";
            case "INCONCLUSIVE":
                return "Data can't settle this either way.";
            case "TOO_THIN":
                return "Too thin to judge — " + (r.pitchModel == null ? 0 : r.pitchModel.zonedTotal())
                        + " zoned event" + (r.pitchModel == null || r.pitchModel.zonedTotal() != 1 ? "s" : "")
                        + " in the picture.";
            default:
                return r.dataCheckError != null
                        ? "Data check could not run."
                        : "No data check for this exercise.";
        }
    }

    private static int verdictColor(FeedbackLoop.Result r) {
        switch (r.verdictName()) {
            case "SUPPORTS":
                return GREEN;
            case "CONTRADICTS":
                return RED;
            default:
                return ORANGE;
        }
    }

    private void addRubricRow(int[] scores, String[] notes, int i) {
        int score = scores[i];
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(a, FeedbackLoop.RubricVisual.labelFor(i, FeedbackRubricView.german())
                        + " " + score + "/10",
                TrequoTheme.TEXT_BODY, INK, false);
        label.setLayoutParams(new LinearLayout.LayoutParams(PremiumUi.dp(a, 132), -2));
        row.addView(label);
        LinearLayout track = new LinearLayout(a);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackgroundColor(PremiumUi.FEEDBACK_TRACK);
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 10), 1);
        trackParams.setMargins(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        track.setLayoutParams(trackParams);
        View fill = new View(a);
        fill.setBackgroundColor(score >= 7 ? GREEN : score >= 4 ? ORANGE : RED);
        fill.setLayoutParams(new LinearLayout.LayoutParams(0, -1, Math.max(0, score)));
        track.addView(fill);
        if (score < 10) {
            View spacer = new View(a);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 10 - Math.max(0, score)));
            track.addView(spacer);
        }
        row.addView(track);
        container.addView(row);
        // Notes stay visual-first: only a low axis earns its one-line note.
        String note = notes[i];
        if (score <= 6 && note != null && !note.trim().isEmpty()) {
            container.addView(text(a, note, TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    private void addChallengeBlock(FeedbackLoop.Result r, Runnable onRetry, String title) {
        if (r.challenge != null) {
            // Verbatim, never rewritten or summarised; no input box, no thread.
            container.addView(text(a, title, TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, r.challenge.text, TrequoTheme.TEXT_BODY, INK, false));
        } else if (!r.challengePending) {
            container.addView(text(a, title, TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
            container.addView(text(a, r.challengeUnavailableReason == null
                    ? CoachKChallenge.UNAVAILABLE : r.challengeUnavailableReason,
                    TrequoTheme.TEXT_BODY, MUTED, false));
            if (onRetry != null) {
                container.addView(button(a, "Try again", false, onRetry));
            }
            // Lane 6 deepening 5: the self-contained fallback — written by the app, never
            // by Coach K — so an unavailable Coach K still leaves the learner with
            // something to do, not a dead end. Shown only with the unavailable note,
            // under its own heading, never as a challenge card.
            if (r.fallbackChallenge != null && !r.fallbackChallenge.trim().isEmpty()) {
                container.addView(text(a, "WHILE COACH K IS AWAY — DO IT YOURSELF",
                        TrequoTheme.TEXT_LABEL, EditorialUi.GOLD, true));
                container.addView(text(a, r.fallbackChallenge, TrequoTheme.TEXT_BODY, INK, false));
            }
        } else {
            container.addView(text(a, "Coach K challenge coming…",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }
}
