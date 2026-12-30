package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Learner calibration stage (R8 sub-lane C, 12 Dec 2026) — presentation
 * replaced from zero on LabStage/PremiumUi; W5 logic untouched.
 *
 * <p>The curve IS the screen: gold predicted bars against cream measured
 * bars, n as giant numerals, one thin-band honesty line beside the
 * graphic. Every band line, the Brier line, the synthetic worked example
 * and the planner note survive verbatim behind drawers; no claim is
 * strengthened, no n is hidden. Guided → solo → feedback reads off the
 * stage rail; scaffolding still fades after
 * {@link AssessmentCalibration#SOLO_AFTER_PASSES} correct readings.
 */
// Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class AssessmentCalibrationView extends LinearLayout {

    private final MainActivity a;
    private final KeyValueStore kv;
    private String feedback = "";

    AssessmentCalibrationView(MainActivity activity) {
        super(activity);
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
        setOrientation(VERTICAL);
        render();
    }

    private void render() {
        removeAllViews();
        List<AssessmentCalibration.Entry> settled = AssessmentCalibration.settled(kv);
        boolean guided = AssessmentCalibration.guidedStage(kv);
        int[] counts = AssessmentCalibration.lessonCounts(kv);
        int legacy = 0;
        for (AssessmentCalibration.Entry e : settled) if (e.legacy) legacy++;

        addView(LabStage.hero(a, "YOUR JUDGEMENT · CALIBRATION",
                "Predicted vs\nmeasured.",
                "Read the n before the gap."));
        addView(LabStage.stageRail(a, !feedback.isEmpty() ? 2 : guided ? 0 : 1));
        addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(settled.size()), "SETTLED"},
                {String.valueOf(counts[0]), "READINGS"},
                {String.valueOf(counts[1]), "RIGHT"}}));

        // The curve, first and largest. Empty bands draw nothing — a bar
        // for n=0 would invent a measurement that never happened.
        List<AssessmentCalibration.Band> bands = AssessmentCalibration.bands(settled);
        List<AssessmentCalibration.Band> drawn = new ArrayList<>();
        for (AssessmentCalibration.Band band : bands) if (band.n > 0) drawn.add(band);
        float[] predicted = new float[drawn.size()];
        float[] measured = new float[drawn.size()];
        StringBuilder ns = new StringBuilder();
        for (int i = 0; i < drawn.size(); i++) {
            predicted[i] = (float) drawn.get(i).meanPredicted;
            measured[i] = (float) drawn.get(i).meanMeasured;
            if (ns.length() > 0) ns.append(" · ");
            ns.append(bandShort(drawn.get(i).label)).append(" n=").append(drawn.get(i).n);
        }
        boolean claimable = AssessmentCalibration.curveClaimable(settled);
        String caption = drawn.isEmpty()
                ? "NO SETTLED PREDICTIONS YET — NOTHING TO CLAIM"
                : (claimable ? "GOLD PREDICTED · CREAM MEASURED · "
                        : "THIN — HINT ONLY, NEEDS n≥" + AssessmentCalibration.CURVE_MIN_N
                                + " · GOLD PREDICTED · CREAM MEASURED · ")
                        + ns;
        LinearLayout curve = LabStage.curveBars(a, predicted, measured, caption);
        curve.setContentDescription(curveDescription(bands, claimable));
        addView(curve);

        StringBuilder detail = new StringBuilder();
        for (AssessmentCalibration.Band band : bands) {
            if (band.n > 0) detail.append(band.line()).append('\n');
        }
        String brier = AssessmentCalibration.brierLine(settled);
        if (!brier.isEmpty()) detail.append(brier).append('\n');
        if (legacy > 0) {
            detail.append("Includes ").append(legacy)
                    .append(" settled predictions from the earlier match/transfer log.\n");
        }
        detail.append("Before graded tasks you predict your score; afterwards the "
                + "measured score answers. Every line carries its n — read the n "
                + "before the gap.");
        addView(LabStage.drawer(a, "EVERY BAND, EVERY n", detail.toString().trim()));

        if (guided) {
            StringBuilder example = new StringBuilder();
            for (String line : AssessmentCalibration.syntheticExample()) {
                if (example.length() > 0) example.append('\n');
                example.append(line);
            }
            addView(LabStage.drawer(a, "1 · GUIDED — WORKED EXAMPLE", example.toString()));
        }

        // Patterns as editorial shelves: direction is the headline, the
        // shrunk gap and n are the standfirst. Silence stays honest.
        addView(PremiumUi.sectionHead(a, "01", "Named patterns"));
        List<AssessmentCalibration.Pattern> patterns = AssessmentCalibration.patterns(settled);
        if (patterns.isEmpty()) {
            addView(LabStage.shelf(a, "No pattern named yet.",
                    "NEEDS n≥" + AssessmentCalibration.PATTERN_MIN_N
                            + " · SILENCE IS HONESTY"));
            addView(LabStage.drawer(a, "WHY NOTHING IS NAMED",
                    "A theme or task type needs n≥" + AssessmentCalibration.PATTERN_MIN_N
                            + " settled predictions and a gap that survives shrinkage. "
                            + "Silence here is honesty, not missing data."));
        } else {
            for (AssessmentCalibration.Pattern p : patterns) {
                LinearLayout shelf = LabStage.shelf(a,
                        (AssessmentCalibration.VERDICT_OVER.equals(p.direction)
                                ? "Overconfident" : "Underconfident") + " — " + p.name,
                        "n=" + p.n + " · " + pct(p.meanPredicted)
                                + " PREDICTED → " + pct(p.meanMeasured) + " MEASURED");
                shelf.setContentDescription(p.line());
                addView(shelf);
            }
            addView(LabStage.drawer(a, "WHAT THE PLANNER DOES WITH THIS",
                    "Overconfident themes are checked sooner; underconfident-but-strong "
                            + "themes are stretched. The confidence tap does not feed "
                            + "this — that channel already tightens review timing, and "
                            + "one signal must not count twice."));
        }

        addView(PremiumUi.sectionHead(a, "02",
                guided ? "Try on your own" : "Your reading, unaided"));
        addView(LabStage.chipRow(a, new String[]{
                counts[0] + " ATTEMPTS", counts[1] + " RIGHT",
                guided ? AssessmentCalibration.SOLO_AFTER_PASSES + " RIGHT = SOLO" : "SOLO"}));
        addChoice("Overconfident", "my predictions run ahead of my scores",
                AssessmentCalibration.VERDICT_OVER);
        addChoice("Well calibrated", "predictions track measured scores",
                AssessmentCalibration.VERDICT_WELL);
        addChoice("Underconfident", "I measure stronger than I predict",
                AssessmentCalibration.VERDICT_UNDER);
        addChoice("Not enough data", "to say yet",
                AssessmentCalibration.VERDICT_NOT_ENOUGH);

        if (!feedback.isEmpty()) {
            addView(PremiumUi.sectionHead(a, "03", "Feedback"));
            TextView fb = TrequoUi.text(a, feedback, PremiumUi.BODY_SP,
                    TrequoTheme.TEXT, false);
            fb.setContentDescription("Calibration reading feedback. " + feedback);
            addView(fb);
            TextView coach = TrequoUi.secondaryButton(a, "Challenge with Coach K  →", () -> {
                a.pendingCoachContext = CoachKContext.forSession(
                        AssessmentCalibration.coachPrompt(kv));
                a.showPage("coach");
            });
            coach.setContentDescription(coach.getContext().getString(R.string.cd_challenge_calibration_coach_k));
            addView(coach, buttonParams());
        }
        addView(LabStage.drawer(a, "LOCAL ONLY",
                "Task ids, themes and numbers — never anything you typed."));
    }

    /** "Predicted 50–59%" → "50–59%" for the caption's n ledger. */
    static String bandShort(String label) {
        if (label == null) return "";
        return label.startsWith("Predicted ") ? label.substring("Predicted ".length()) : label;
    }

    static String pct(double value) {
        return Math.round(value) + "%";
    }

    private static String curveDescription(List<AssessmentCalibration.Band> bands,
                                           boolean claimable) {
        StringBuilder out = new StringBuilder(claimable
                ? "Calibration curve, predicted against measured. "
                : "Calibration bands, too thin to claim a curve yet. ");
        for (AssessmentCalibration.Band band : bands) {
            if (band.n > 0) out.append(band.line()).append(' ');
        }
        return out.toString().trim();
    }

    private void addChoice(String label, String gloss, String verdict) {
        TextView button = TrequoUi.secondaryButton(a, label + " — " + gloss, () -> {
            feedback = AssessmentCalibration.recordReading(
                    kv, verdict, System.currentTimeMillis()).feedback;
            render();
        });
        button.setContentDescription("Commit reading: " + label + " — " + gloss);
        button.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
        addView(button, buttonParams());
    }


    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        return lp;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
}
