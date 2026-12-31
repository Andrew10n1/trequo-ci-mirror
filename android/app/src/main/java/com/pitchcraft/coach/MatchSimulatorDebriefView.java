package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

/**
 * The visual full-time debrief (Lane 4, Match Simulator, 2026-12-03).
 *
 * <p>Visual-first, icon-first, minimal text. One scroll of pictures and one-liners:
 * the claimed-vs-actual pitch (planned triggers vs what happened, exposure spots),
 * the loop's evidence pitch and rubric shape (reused {@link FeedbackPitchView} and
 * {@link FeedbackRubricView} — no second visual language), the Coach K challenge card
 * docked by its anchor beside the half-time adjustment, what improved, what to work
 * on next, and the next focus from {@link SessionDebrief}.
 *
 * <p>It must CHALLENGE: exposed principles are shown as exposed, in red, with the
 * recorded counts — never flattered, never smoothed over. "Training model — not a
 * prediction" is on screen, and every xG number is labelled illustrative.
 *
 * <p>Composition, not a custom layout: a vertical {@link LinearLayout} holding the
 * reused loop views plus compact text rows. The only custom drawing is
 * {@link ClaimedVsActualPitchView}, which plots the sim's own x/y events (real
 * coordinates, 0..100 by 0..60, scaled onto {@link TacticalPitch}'s 105 x 68 grid)
 * — unlike logged events, sim events do carry positions, so the dots are placed
 * where the sim put them, not schematically inside a third. The claimed third is
 * the first third named in the defended note (see
 * {@link MatchSimulatorDebrief#claimedZone}), a pale cream
 * third inside the framed artwork (matchlab6 duotone: cream
 * us, muted them, red exposure crosses only, gold nowhere).
 */
public final class MatchSimulatorDebriefView extends LinearLayout {

    /** "Training model — not a prediction" — on screen, always. */
    static final String HONESTY_LINE = "Training model — not a prediction";
    static final String HONESTY_LINE_DE = "Trainingsmodell — keine Prognose";
    /** xG numbers are illustrative training numbers, never a prediction. */
    static final String XG_LABEL = "Illustrative xG (training numbers, not a prediction)";
    static final String XG_LABEL_DE =
            "Illustratives xG (Trainingszahlen, keine Prognose)";

    static String honestyLine(boolean german) {
        return german ? HONESTY_LINE_DE : HONESTY_LINE;
    }

    static String xgLabel(boolean german) {
        return german ? XG_LABEL_DE : XG_LABEL;
    }

    private TextView challengeText;
    private View challengeLabel;
    private MatchSimulatorDebrief.Outcome lastOutcome;
    private SessionDebrief lastDebrief;
    private SessionDebrief lastPrevious;
    /** The settled prediction from the setup screen, shown with the result (P0-7). */
    private String calibrationLine = "";
    private String calibrationSub = "";

    /** Called once the match's prediction has been resolved. Keeps the line through
        the stage-2 re-render, which rebuilds the whole view. */
    public void setCalibration(String line, String sub) {
        calibrationLine = line == null ? "" : line;
        calibrationSub = sub == null ? "" : sub;
        if (lastOutcome != null) setOutcome(lastOutcome, lastDebrief, lastPrevious);
    }

    public MatchSimulatorDebriefView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        int pad = PremiumUi.dp(getContext(), 24);
        setPadding(pad, PremiumUi.dp(getContext(), 32), pad,
                PremiumUi.dp(getContext(), 48));
    }

    /** Fills the view from a finished debrief. Safe to call again with a later stage. */
    public void setOutcome(MatchSimulatorDebrief.Outcome outcome,
                           SessionDebrief debrief, SessionDebrief previous) {
        removeAllViews();
        boolean german = FeedbackRubricView.german();
        if (outcome == null) {
            addView(MatchLabExhibit.emptyPlaque(getContext(),
                    MatchLabExhibit.playWord("emptyHead", german),
                    german ? "Noch keine Nachbesprechung."
                            : "No debrief yet."));
            return;
        }
        lastOutcome = outcome;
        lastDebrief = debrief;
        lastPrevious = previous;
        // Quiet score (UI lane B): huge serif lavender on negative
        // space, honesty + illustrative xG as one quiet mono line
        // under it. Gold is not spent here; it stays the one
        // accent on the claimed zone / decisive mark below.
        addView(MatchLabExhibit.label(getContext(),
                MatchLabExhibit.playWord("debriefLabel", german)));
        TextView score = line(outcome.scoreLine(german).isEmpty()
                ? (german ? "Endstand" : "Full time") : outcome.scoreLine(german),
                TrequoTheme.TEXT, 40);
        score.setTag("debrief-score");
        score.setTypeface(TrequoType.display(getContext()));
        score.setLineSpacing(0f, 1.05f);
        addView(score);
        addView(MatchLabExhibit.plaqueLine(getContext(),
                MatchLabExhibit.uncertaintyLabel(german),
                honestyLine(german) + " · " + xgLabel(german) + " "
                        + outcome.xgIllustrativeFor + " – "
                        + outcome.xgIllustrativeAgainst));
        addView(MatchLabExhibit.chainStrip(getContext(), german));
        addView(MatchLabExhibit.capabilityPlaque(getContext(), german));
        if (!calibrationLine.isEmpty()) {
            addView(sectionLabel(german ? "Vorhergesagt vs. tatsächlich"
                    : "Predicted vs actual"));
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    MatchLabExhibit.playWord("readLabel", german),
                    calibrationLine));
            if (!calibrationSub.isEmpty()) {
                addView(MatchLabExhibit.plaqueLine(getContext(),
                        MatchLabExhibit.uncertaintyLabel(german),
                        calibrationSub));
            }
        }
        addView(spacer(PremiumUi.dp(getContext(), 12)));

        // Claimed vs actual: the whole match as framed artwork,
        // caption in words under the frame, data as plaque.
        addView(sectionLabel(german ? "Behauptet vs. tatsächlich" : "Claimed vs actual"));
        LinearLayout artwork = MatchLabExhibit.artworkFrame(getContext(),
                MatchLabExhibit.debriefCaption(german));
        ClaimedVsActualPitchView pitch = new ClaimedVsActualPitchView(getContext());
        pitch.setMatch(outcome.allEvents,
                MatchSimulatorDebrief.claimedZone(outcome.defendedNote), german);
        artwork.addView(pitch);
        addView(artwork);
        addView(spacer(PremiumUi.dp(getContext(), 12)));

        // The loop's own visuals: second-half evidence + rubric shape.
        if (outcome.loopResult != null) {
            if (outcome.loopResult.pitchModel != null) {
                addView(sectionLabel(german ? "Belege der zweiten Hälfte" : "Second-half evidence"));
                FeedbackPitchView evidence = new FeedbackPitchView(getContext());
                evidence.setModel(outcome.loopResult.pitchModel);
                LinearLayout evidenceFrame = MatchLabExhibit.artworkFrame(
                        getContext(), MatchLabExhibit.debriefCaption(german));
                evidenceFrame.addView(evidence);
                addView(evidenceFrame);
                addView(spacer(PremiumUi.dp(getContext(), 8)));
            }
            if (outcome.loopResult.rubric != null) {
                addView(sectionLabel((FeedbackRubricView.german() ? "Rubrik · " : "Rubric · ")
                        + FeedbackRubricView.captionFor(FeedbackRubricView.german())));
                FeedbackRubricView radar = new FeedbackRubricView(getContext(),
                        outcome.loopResult.rubric);
                LinearLayout rubricFrame = MatchLabExhibit.artworkFrame(
                        getContext(), MatchLabExhibit.playWord(
                                "readLabel", german));
                rubricFrame.addView(radar);
                addView(rubricFrame);
                addView(spacer(PremiumUi.dp(getContext(), 8)));
            }
            if (outcome.loopResult.dataCheck != null) {
                addView(MatchLabExhibit.plaqueLine(getContext(),
                        german ? "Daten" : "Data",
                        outcome.loopResult.verdictName()));
            }
        }
        addView(spacer(PremiumUi.dp(getContext(), 12)));

        // Principle findings: exposed in red, held in green, untested muted. Never flattered.
        addView(sectionLabel(german ? "Prinzipien — haben sie gehalten?"
                : "Principles — did they hold?"));
        if (outcome.findings.isEmpty()) {
            addView(MatchLabExhibit.emptyPlaque(getContext(),
                    MatchLabExhibit.playWord("emptyHead", german),
                    german ? "Das Modell nannte keine Prinzipien zur Prüfung."
                            : "The model named no principles to check."));
        }
        for (MatchSimulatorDebrief.PrincipleFinding f : outcome.findings) {
            addView(findingRow(f, german));
        }
        if (outcome.exploited != null) {
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    german ? "Ausgenutzt" : "Exploited",
                    outcome.exploited.text));
        }
        int adaptationNo = 0;
        for (String adaptation : outcome.adaptations) {
            adaptationNo++;
            addView(MatchLabExhibit.indexRow(getContext(),
                    adaptationNo < 10 ? "0" + adaptationNo : "" + adaptationNo,
                    german ? "Sie haben sich angepasst" : "They adapted",
                    adaptation, false));
        }
        addView(spacer(PremiumUi.dp(getContext(), 12)));

        // Half-time adjustment + the Coach K challenge docked beside it by its anchor.
        addView(sectionLabel(german ? "Anpassung zur Halbzeit" : "Half-time adjustment"));
        if (outcome.defendedNotePresent) {
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    MatchLabExhibit.halfWord("defendLabel", german),
                    "\u201c" + outcome.defendedNote + "\u201d"));
        } else {
            addView(MatchLabExhibit.emptyPlaque(getContext(),
                    MatchLabExhibit.playWord("emptyHead", german),
                    german ? "Zur Halbzeit wurde keine Anpassung verteidigt."
                            : "No adjustment was defended at half-time."));
        }
        challengeLabel = sectionLabel("Coach K · " + MatchSimulatorDebrief.ANCHOR_HALF_TIME);
        addView(challengeLabel);
        // Plaque, not the old glass card: cream serif words on
        // the room ground under a hairline, same challenge text.
        challengeText = line(challengeLine(outcome, german), PremiumUi.CREAM, 19);
        challengeText.setTypeface(TrequoType.display(getContext()));
        challengeText.setBackground(MatchLabExhibit.hairlineTop(getContext()));
        challengeText.setPadding(0, PremiumUi.dp(getContext(), 16), 0,
                PremiumUi.dp(getContext(), 16));
        addView(challengeText);
        addView(spacer(PremiumUi.dp(getContext(), 12)));

        // Decision quality: counterfactual grades + sensitivity. A fragile
        // verdict is shown as WITHIN_NOISE beside the unperturbed grade —
        // the model does not hand over a ranking its own uncertainty flips.
        if (!outcome.counterfactuals.isEmpty() || !outcome.sensitivities.isEmpty()) {
            addView(sectionLabel(german ? "Entscheidungsqualität" : "Decision quality"));
            if (!outcome.counterfactuals.isEmpty()) {
                addView(summaryLine(outcome.decisionQualityLine(german)));
                for (SimCounterfactual.Grade grade : outcome.counterfactuals) {
                    addView(minuteRow(grade.minute, grade.line(german),
                            TrequoTheme.TEXT_MUTED));
                }
            }
            // Calibration honesty: the hold-out check beside the grades, so
            // the learner sees what the rates were (and were not) validated on.
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    MatchLabExhibit.uncertaintyLabel(german),
                    SimCalibrationHarness.holdOut().summaryLine(german)));
            if (!outcome.sensitivities.isEmpty()) {
                addView(summaryLine(outcome.sensitivityLine(german)));
                for (SimSensitivity.Result result : outcome.sensitivities) {
                    int color = PremiumUi.CREAM;
                    // Stability is carried by the sentence in words;
                    // no green/amber verdict colour in the room.
                    addView(minuteRow(result.baseline.minute,
                            result.line(german), color));
                }
            }
            addView(spacer(PremiumUi.dp(getContext(), 12)));
        }

        // Philosophy lab, surfaced (UI lane B): the report was
        // computed on every debrief and never shown. Summary as
        // quiet serif, evidence as hairline rows, next experiment
        // last (feedbackLines order is the lab's own).
        List<String> philosophy = outcome.philosophyLines(german);
        if (!philosophy.isEmpty()) {
            View head = sectionLabel(german
                    ? "Deine Philosophie, geprüft"
                    : "Your philosophy, tested");
            head.setTag("debrief-philosophy");
            addView(head);
            addView(summaryLine(philosophy.get(0)));
            for (int i = 1; i < philosophy.size(); i++) {
                addView(MatchLabExhibit.plaqueLine(getContext(),
                        MatchLabExhibit.playWord("readLabel", german),
                        philosophy.get(i)));
            }
            addView(spacer(PremiumUi.dp(getContext(), 12)));
        }

        // What improved, what to work on, next focus.
        addView(sectionLabel(german ? "Was sich verbessert hat" : "What improved"));
        List<String> improved = MatchSimulatorDebrief.improvedLines(
                debrief, previous, german);
        if (improved.isEmpty()) {
            addView(MatchLabExhibit.emptyPlaque(getContext(),
                    MatchLabExhibit.playWord("emptyHead", german),
                    german ? "Nichts hat sich gegenüber der letzten Session verbessert."
                            : "Nothing improved vs the last session."));
        }
        int improvedNo = 0;
        for (String s : improved) {
            improvedNo++;
            addView(MatchLabExhibit.indexRow(getContext(),
                    improvedNo < 10 ? "0" + improvedNo : "" + improvedNo,
                    s, null, false));
        }
        addView(spacer(PremiumUi.dp(getContext(), 8)));
        addView(sectionLabel(german ? "Als nächstes bearbeiten" : "Work on next"));
        List<String> workOn = MatchSimulatorDebrief.workOnLines(debrief, german);
        if (workOn.isEmpty()) {
            addView(MatchLabExhibit.emptyPlaque(getContext(),
                    MatchLabExhibit.playWord("nextStep", german),
                    german ? "Noch kein Fokus — schließe eine Session ab, um einen zu setzen."
                            : "No focus yet — finish a session to set one."));
        }
        int workNo = 0;
        for (String s : workOn) {
            workNo++;
            addView(MatchLabExhibit.indexRow(getContext(),
                    workNo < 10 ? "0" + workNo : "" + workNo,
                    s, null, false));
        }
        if (outcome.difficultyAfter != outcome.difficultyBefore) {
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    german ? "Schwierigkeit" : "Difficulty",
                    outcome.difficultyBefore
                            + (german ? " auf " : " to ")
                            + outcome.difficultyAfter
                            + (german ? " für das nächste Spiel."
                                    : " for the next match.")));
        } else {
            addView(MatchLabExhibit.plaqueLine(getContext(),
                    german ? "Schwierigkeit" : "Difficulty",
                    (german ? "Bleibt bei " : "Holds at ")
                            + outcome.difficultyAfter
                            + (german ? " für das nächste Spiel."
                                    : " for the next match.")));
        }
    }

    /** Serif summary: the one sentence a section is remembered by. */
    private TextView summaryLine(String text) {
        TextView v = line(text, TrequoTheme.TEXT, 20);
        v.setTypeface(TrequoType.display(getContext()));
        v.setLineSpacing(0f, 1.15f);
        v.setPadding(0, PremiumUi.dp(getContext(), 4), 0,
                PremiumUi.dp(getContext(), 8));
        return v;
    }

    /** Minute column + sentence: numbers as art, text never a dump.
     *  TalkBack keeps the whole original line. */
    private View minuteRow(int minute, String fullLine, int markColor) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setContentDescription(fullLine);
        TextView min = line(minute + "'", markColor, 20);
        min.setTypeface(TrequoType.display(getContext()));
        min.setFontFeatureSettings("tnum");
        min.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(min, new LayoutParams(
                PremiumUi.dp(getContext(), 56),
                LayoutParams.WRAP_CONTENT));
        TextView body = line(stripMinutePrefix(fullLine),
                TrequoTheme.TEXT_MUTED, 13);
        body.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(body, new LayoutParams(0,
                LayoutParams.WRAP_CONTENT, 1f));
        row.setPadding(0, PremiumUi.dp(getContext(), 8), 0,
                PremiumUi.dp(getContext(), 8));
        return row;
    }

    /** "12': rest" -> "rest"; lines without the prefix pass whole. Pure. */
    static String stripMinutePrefix(String line) {
        if (line == null) return "";
        int cut = line.indexOf("': ");
        return cut > 0 && cut <= 4 ? line.substring(cut + 3) : line;
    }

    /** The challenge line: the challenge text, or the plain unavailable reason. */
    static String challengeLine(MatchSimulatorDebrief.Outcome outcome) {
        return challengeLine(outcome, false);
    }

    static String challengeLine(MatchSimulatorDebrief.Outcome outcome, boolean german) {
        if (outcome == null) return "";
        if (outcome.challenge != null && !outcome.challenge.text.trim().isEmpty()) {
            return outcome.challenge.text;
        }
        if (!outcome.challengeUnavailable.isEmpty()) return outcome.challengeUnavailable;
        return german ? "Coach K denkt nach…" : "Coach K is thinking…";
    }

    /**
     * Quiet section head: hairline rule, then mono sentence-case label,
     * untracked — the same grammar as the Lesson reader. No shouted
     * tracked-caps eyebrows anywhere on the debrief.
     */
    static View quietSectionHead(Context context, String text) {
        LinearLayout head = new LinearLayout(context);
        head.setOrientation(VERTICAL);
        View rule = new View(context);
        rule.setTag("debrief-section-rule");
        rule.setBackgroundColor(TrequoTheme.BORDER);
        head.addView(rule, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.max(1, PremiumUi.dp(context, 1))));
        TextView serif = MatchLabExhibit.head(context, text);
        serif.setPadding(0, PremiumUi.dp(context, 8), 0,
                PremiumUi.dp(context, 6));
        head.addView(serif);
        return head;
    }

    private View sectionLabel(String text) {
        return quietSectionHead(getContext(), text);
    }

    private View findingRow(MatchSimulatorDebrief.PrincipleFinding f, boolean german) {
        String status = f.status == MatchSimulatorDebrief.FindingStatus.HELD
                ? "held" : f.status == MatchSimulatorDebrief.FindingStatus.EXPOSED
                ? "exposed" : "untested";
        String mark = MatchLabExhibit.statusWord(status, german);
        String body = f.paperFlagged
                ? getContext().getString(R.string.lint_a_simulator_flagged, mark, f.text, f.evidence)
                : f.text + " " + f.evidence;
        return MatchLabExhibit.plaqueLine(getContext(), mark, body);
    }

    private TextView line(String text, int color, int sp) {
        TextView v = new TextView(getContext());
        v.setText(text == null ? "" : text);
        v.setTextColor(color);
        v.setTextSize(sp);
        // Breathing room: rows never touch; multi-line rows read as prose.
        v.setLineSpacing(0f, 1.15f);
        int rowPad = PremiumUi.dp(getContext(), 2);
        v.setPadding(0, rowPad, 0, rowPad);
        return v;
    }

    private View spacer(int px) {
        View v = new View(getContext());
        v.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, px));
        return v;
    }


    /**
     * The whole match on the pitch: every sim event at its own x/y, exposure events
     * as red crosses, the claimed third (first third named in the defended note)
     * pale cream. Sim coordinates are 0..100 by 0..60; the grid is TacticalPitch's
     * 105 x 68, so x scales by 1.05 and y by 68/60.
     */
    static final class ClaimedVsActualPitchView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<SimEvent> events = Collections.emptyList();
        private int claimedZone = -1;

        ClaimedVsActualPitchView(Context context) {
            super(context);
            // Room ground shows through the frame: no broadcast
            // plate fill behind the artwork (matchlab6).
            setBackgroundColor(android.graphics.Color.TRANSPARENT);
        }

        void setMatch(List<SimEvent> events, int claimedZone) {
            setMatch(events, claimedZone, false);
        }

        void setMatch(List<SimEvent> events, int claimedZone, boolean german) {
            this.events = events == null ? Collections.<SimEvent>emptyList() : events;
            this.claimedZone = claimedZone;
            setContentDescription(german
                    ? "Simulierte Spielereignisse auf dem Feld. "
                            + (claimedZone < 0 ? "Kein Drittel wurde behauptet."
                                    : "Behauptetes Drittel: " + claimedZone + ".")
                            + " Rote Kreuze markieren offengelegte Restverteidigung."
                    : "Simulated match events on the pitch. "
                            + (claimedZone < 0 ? "No third was claimed."
                                    : "Claimed third: " + claimedZone + ".")
                            + " Red crosses mark rest-defence exposure.");
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int pitchH = Math.round((w - 2 * PremiumUi.dpFloat(getContext(), 12)) * TacticalPitch.WIDTH_M / TacticalPitch.LENGTH_M);
            setMeasuredDimension(w, pitchH + Math.round(2 * PremiumUi.dpFloat(getContext(), 12)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 12 * d;
            float pw = getWidth() - 2 * pad;
            float ph = getHeight() - 2 * pad;
            paint.setColor(TrequoWorld.ANALYSE.muted());
            TacticalPitch.drawPitch(canvas, paint, pad, pad, pw, ph);
            if (claimedZone >= 0 && claimedZone < 3) {
                float zw = pw / 3f;
                float zx = pad + claimedZone * zw;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((PremiumUi.CREAM & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_25);
                canvas.drawRect(zx, pad, zx + zw, pad + ph, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, 2 * d));
                paint.setColor(PremiumUi.CREAM);
                canvas.drawRect(zx, pad, zx + zw, pad + ph, paint);
            }
            for (SimEvent e : events) {
                if (e == null) continue;
                float gx = e.x * 1.05f; // 0..100 -> 0..105
                float gy = e.y * (TacticalPitch.WIDTH_M / 60f); // 0..60 -> 0..68
                float x = pad + (gx / TacticalPitch.LENGTH_M) * pw;
                float y = pad + (gy / TacticalPitch.WIDTH_M) * ph;
                if (SimEvent.TYPE_EXPOSURE.equals(e.type)) {
                    float r = Math.max(5f, 5 * d);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(2f, 2 * d));
                    paint.setColor(TrequoTheme.ERROR);
                    canvas.drawLine(x - r, y - r, x + r, y + r, paint);
                    canvas.drawLine(x - r, y + r, x + r, y - r, paint);
                } else if (SimEvent.TYPE_GOAL.equals(e.type)) {
                    float r = Math.max(5f, 5 * d);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor("them".equals(e.team) ? TrequoTheme.TEXT_MUTED : PremiumUi.CREAM);
                    canvas.drawCircle(x, y, r, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1.5f, 1.5f * d));
                    paint.setColor(PremiumUi.CREAM);
                    canvas.drawCircle(x, y, r, paint);
                } else {
                    float r = Math.max(3.5f, 3.5f * d);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor("them".equals(e.team) ? TrequoTheme.TEXT_MUTED : PremiumUi.CREAM);
                    canvas.drawCircle(x, y, r, paint);
                }
            }
        }

    }
}
