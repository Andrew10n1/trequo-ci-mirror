package com.pitchcraft.coach;

/* Retractable coach-insight component for the Tactical Board (2026-11-29).
   Board identity: the pitch stays the interface, menus retract. This panel is a
   thin overlay with a tap-to-expand detail drawer; by default only the reason for
   the matched scenario is shown. Every line comes from the authored board
   templates passed in and the board's own snapshot — no network, no AI call, no
   writes, no invented player, match event or outcome.
   Integrator hook in AnalyseHub (not touched here):
       SmartScenarioPanel panel = new SmartScenarioPanel(a, a.curriculum.boardTemplates());
       into.addView(panel); panel.bind(problemText, board);
   call panel.refresh(board) from the existing board-change listener. */

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;

final class SmartScenarioPanel extends LinearLayout {

    private final JSONObject templates;
    private String problem = "";
    private boolean expanded;
    private SmartScenarioEngine.Match match;
    private PitchBoardView board;
    private final SmartCoachBand coachBand;
    /** The picked option of the decision question, and which question it belongs to. */
    private int decisionPick = -1;
    private String decisionKey = "";

    /** Tools/preview constructor: no authored templates, so no match is shown. */
    SmartScenarioPanel(Context context) {
        this(context, null);
    }

    SmartScenarioPanel(Context context, JSONObject authoredTemplates) {
        super(context);
        this.templates = authoredTemplates;
        setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(12f * getResources().getDisplayMetrics().density);
        setPadding(pad, pad, pad, pad);
        setBackgroundColor(Color.TRANSPARENT); // never cover the pitch with a generic card
        coachBand = SmartCoachBand.forEnvironment(context, CoachIntelligenceEvidence.ENV_BOARD, null);
        addView(coachBand); // collapsed band; the pitch remains the primary interface
        refresh(null);
    }

    SmartCoachBand coachBand() { return coachBand; }

    /** Challenge the reading on this board with Coach K — passed through to the coach band. Lane E. */
    void setOnAskCoach(Runnable action) {
        coachBand.setOnAskCoach(action);
    }

    void bind(String problemText, PitchBoardView board) {
        this.problem = problemText == null ? "" : problemText;
        refresh(board);
    }

    void setExpanded(boolean value) { expanded = value; refresh(); }
    boolean isExpanded() { return expanded; }

    void refresh(PitchBoardView source) { this.board = source; refresh(); }

    private void refresh() {
        boolean german = AppLanguage.german(getContext());
        removeAllViews();
        if (coachBand != null) addView(coachBand); // survives every board change
        match = SmartScenarioEngine.match(SmartScenarioData.templates(templates), problem,
                DrillLinkData.problemTags(problem));

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        View rule = new View(getContext());
        rule.setBackgroundColor(TrequoTheme.INFO);
        row.addView(rule, new LinearLayout.LayoutParams(PremiumUi.dp(getContext(), 3), -1));
        LinearLayout copy = new LinearLayout(getContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(TrequoUi.text(getContext(), german ? "TREQUO INTELLIGENZ" : "TREQUO INTELLIGENCE",
                TrequoTheme.TEXT_LABEL, TrequoTheme.INFO, true));
        TextView why = TrequoUi.text(getContext(), german ? "Warum dieses Szenario" : "Why this scenario",
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
        why.setTypeface(TrequoType.display(getContext()));
        copy.addView(why);
        copy.addView(TrequoUi.text(getContext(), german ? "Szenario-Passung — aus autorisierten Tafel-Vorlagen" : "Scenario fit — from authored board templates",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));

        if (match == null) {
            copy.addView(TrequoUi.text(getContext(), german ? "Noch keine Passung" : "Nothing matched yet",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            copy.addView(TrequoUi.text(getContext(),
                    german ? "Keine autorisierte Tafel-Vorlage passt zu diesem Problem. Nichts wurde erzeugt — wähle selbst eine Vorlage."
                            : "No authored board template matched this problem. Nothing was generated — choose a template yourself.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            row.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            addView(row);
            return;
        }

        copy.addView(TrequoUi.text(getContext(),
                TacticalBoardTools.boardTemplateLabel(match.template.name, german) + " · "
                        + SmartScenarioEngine.themeLabels(match.sharedTags, german),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        TextView toggle = TrequoUi.text(getContext(), expanded ? (german ? "Lesart ausblenden  ⌃" : "Hide the reading  ⌃")
                        : (german ? "Lesart anzeigen  ⌄" : "Show the reading  ⌄"),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.INFO, true);
        toggle.setMinHeight(PremiumUi.dp(getContext(), 48));
        toggle.setContentDescription(expanded ? toggle.getContext().getString(R.string.cd_hide_scenario_reading) : toggle.getContext().getString(R.string.cd_show_scenario_reading));
        TrequoA11y.buttonRole(toggle);
        toggle.setOnClickListener(v -> setExpanded(!expanded));
        copy.addView(toggle);
        row.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addView(row);

        if (!expanded) return;
        SmartScenarioEngine.Phase setup = match.template.phases.isEmpty() ? null : match.template.phases.get(0);
        SmartScenarioEngine.Phase solution = SmartScenarioData.authoredPhase(match.template, 1);
        show(SmartScenarioEngine.constraints(solution, null, 0, german), 3);
        show(SmartScenarioEngine.opponentResponse(setup, solution, german), 3);
        int activePhase = board != null ? board.activePhase() : 1;
        if (board != null) {
            int phase = board.activePhase();
            SmartScenarioEngine.Evaluation evaluation = SmartScenarioEngine.evaluate(
                    SmartScenarioData.authoredPhase(match.template, phase),
                    SmartScenarioData.boardPhase(board.snapshot().optJSONArray("phases").optJSONObject(phase), phase),
                    german);
            show(evaluation.lines, 3);
        }
        // A decision question for the active phase (audit fix #28): cues, options from the
        // authored arrows, and a measurement — never a verdict — for the option picked.
        SmartScenarioEngine.DecisionQuestion dq = SmartScenarioEngine.decisionQuestion(match.template, activePhase, german);
        if (dq != null) {
            String key = match.template.name + "|" + activePhase;
            if (!key.equals(decisionKey)) {
                decisionKey = key;
                decisionPick = -1;
            }
            addView(TrequoUi.text(getContext(), german ? "Entscheide" : "Decide",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
            addView(TrequoUi.text(getContext(), dq.question,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
            show(dq.cues, 3);
            for (int i = 0; i < dq.options.size(); i++) {
                final int pick = i;
                addView(TrequoUi.secondaryButton(getContext(), dq.options.get(i), () -> {
                    decisionPick = pick;
                    refresh();
                }));
            }
            if (decisionPick >= 0 && decisionPick < dq.feedback.size()) {
                addView(TrequoUi.text(getContext(), (german ? "Du hast gewählt: " : "You chose: ") + dq.options.get(decisionPick),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, true));
                addView(TrequoUi.text(getContext(), dq.feedback.get(decisionPick),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            }
            addView(TrequoUi.text(getContext(),
                    german ? "Eine Messung der Wahl, kein Urteil — die Vorlage zeigt eine Lösung, sie bewertet dich nicht."
                            : "A measurement of the choice, not a verdict — the template shows a solution, it does not grade you.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
        addView(TrequoUi.text(getContext(),
                german ? "Gemessen aus gespeicherten Koordinaten, keine Behauptung, dass eine Lösung funktioniert hat. Kein Erfolg und kein Können wird abgeleitet."
                        : "Measured from stored coordinates, not a claim that a solution worked. No success or mastery is inferred.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
    }

    private void show(List<String> lines, int max) {
        for (int i = 0; i < lines.size() && i < max; i++) {
            addView(TrequoUi.text(getContext(), "· " + lines.get(i),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
    }

}
