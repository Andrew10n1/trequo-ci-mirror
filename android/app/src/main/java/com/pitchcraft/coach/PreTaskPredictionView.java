package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Reusable pre-task prediction component (Wave 3, lane W5.3, 12 Dec 2026).
 *
 * <p>Host integration is three lines: construct with the task type/id/theme
 * before the graded task starts, add to the layout, and call
 * {@link #settle(int)} when the measured score exists. The learner picks a
 * predicted percentage and (optionally) a confidence tap, then commits;
 * once committed the prediction is locked — this view offers no edit, and
 * {@link AssessmentCalibration#commit} refuses a second commit for the
 * same task instance, so the number cannot be revised after seeing the
 * task. If a prediction is already committed (re-entering the screen), the
 * locked line is shown instead of the picker.
 *
 * <p>Seams noted for hosts not wired in this lane (no small, safe hook on
 * main bd2d249e): analysis (AnalyseHub), teach-back/viva (no dedicated
 * screen found on main), simulator debrief (MatchSimulatorDebriefView).
 * Each needs only the three lines above with its task type constant;
 * decision transfer and match already predict via the older
 * {@link Calibration} store, whose settled history is read-merged by
 * {@link AssessmentCalibration}.
 */
// Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class PreTaskPredictionView extends LinearLayout {

    private final Context a;
    private final KeyValueStore kv;
    private final String taskType;
    private final String taskId;
    private final String theme;
    private int selectedPct = -1;
    private int selectedConfidence;
    private String feedback = "";

    PreTaskPredictionView(MainActivity activity, String taskType, String taskId, String theme) {
        this(activity, new StoreKeyValue(activity.store), taskType, taskId, theme);
    }

    /** Hosts without a MainActivity (reader teach-back) pass their store. */
    PreTaskPredictionView(Context context, KeyValueStore kv, String taskType,
                          String taskId, String theme) {
        super(context);
        this.a = context;
        this.kv = kv;
        this.taskType = taskType == null ? "" : taskType;
        this.taskId = taskId == null ? "" : taskId;
        this.theme = theme == null ? "" : theme;
        setOrientation(VERTICAL);
        CalibrationHosts.installOutcomeSink(kv);
        render();
    }

    /** True once a prediction is locked in for this task instance. */
    boolean committed() {
        return AssessmentCalibration.pending(kv, taskId) != null
                || settledEntry() != null;
    }

    private AssessmentCalibration.Entry settledEntry() {
        for (AssessmentCalibration.Entry e : AssessmentCalibration.entries(kv)) {
            if (e.taskId.equals(taskId) && e.settled()) return e;
        }
        return null;
    }

    /**
     * Settles with the measured percentage and shows predicted vs measured.
     * Returns false when no prediction was committed before the task —
     * post-hoc predictions are refused by design.
     */
    boolean settle(int measuredPct) {
        AssessmentCalibration.Entry e = AssessmentCalibration.settle(
                kv, taskId, measuredPct, System.currentTimeMillis());
        if (e == null) return false;
        feedback = CalibrationHosts.feedbackLine(kv, taskId);
        render();
        return true;
    }

    private void render() {
        removeAllViews();
        AssessmentCalibration.Entry done = settledEntry();
        AssessmentCalibration.Entry open = AssessmentCalibration.pending(kv, taskId);
        if (done != null || open != null) {
            int p = done != null ? done.predicted : open.predicted;
            addText("Prediction locked: " + p + "%"
                            + (theme.isEmpty() ? "" : " · " + ThemeTags.canonical(theme))
                            + ". Committed before the task; it cannot be edited.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
            if (!feedback.isEmpty()) {
                TextView fb = addText(feedback, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
                fb.setContentDescription("Calibration feedback. " + feedback);
            }
            return;
        }
        addText(CalibrationHosts.scaffoldLine(kv, taskType) + " " + CalibrationHosts.honestyLine(kv),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        addText("Before you start: what will you score? Commit a number now — "
                        + "it locks, and afterwards predicted vs measured is how "
                        + "your judgement of your own level gets trained.",
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        for (int pct : new int[]{30, 40, 50, 60, 70, 80, 90}) {
            final int value = pct;
            TextView b = TrequoUi.secondaryButton(a,
                    (selectedPct == value ? "● " : "○ ") + value + "%", () -> {
                        selectedPct = value;
                        render();
                    });
            b.setContentDescription("Predict " + value + " percent");
            addView(b, buttonParams());
        }
        addText("How sure are you? (optional — tracked separately from the number)",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        String[] labels = {"Guessing", "Fairly sure", "Certain"};
        for (int i = 0; i < labels.length; i++) {
            final int level = i + 1;
            TextView b = TrequoUi.secondaryButton(a,
                    (selectedConfidence == level ? "● " : "○ ") + labels[i], () -> {
                        selectedConfidence = level;
                        render();
                    });
            b.setContentDescription("Confidence: " + labels[i]);
            addView(b, buttonParams());
        }
        if (selectedPct >= 0) {
            TextView commit = TrequoUi.primaryButton(a,
                    "Commit prediction: " + selectedPct + "%", () -> {
                        AssessmentCalibration.commit(kv, taskType, taskId, theme,
                                selectedPct, selectedConfidence, System.currentTimeMillis());
                        render();
                    });
            commit.setContentDescription("Commit prediction of " + selectedPct
                    + " percent. It cannot be edited afterwards.");
            addView(commit, buttonParams());
        }
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(a, 2);
        return lp;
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
