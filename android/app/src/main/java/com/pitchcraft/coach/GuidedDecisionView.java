package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The guided decision loop's visuals (Lane S4, 12 Dec 2026): assistant-coach
 * prompt, predicted-impact hint, half-time talk picker, set-piece routine
 * picker, worked-example half-time, debrief card, momentum graph, decision
 * timeline, and a pitch strip that draws the switch (line height on the pitch
 * canvas) instead of describing it.
 *
 * <p>Three stages, driven by {@link ScaffoldingPolicy} per decision type:
 * GUIDED shows the prompt and the forecast by default plus the worked example;
 * FADING hides both behind an explicit "ask for a hint" tap; OWN shows neither —
 * the coach's calls alone, with only the stage line and the commit gate. The
 * debrief (stage 3, feedback) renders at every stage.
 *
 * <p>dark violet editorial × FM identity: deep-violet ground {@code #201438}, violet accent
 * {@code #B896FF}, pitch green reserved for the pitch. Programmatic views, no
 * XML, no photos (none generated, none used). Every interactive row is a 48dp+
 * target with a content description; canvases carry a spoken summary.
 */
final class GuidedDecisionView {

    private GuidedDecisionView() {
    }

    static final int GOLD = EditorialUi.GOLD;
    static final int CREAM = EditorialUi.CREAM;

    /** Callback for picker rows. */
    interface OnPick {
        void onPick(String id);
    }

    /**
     * Guidance card for one moment at one stage. {@code selected} may be null
     * (nothing picked yet: the forecast waits for a selection, the prompt does
     * not). {@code onAskHint} is only wired in FADING.
     */
    static LinearLayout guidanceCard(Context context, ScaffoldingPolicy.Stage stage,
                                     String type, MatchState state, SimMoment moment,
                                     SimOption selected, boolean hintAsked,
                                     Runnable onAskHint) {
        boolean german = AppLanguage.german(context);
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided." + ScaffoldingPolicy.stageWord(stage).replace(' ', '-'));
        card.addView(MatchLabExhibit.label(context,
                ScaffoldingPolicy.typeLabel(type, german) + " · "
                        + ScaffoldingPolicy.stageWord(stage, german)));
        card.addView(MatchLabExhibit.head(context,
                MatchLabExhibit.guideWord("roomHead", german)));
        if (ScaffoldingPolicy.promptsByDefault(stage)) {
            card.addView(TrequoUi.text(context,
                    DecisionForecast.assistantPrompt(state, moment, german),
                    TrequoTheme.TEXT_BODY, CREAM, false));
        }
        if (ScaffoldingPolicy.hintsVisible(stage, hintAsked)) {
            if (selected != null) {
                DecisionForecast.Impact impact =
                        DecisionForecast.forOption(state, moment, selected, german);
                card.addView(MatchLabExhibit.uncertaintyPlaque(context,
                        german, MatchLabExhibit.guideWord("readBody", german)));
                card.addView(MatchLabExhibit.plaqueLine(context,
                        SimGuidedChrome.predictedImpactHead(selected.label, german),
                        impact.line()));
                PitchStripView strip = new PitchStripView(context);
                strip.bind(selected.id, state == null ? "" : state.shape);
                strip.setTag("sim.guided.pitchstrip");
                LinearLayout frame = MatchLabExhibit.artworkFrame(context,
                        MatchLabExhibit.guideWord("readLabel", german));
                frame.addView(strip, new LinearLayout.LayoutParams(-1, PremiumUi.dp(context, 72)));
                card.addView(frame);
            } else {
                card.addView(MatchLabExhibit.emptyPlaque(context,
                        MatchLabExhibit.guideWord("emptyHead", german),
                        SimGuidedChrome.pickOptionHint(german)));
            }
        } else if (stage == ScaffoldingPolicy.Stage.FADING && onAskHint != null) {
            TextView ask = MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(context,
                    SimGuidedChrome.askHint(german), onAskHint));
            ask.setTag("sim.guided.askhint");
            card.addView(ask);
        } else if (stage == ScaffoldingPolicy.Stage.OWN) {
            card.addView(MatchLabExhibit.plaqueLine(context, null,
                    SimGuidedChrome.ownCall(german)));
        }
        card.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.guideWord("nextStep", german),
                new DecisionCommitGate(
                        moment == null ? "" : moment.id).line(german)));
        return card;
    }

    /** The worked-example half-time card (GUIDED half-time stage only). */
    static LinearLayout workedExampleCard(Context context) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided.worked-example");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                SimGuidedChrome.workedExampleHead(german)));
        card.addView(MatchLabExhibit.head(context,
                MatchLabExhibit.guideWord("roomHead", german)));
        card.addView(MatchLabExhibit.uncertaintyPlaque(context, german,
                MatchLabExhibit.guideWord("readBody", german)));
        card.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.guideWord("readLabel", german),
                DecisionForecast.workedExampleHalfTime(german)));
        return card;
    }

    /**
     * Half-time talk picker: tone + message rows; the selected talk's predicted
     * dressing-room effect shows when the stage allows hints.
     */
    static LinearLayout talkPicker(Context context, ScaffoldingPolicy.Stage stage,
                                   MatchState state, String selectedTalkId,
                                   boolean hintAsked, OnPick onPick) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided.talk");
        card.addView(MatchLabExhibit.label(context,
                SimGuidedChrome.talkHead(AppLanguage.german(context))));
        card.addView(MatchLabExhibit.head(context, MatchLabExhibit.guideWord(
                "roomHead", AppLanguage.german(context))));
        int talkIndex = 0;
        for (DecisionForecast.TalkChoice talk : DecisionForecast.talkChoices(
                AppLanguage.german(context))) {
            boolean selected = talk.id.equals(selectedTalkId);
            LinearLayout row = pickerRow(context, ++talkIndex,
                    talk.label(), selected ? talk.detail + " · "
                            + MatchLabExhibit.guideWord("selected",
                                    AppLanguage.german(context))
                            : talk.detail, selected);
            row.setTag("sim.guided.talk." + talk.id);
            row.setContentDescription(talk.label() + ". " + talk.detail
                    + (selected ? SimGuidedChrome.selectedSuffix(
                            AppLanguage.german(context)) : ""));
            if (onPick != null) row.setOnClickListener(v -> onPick.onPick(talk.id));
            card.addView(row);
            if (selected && ScaffoldingPolicy.hintsVisible(stage, hintAsked)) {
                card.addView(MatchLabExhibit.plaqueLine(context,
                        MatchLabExhibit.guideWord("readLabel",
                                AppLanguage.german(context)),
                        DecisionForecast.forTalk(state, talk, AppLanguage.german(context)).line()));
            }
        }
        return card;
    }

    /**
     * Set-piece routine picker: delivery + target rows from
     * {@link DecisionForecast#routineChoices()}; selected routine's predicted
     * impact (including the rest-defence cost) shows when hints are visible.
     * Picking is optional — no routine is also a decision, and the debrief
     * says the routine was not tested when no set piece comes.
     */
    static LinearLayout routinePicker(Context context, ScaffoldingPolicy.Stage stage,
                                      MatchState state, String selectedDelivery,
                                      boolean hintAsked, OnPick onPick) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided.routine");
        card.addView(MatchLabExhibit.label(context,
                SimGuidedChrome.routineHead(AppLanguage.german(context))));
        card.addView(MatchLabExhibit.head(context, MatchLabExhibit.guideWord(
                "roomHead", AppLanguage.german(context))));
        int routineIndex = 0;
        for (DecisionForecast.RoutineChoice routine : DecisionForecast.routineChoices(
                AppLanguage.german(context))) {
            boolean selected = routine.delivery.equals(selectedDelivery);
            LinearLayout row = pickerRow(context, ++routineIndex,
                    routine.label(), selected ? routine.logic + " · "
                            + MatchLabExhibit.guideWord("selected",
                                    AppLanguage.german(context))
                            : routine.logic, selected);
            row.setTag("sim.guided.routine." + routine.delivery);
            row.setContentDescription(routine.label() + ". " + routine.logic
                    + (selected ? SimGuidedChrome.selectedSuffix(
                            AppLanguage.german(context)) : ""));
            if (onPick != null) row.setOnClickListener(v -> onPick.onPick(routine.delivery));
            card.addView(row);
            if (selected && ScaffoldingPolicy.hintsVisible(stage, hintAsked)) {
                card.addView(MatchLabExhibit.plaqueLine(context,
                        MatchLabExhibit.guideWord("readLabel",
                                AppLanguage.german(context)),
                        DecisionForecast.forRoutine(state, routine, AppLanguage.german(context)).line()));
            }
        }
        return card;
    }

    private static LinearLayout pickerRow(Context context, int index,
                                          String label, String detail,
                                          boolean selected) {
        LinearLayout row = MatchLabExhibit.indexRow(context,
                String.format(java.util.Locale.US, "%02d", index),
                label, detail, selected);
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        return row;
    }

    /**
     * Debrief card (stage 3): rubric axes, luck read, outcome, lesson, and —
     * when the host supplied Coach K — the challenge button / reply. The reply
     * text is the host's to fetch through {@link DecisionDebrief#requestChallenge};
     * an unavailable Coach K shows its plain reason, never a faked challenge.
     */
    static LinearLayout debriefCard(Context context, DecisionDebrief.Review review,
                                    String challengeText, Runnable onChallenge) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided.debrief");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                SimGuidedChrome.debriefHead(german)));
        card.addView(MatchLabExhibit.head(context,
                MatchLabExhibit.guideWord("roomHead", german)));
        if (review == null) {
            card.addView(MatchLabExhibit.emptyPlaque(context,
                    MatchLabExhibit.guideWord("emptyHead", german),
                    SimGuidedChrome.debriefEmpty(german)));
            return card;
        }
        card.addView(MatchLabExhibit.uncertaintyPlaque(context, german,
                MatchLabExhibit.guideWord("readBody", german)));
        card.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.guideWord("readLabel", german),
                review.text()));
        if (challengeText != null && !challengeText.isEmpty()) {
            card.addView(MatchLabExhibit.plaqueLine(context,
                    SimGuidedChrome.coachKChallenges(german),
                    challengeText));
        } else if (onChallenge != null) {
            TextView ask = MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(context,
                    SimGuidedChrome.coachKButton(AppLanguage.german(context)), onChallenge));
            ask.setTag("sim.guided.coachk");
            card.addView(ask);
        }
        return card;
    }

    /**
     * Decision timeline: every committed call in minute order with its luck read,
     * so the match reads as a sequence of decisions, not just events.
     */
    static LinearLayout decisionTimeline(Context context,
                                         List<ScaffoldingEvidenceStore.PortfolioEntry> entries) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.setTag("sim.guided.timeline");
        boolean german = AppLanguage.german(context);
        card.addView(MatchLabExhibit.label(context,
                SimGuidedChrome.timelineHead(german)));
        card.addView(MatchLabExhibit.head(context,
                MatchLabExhibit.guideWord("roomHead", german)));
        if (entries == null || entries.isEmpty()) {
            card.addView(MatchLabExhibit.emptyPlaque(context,
                    MatchLabExhibit.guideWord("emptyHead", german),
                    SimGuidedChrome.timelineEmpty(german)));
            return card;
        }
        // Portfolio reads newest-first; the timeline reads in match order.
        int n = 0;
        for (int i = entries.size() - 1; i >= 0; i--) {
            ScaffoldingEvidenceStore.PortfolioEntry e = entries.get(i);
            card.addView(MatchLabExhibit.indexRow(context,
                    String.format(java.util.Locale.US, "%02d", ++n),
                    e.line(), "", false));
        }
        return card;
    }


    /**
     * Momentum graph: one gold point per stretch (momentum −5..5 after it),
     * zero line in muted purple, decision minutes on the axis. The shape of the
     * match, read at a glance; the spoken summary carries the same facts.
     */
    static final class MomentumGraphView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<SimStretch> stretches;
        private List<SimDecision> decisions;

        MomentumGraphView(Context context) {
            super(context);
            setMinimumHeight(PremiumUi.dp(context, 96));
        }

        void bind(List<SimStretch> log, List<SimDecision> calls) {
            stretches = log;
            decisions = calls;
            setContentDescription(summary());
            invalidate();
        }

        String summary() {
            boolean german = AppLanguage.german(getContext());
            if (stretches == null || stretches.isEmpty()) {
                return SimGuidedChrome.momentumSummaryEmpty(german);
            }
            StringBuilder sb = new StringBuilder(
                    SimGuidedChrome.momentumSummaryHead(german));
            for (SimStretch s : stretches) {
                sb.append(", ").append(s.nextState.minute)
                        .append(SimGuidedChrome.momentumWord(german))
                        .append(s.momentum > 0 ? "+" : "").append(s.momentum);
            }
            return sb.append(".").toString();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, Math.max(PremiumUi.dp(getContext(), 96),
                    MeasureSpec.getSize(heightSpec)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float pad = PremiumUi.dp(getContext(), 16);
            float midY = h / 2f;
            // On the room ground: hairline axis only, no boxed
            // surface fill behind the data.
            paint.setColor(TrequoTheme.BORDER);
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 1));
            canvas.drawLine(pad, midY, w - pad, midY, paint);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(PremiumUi.dp(getContext(), 10));
            if (stretches == null || stretches.isEmpty()) return;
            float usableW = w - 2 * pad;
            float usableH = h - 2 * pad;
            float prevX = pad;
            float prevY = midY;
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 2));
            for (int i = 0; i < stretches.size(); i++) {
                SimStretch s = stretches.get(i);
                float x = pad + usableW * (s.nextState.minute / 90f);
                float y = midY - (s.momentum / 5f) * (usableH / 2f);
                paint.setColor(CREAM);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(prevX, prevY, x, y, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, PremiumUi.dp(getContext(), 4), paint);
                paint.setColor(CREAM);
                canvas.drawText(s.nextState.minute + "'", x - PremiumUi.dp(getContext(), 8),
                        h - PremiumUi.dp(getContext(), 4), paint);
                prevX = x;
                prevY = y;
            }
        }
    }

    /**
     * Pitch strip: the switch drawn on the pitch canvas — our line height for
     * the selected option (press high pushes the gold line up, sit deep drops
     * it), shape dots behind it, attacking left to right. Schematic, labelled
     * as such in the spoken summary.
     */
    static final class PitchStripView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String optionId = "";
        private String shape = "";

        PitchStripView(Context context) {
            super(context);
            setMinimumHeight(PremiumUi.dp(context, 72));
        }

        void bind(String option, String shapeLabel) {
            optionId = option == null ? "" : option;
            shape = shapeLabel == null ? "" : shapeLabel;
            boolean german = AppLanguage.german(getContext());
            setContentDescription(SimGuidedChrome.pitchStripDescription(
                    lineWord(optionId, german), shape, german));
            invalidate();
        }

        /** Line height 0 (our goal) .. 1 (their goal) for an option. Pure, tested. */
        static float lineHeightFor(String option) {
            if (option == null) return 0.5f;
            switch (option) {
                case MatchSimulatorEngine.OPTION_PRESS_HIGH:
                case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
                case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
                    return 0.72f;
                case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
                    return 0.62f;
                case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
                case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
                case MatchSimulatorEngine.OPTION_GO_LONG:
                    return 0.55f;
                case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
                case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
                case MatchSimulatorEngine.OPTION_KEEP_SHAPE:
                case MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS:
                    return 0.48f;
                case MatchSimulatorEngine.OPTION_PULL_BACK:
                    return 0.38f;
                case MatchSimulatorEngine.OPTION_DROP_DEEP:
                case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                    return 0.26f;
                default:
                    return 0.5f;
            }
        }

        static String lineWord(String option) {
            return lineWord(option, false);
        }

        static String lineWord(String option, boolean german) {
            return SimGuidedChrome.lineWord(lineHeightFor(option), german);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec),
                    Math.max(PremiumUi.dp(getContext(), 72), MeasureSpec.getSize(heightSpec)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            // Pitch stripes, green reserved for the pitch.
            int stripes = 8;
            for (int i = 0; i < stripes; i++) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i % 2 == 0 ? TrequoTheme.PITCH_A : TrequoTheme.PITCH_B);
                canvas.drawRect(w * i / stripes, 0, w * (i + 1) / stripes, h, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(TrequoTheme.PITCH_LINE);
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 1));
            canvas.drawLine(w / 2f, 0, w / 2f, h, paint);
            canvas.drawCircle(w / 2f, h / 2f, h * 0.28f, paint);
            // Our line: cream, at the option's height; shape dots behind it.
            float lineX = w * lineHeightFor(optionId);
            paint.setColor(CREAM);
            paint.setStrokeWidth(PremiumUi.dp(getContext(), 3));
            canvas.drawLine(lineX, PremiumUi.dp(getContext(), 6), lineX, h - PremiumUi.dp(getContext(), 6), paint);
            paint.setStyle(Paint.Style.FILL);
            int dots = 4;
            for (int i = 0; i < dots; i++) {
                float y = h * (i + 1) / (dots + 1f);
                canvas.drawCircle(lineX - PremiumUi.dp(getContext(), 14), y, PremiumUi.dp(getContext(), 4), paint);
            }
            paint.setColor(CREAM);
            paint.setTextSize(PremiumUi.dp(getContext(), 10));
            canvas.drawText(SimGuidedChrome.ourLine(AppLanguage.german(getContext()))
                    + lineWord(optionId, AppLanguage.german(getContext())), PremiumUi.dp(getContext(), 8),
                    PremiumUi.dp(getContext(), 14), paint);
            if (!shape.isEmpty()) {
                canvas.drawText(shape, w - PremiumUi.dp(getContext(), 44), h - PremiumUi.dp(getContext(), 6), paint);
            }
        }
    }
}
