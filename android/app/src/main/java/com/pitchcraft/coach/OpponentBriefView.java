package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;

import java.util.List;

/**
 * Opponent rooms (matchlab9 whole-family redesign,
 * 2026-12-30, base 5a829549): opposition brief, adaptation
 * timeline and full-time opponent debrief as exhibit
 * plaques -- muted label, cream serif head, framed duotone
 * pitch artwork (room ground, cream lines/dots, muted
 * dashed press line, caption in words EN+DE), data only as
 * plaque lines, gold nowhere (selected decision row only),
 * no boxed cards, no tracked-caps gold eyebrows, no green
 * pitch. Same tags, facts and handlers; the diagram is
 * drawn from the identity data, never a photo.
 *
 * <p>Stage discipline lives in the callers: GUIDED shows the full brief, FADING shows it
 * only on demand, OWN shows no hints at all. This view renders what it is given.
 */
final class OpponentBriefView {
    private OpponentBriefView() { }

    /**
     * Framed pitch artwork: opponent defending the left goal.
     * Cream dots = their lines (identity.lineXs), muted dashed
     * line = where their press engages. Content description
     * carries the same facts for TalkBack -- the artwork is
     * never the only place the information lives.
     */
    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class ShapePitchView extends View {
        private final OpponentIdentity identity;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ShapePitchView(Context context, OpponentIdentity identity) {
            super(context);
            this.identity = identity;
            setContentDescription(AppLanguage.german(context)
                    ? "Spielfeld-Diagramm: " + identity.name(true) + ", "
                            + identity.shapeWithoutBall(true) + ". Das Pressing setzt bei etwa "
                            + identity.pressLineX + " Prozent der Spielfeldlänge ein."
                    : "Pitch diagram: " + identity.name + ", "
                            + identity.shapeWithoutBall + ". Press engages around "
                            + identity.pressLineX + " percent of the pitch length.");
            setMinimumHeight(Math.round(150 * context.getResources().getDisplayMetrics().density));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            int h = Math.round(150 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(w, resolveSize(h, heightSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float pad = 10f * getResources().getDisplayMetrics().density;
            float pw = w - pad * 2;
            float ph = h - pad * 2;

            // Framed artwork on the room ground: duotone
            // markings only, no green pitch, no stripes.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.BG);
            canvas.drawRect(pad, pad, pad + pw, pad + ph, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setColor(EditorialUi.CREAM);
            canvas.drawRect(pad, pad, pad + pw, pad + ph, paint);
            canvas.drawLine(pad + pw / 2f, pad, pad + pw / 2f, pad + ph, paint);
            canvas.drawCircle(pad + pw / 2f, pad + ph / 2f, ph * 0.16f, paint);
            canvas.drawRect(pad, pad + ph * 0.28f, pad + pw * 0.12f, pad + ph * 0.72f, paint);
            canvas.drawRect(pad + pw * 0.88f, pad + ph * 0.28f, pad + pw, pad + ph * 0.72f, paint);

            // Press line: muted dashed, named in the caption.
            float pressX = pad + pw * identity.pressLineX / 100f;
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setStrokeWidth(2.5f);
            float dash = 8f * getResources().getDisplayMetrics().density;
            for (float y = pad; y < pad + ph; y += dash * 2) {
                canvas.drawLine(pressX, y, pressX, Math.min(y + dash, pad + ph), paint);
            }

            // Their lines: cream dots, counts from the shape.
            int[] counts = lineCounts(identity.shapeWithoutBall);
            paint.setStyle(Paint.Style.FILL);
            for (int line = 0; line < identity.lineXs.length && line < counts.length; line++) {
                float x = pad + pw * identity.lineXs[line] / 100f;
                int n = counts[line];
                for (int i = 0; i < n; i++) {
                    float y = pad + ph * (i + 1) / (n + 1f);
                    paint.setColor(EditorialUi.CREAM);
                    canvas.drawCircle(x, y, 6f * getResources().getDisplayMetrics().density, paint);
                    paint.setColor(TrequoTheme.BG);
                    canvas.drawCircle(x, y, 2.5f * getResources().getDisplayMetrics().density, paint);
                }
            }
            // Keeper.
            paint.setColor(EditorialUi.CREAM);
            canvas.drawCircle(pad + pw * 0.04f, pad + ph / 2f,
                    6f * getResources().getDisplayMetrics().density, paint);
        }

        /** "5-3-2 / 5-4-1: ..." -> first shape's line counts; fallback 4-4-2. */
        private static int[] lineCounts(String shape) {
            try {
                String first = shape.split("[:/]")[0].trim();
                String[] parts = first.split("-");
                int[] out = new int[parts.length];
                for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i].trim());
                return out;
            } catch (RuntimeException e) {
                return new int[]{4, 4, 2};
            }
        }
    }

    /** Full GUIDED brief plaque (also the on-demand hint
     *  while fading): framed artwork, caption in words,
     *  brief lines as plaque lines, impact/assistant/worked
     *  example labelled in words EN+DE. */
    static LinearLayout briefCard(Context c, OpponentIdentity identity, OpponentProfile profile,
                                  GameLabEngine.Model model, String stageLine, String ladderLine) {
        boolean german = AppLanguage.german(c);
        LinearLayout card = MatchLabExhibit.plaque(c);
        card.setTag("sim.opponent.brief");
        card.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.fullTimeWord("oppBrief", german)));
        card.addView(MatchLabExhibit.head(c, identity.name(german)));
        if (stageLine != null && !stageLine.isEmpty()) {
            card.addView(MatchLabExhibit.label(c, stageLine));
        }
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.fullTimeWord("oppCaption", german));
        frame.addView(new ShapePitchView(c, identity),
                new LinearLayout.LayoutParams(-1, -2));
        card.addView(frame);
        for (String line : OpponentLearning.briefLines(identity, profile, german)) {
            card.addView(MatchLabExhibit.plaqueLine(c, null, line));
        }
        String impact = OpponentLearning.predictedImpactForModel(identity, model, german);
        if (!impact.isEmpty()) {
            card.addView(MatchLabExhibit.plaqueLine(c,
                    MatchLabExhibit.fullTimeWord("predictedImpact", german),
                    impact));
        }
        card.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.fullTimeWord("assistant", german),
                identity.assistantPrompts(german)[0]));
        card.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.fullTimeWord("workedExample", german),
                identity.workedExample(german)));
        if (ladderLine != null && !ladderLine.isEmpty()) {
            card.addView(MatchLabExhibit.label(c, ladderLine));
        }
        return card;
    }

    /** Adaptation timeline plaque: what they changed, when,
     *  and because of what, as numbered index rows; the
     *  declared-rule honesty line stays in words EN+DE. */
    static LinearLayout timelineCard(Context c, List<OpponentAdaptationEngine.Adaptation> adaptations) {
        boolean german = AppLanguage.german(c);
        LinearLayout card = MatchLabExhibit.plaque(c);
        card.setTag("sim.opponent.timeline");
        card.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.fullTimeWord("oppTimeline", german)));
        if (adaptations == null || adaptations.isEmpty()) {
            card.addView(MatchLabExhibit.emptyPlaque(c,
                    MatchLabExhibit.fullTimeWord("oppTimeline", german),
                    MatchLabExhibit.fullTimeWord("oppNever", german)));
            return card;
        }
        int n = 0;
        for (OpponentAdaptationEngine.Adaptation a : adaptations) {
            n++;
            card.addView(MatchLabExhibit.indexRow(c,
                    String.format(java.util.Locale.US, "%02d", n),
                    a.timelineLine(),
                    MatchLabExhibit.fullTimeWord("whatOpened", german)
                            + ": " + a.whatItOpens, false));
        }
        card.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.fullTimeWord("declaredRule", german)));
        return card;
    }

    /** Stage-3 feedback plaque: rubric as data rows (same
     *  counted percents, labels in words EN+DE), Coach K
     *  challenge and portfolio as plaque lines, evidence
     *  state in words. No verdict beyond the rubric. */
    static LinearLayout debriefCard(Context c, OpponentIdentity identity,
                                    OpponentLearning.Rubric rubric) {
        boolean german = AppLanguage.german(c);
        LinearLayout card = MatchLabExhibit.plaque(c);
        card.setTag("sim.opponent.debrief");
        card.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.fullTimeWord("rubric", german)));
        card.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.fullTimeWord("oppDebrief", german)
                        + identity.name(german)));
        card.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.fullTimeWord("identification", german),
                pct(rubric.identification)));
        card.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.fullTimeWord("adaptationResponse", german),
                pct(rubric.adaptationResponse)));
        card.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.fullTimeWord("gameState", german),
                pct(rubric.gameState)));
        card.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.fullTimeWord("overall", german),
                pct(rubric.overall)));
        for (String line : rubric.lines) {
            card.addView(MatchLabExhibit.plaqueLine(c, null, line));
        }
        card.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.fullTimeWord("challenge", german),
                rubric.coachKChallenge));
        card.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.fullTimeWord("portfolio", german),
                rubric.portfolioEntry));
        card.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.fullTimeWord("evidenceRecorded", german)));
        return card;
    }

    private static String pct(double v) {
        return Math.round(v * 100.0) + "%";
    }
}
