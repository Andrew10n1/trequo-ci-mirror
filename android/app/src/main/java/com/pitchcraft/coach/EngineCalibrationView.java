package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Engine calibration dashboard (Lane G1, 12 Dec 2026): predicted vs actual,
 * fitted parameters vs their hand-picked priors, sample sizes and shrinkage
 * — taught, not just displayed.
 *
 * <p>Three stages, the app's learning model applied to the engine itself:
 * <ol>
 *   <li><b>Guided</b> — a worked example (labelled synthetic, never passed
 *   off as the learner's data) shows how to read a reliability band and a
 *   shrinkage label, then the learner's own bands and fitted parameters.</li>
 *   <li><b>Try on my own</b> — the learner commits a reading of their own
 *   calibration unaided: overconfident, well calibrated, underconfident, or
 *   not enough data to say.</li>
 *   <li><b>Feedback</b> — the reading is graded against the computed verdict
 *   with the counts behind it (the rubric is the data), the attempt is kept
 *   as evidence, and Coach K can be asked to challenge the reading.</li>
 * </ol>
 * Scaffolding fades on evidence: after
 * {@link EngineCalibration#SOLO_AFTER_PASSES} correct readings the worked
 * example stops leading and the commit comes first. This is one task type
 * (reading your own calibration), so its own pass count is the ladder rung.
 *
 * <p>Honesty: every number shows its n; thin bands say so; fitted values
 * always sit next to their priors with the prior weight stated. With no
 * outcomes logged the surface says the engine is running on priors — it
 * never invents a calibration story.
 */
// Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class EngineCalibrationView extends LinearLayout {

    private final MainActivity a;
    private final KeyValueStore kv;
    private String feedback = "";

    EngineCalibrationView(MainActivity activity) {
        super(activity);
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
        setOrientation(VERTICAL);
        render();
    }

    private void render() {
        removeAllViews();
        List<EngineCalibration.Outcome> outcomes = EngineCalibration.outcomes(kv);
        EngineCalibration.Params params = EngineCalibration.fitted(outcomes);
        boolean guided = EngineCalibration.guidedStage(kv);
        int[] counts = EngineCalibration.lessonCounts(kv);

        addText("The engine's constants started as hand-picked guesses. Now they fit "
                + "to your outcomes — slowly, bounded, and always labelled with how much "
                + "of the value is still the guess. " + params.totalN
                + " outcomes logged so far.", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);

        if (guided) {
            addHeader("1 · Guided — how to read this");
            addText("Worked example (invented numbers, for the method only): if \"Certain\" "
                    + "shows predicted 85%, actual 55% (n=40), certainty is arriving before "
                    + "the evidence — that is overconfidence, and the engine responds by "
                    + "counting confident errors more and checking recall sooner. If a fitted "
                    + "value says \"fitted on n=12, still mostly prior\", the guess still "
                    + "outweighs your data; trust it as a hint, not a finding. Thin bands "
                    + "(n under 10) are hints too.", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
        }

        addHeader(guided ? "Your bands — predicted vs actual" : "1 · Your bands — predicted vs actual");
        for (EngineCalibration.Band band : EngineCalibration.confidenceBands(outcomes)) {
            addText(band.line(), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
        }
        for (EngineCalibration.Band band : EngineCalibration.difficultyBands(outcomes)) {
            if (band.n > 0) {
                addText(band.label + ": right " + Math.round(band.actual * 100) + "% (n=" + band.n + ")",
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            }
        }
        for (EngineCalibration.Band band : EngineCalibration.retrievabilityBands(outcomes)) {
            if (band.n > 0) addText(band.line(), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        }
        double brier = EngineCalibration.brier(outcomes);
        if (brier >= 0) {
            addText("Prediction error (Brier, derived from the log): "
                    + EngineCalibration.format(brier) + " over n="
                    + EngineCalibration.brierN(outcomes)
                    + " — 0 is perfect, 0.25 is coin-flip level.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        }

        addHeader("Fitted parameters vs priors");
        for (String line : EngineCalibration.parameterLines(params)) {
            addText(line, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
        }
        addText("Local only: ids and numbers, never anything you typed. The log rides "
                + "your own backup export; it is sent nowhere.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);

        addHeader(guided ? "2 · Try on your own" : "2 · Your reading, unaided");
        addText("Commit your reading before the verdict is shown. Readings so far: "
                + counts[0] + " attempts, " + counts[1] + " right"
                + (guided ? "; " + EngineCalibration.SOLO_AFTER_PASSES
                        + " right readings and the worked example stops leading." : "."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        addChoice("Overconfident — certain arrives before the evidence",
                EngineCalibration.VERDICT_OVERCONFIDENT);
        addChoice("Well calibrated — certainty tracks accuracy",
                EngineCalibration.VERDICT_WELL_CALIBRATED);
        addChoice("Underconfident — I know more than I claim",
                EngineCalibration.VERDICT_UNDERCONFIDENT);
        addChoice("Not enough data to say yet",
                EngineCalibration.VERDICT_NOT_ENOUGH);

        if (!feedback.isEmpty()) {
            addHeader("3 · Feedback");
            TextView fb = addText(feedback, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
            fb.setContentDescription("Calibration feedback. " + feedback);
            TextView coach = TrequoUi.secondaryButton(a, "Challenge this reading with Coach K", () -> {
                a.pendingCoachContext = CoachKContext.forSession(
                        EngineCalibration.coachPrompt(kv));
                a.showPage("coach");
            });
            coach.setContentDescription(coach.getContext().getString(R.string.cd_challenge_calibration_coach_k));
            addView(coach, buttonParams());
        }
    }

    private void addChoice(String label, String verdict) {
        TextView button = TrequoUi.secondaryButton(a, label, () -> {
            EngineCalibration.Reading reading =
                    EngineCalibration.recordReading(kv, verdict, System.currentTimeMillis());
            feedback = reading.feedback;
            render();
        });
        button.setContentDescription("Commit reading: " + label);
        addView(button, buttonParams());
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(a, 2);
        return lp;
    }

    private void addHeader(String label) {
        TextView header = TrequoUi.text(a, label, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true);
        header.setPadding(0, TrequoTheme.space(a, 4), 0, TrequoTheme.space(a, 1));
        addView(header);
        addView(EditorialUi.hairline(a));
    }

    private TextView addText(String value, float sp, int color, boolean bold) {
        TextView text = TrequoUi.text(a, value, sp, color, bold);
        text.setPadding(0, TrequoTheme.space(a, 1), 0, TrequoTheme.space(a, 1));
        addView(text);
        return text;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
}
