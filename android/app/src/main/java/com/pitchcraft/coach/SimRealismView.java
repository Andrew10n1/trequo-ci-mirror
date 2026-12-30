package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Simulator realism surface (Lane S1, 12 Dec 2026): the three learning stages made
 * visible — assistant-coach brief and predicted-impact hints (GUIDED), hints on
 * demand (FADING), nothing (OWN), then the model-vs-reality debrief with a momentum
 * graph (FEEDBACK). Plus the honest "model notes" surface: what is calibrated, what
 * is simplified, in plain words.
 *
 * <p>dark violet editorial identity (paper #201438, violet #B896FF); the momentum
 * graph is a violet wash on the room ground — green stays on the pitch. No photos.
 */
final class SimRealismView {

    private SimRealismView() {
    }

    /** Stage 1 pre-match assistant-coach brief. Shown at kick-off unless OWN. */
    static View guidedBriefCard(Context context, SimLearningStages.Stage stage,
                                SimLearningStages.Evidence evidence) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.realism.brief");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                (german ? "Co-Trainer · " : "Assistant coach · ")
                        + SimLearningStages.stageLabel(stage, evidence, german)));
        card.addView(TrequoUi.text(context, SimLearningStages.guidedBrief(german),
                TrequoTheme.TEXT_BODY, EditorialUi.CREAM, false));
        card.addView(TrequoUi.text(context, SimCalibration.calibrationCaption(AppLanguage.german(context)),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        return card;
    }

    /**
     * Predicted-impact hint for the current decision. GUIDED: shown. FADING: behind
     * an on-demand button. OWN: null — full control, scaffolding removed.
     */
    static View hintCard(Context context, SimMoment moment, MatchState state,
                         String selectedOptionId, SimLearningStages.Stage stage,
                         SimLearningStages.Evidence evidence,
                         boolean hintShown, Runnable toggleHint) {
        if (stage == SimLearningStages.Stage.OWN || moment == null) return null;
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.realism.hint");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                SimLearningStages.stageLabel(stage, evidence, german)));
        if (stage == SimLearningStages.Stage.FADING && !hintShown) {
            TextView show = MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(context,
                    german ? "Co-Trainer-Hinweis" : "Assistant-coach hint", toggleHint));
            show.setTag("sim.realism.hint.show");
            card.addView(show);
            return card;
        }
        String optionId = selectedOptionId;
        if (optionId == null && moment.options != null && !moment.options.isEmpty()) {
            optionId = moment.options.get(0).id;
        }
        TextView body = TrequoUi.text(context,
                SimLearningStages.predictedImpact(optionId, state, german),
                TrequoTheme.TEXT_BODY, EditorialUi.CREAM, false);
        body.setTag("sim.realism.hint.body");
        card.addView(body);
        card.addView(TrequoUi.text(context,
                german ? "Die erwartete Wirkung ist eine Trainings-Einschätzung aus den "
                                + "kalibrierten Raten, kein Versprechen für diese Phase."
                        : "Predicted impact is a training read from the calibrated rates, "
                                + "not a promise about this stretch.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        return card;
    }

    /** Honest model notes, collapsed until asked. */
    static View modelNotesCard(Context context) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.realism.modelnotes");
        LinearLayout notes = new LinearLayout(context);
        notes.setOrientation(LinearLayout.VERTICAL);
        notes.setVisibility(View.GONE);
        for (String note : SimCalibration.modelNotes(AppLanguage.german(context))) {
            notes.addView(TrequoUi.text(context, note,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
        }
        TextView toggle = MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(context, AppLanguage.german(context)
                ? "Modellnotizen — was kalibriert ist, was vereinfacht"
                : "Model notes — what is calibrated, what is simplified",
                () -> notes.setVisibility(
                notes.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE)));
        toggle.setTag("sim.realism.modelnotes.toggle");
        card.addView(toggle);
        card.addView(notes);
        return card;
    }

    /** Stage 3: model-vs-reality debrief panel with momentum graph. */
    static View debriefPanel(Context context, SimModelDebrief.Debrief debrief) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.realism.debrief");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                german ? "Modell gegen Realität · Feedback"
                        : "Model vs reality · Feedback"));
        card.addView(TrequoUi.text(context,
                String.format(Locale.ROOT, german
                        ? "Prozess-Werte %.1f / 10 — Chancenqualität, kein Abschluss-Glück"
                        : "Process reads %.1f / 10 — chance quality, not finishing luck",
                        debrief.averageScore()),
                TrequoTheme.TEXT_HEADING, EditorialUi.CREAM, true));
        MomentumGraph graph = new MomentumGraph(context, debrief.momentumByMinute);
        graph.setTag("sim.realism.momentum");
        card.addView(graph, new LinearLayout.LayoutParams(-1,
                TrequoTheme.space(context, 18)));
        card.addView(TrequoUi.text(context,
                german ? "Momentum — gleitende illustrative xG-Differenz. Über der Linie: "
                                + "wir oben."
                        : "Momentum — rolling illustrative xG difference. Above the line: "
                                + "us on top.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        for (SimModelDebrief.Read read : debrief.reads) {
            card.addView(MatchLabExhibit.dataRow(context, read.title,
                    String.format(Locale.ROOT, "%.1f/10", read.score)));
            card.addView(TrequoUi.text(context, read.evidence,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
        }
        card.addView(TrequoUi.text(context, debrief.coachKChallenge,
                TrequoTheme.TEXT_BODY, EditorialUi.CREAM, false));
        card.addView(TrequoUi.text(context, debrief.caption,
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        return card;
    }

    /** Momentum line over 0–90', cream line, violet wash, room ground. */
    static final class MomentumGraph extends View {
        private final double[] momentum;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        MomentumGraph(Context c) { this(c, new double[0]); }

        MomentumGraph(Context context, double[] momentum) {
            super(context);
            this.momentum = momentum == null ? new double[91] : momentum;
            line.setColor(EditorialUi.CREAM);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(3f);
            // Violet wash, not pitch green: green is reserved
            // for the pitch, this graph is data as plaque.
            fill.setColor(PremiumUi.VIOLET_25);
            fill.setAlpha(90);
            fill.setStyle(Paint.Style.FILL);
            axis.setColor(EditorialUi.CREAM_MUTED);
            axis.setStrokeWidth(1f);
            setContentDescription(AppLanguage.german(getContext())
                    ? "Momentum-Grafik: gleitende illustrative xG-Differenz pro Minute. "
                            + "Über der Mittellinie waren wir oben."
                    : "Momentum graph: rolling illustrative xG difference "
                            + "by minute. Above the centre line means we were on top.");
        }

        private final Path drawScratch_area = new Path();
        private final Path drawScratch_stroke = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0 || momentum.length < 2) return;
            // Room ground shows through; no ink box.
            double max = 0.4;
            for (double v : momentum) max = Math.max(max, Math.abs(v));
            float midY = h / 2f;
            canvas.drawLine(0, midY, w, midY, axis);
            Path area = drawScratch_area; area.reset();
            Path stroke = drawScratch_stroke; stroke.reset();
            for (int i = 0; i < momentum.length; i++) {
                float x = w * i / (momentum.length - 1);
                float y = midY - (float) (momentum[i] / max) * (h / 2f - 4f);
                if (i == 0) {
                    area.moveTo(x, midY);
                    area.lineTo(x, y);
                    stroke.moveTo(x, y);
                } else {
                    area.lineTo(x, y);
                    stroke.lineTo(x, y);
                }
            }
            area.lineTo(w, midY);
            area.close();
            canvas.drawPath(area, fill);
            canvas.drawPath(stroke, line);
        }
    }
}
