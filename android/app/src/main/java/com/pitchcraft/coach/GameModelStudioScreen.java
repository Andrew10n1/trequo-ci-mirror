package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Game Model studio, wired to {@link GameScenarioEngine}: what each answer to a trigger does (G1
 * consequences), the contradiction checker by hierarchy level (G2), a simulated run of five fixed
 * triggers, and models side by side (G3). It analyses the coach's own model
 * ({@link GameModelAdapter}) or one of three authored presets, which are starting points and never
 * saved unless the coach asks. Every consequence is an authored illustration, not match data and
 * not an expert's verdict; the footer says so. Programmatic Views in the Create (workshop) world.
 */
final class GameModelStudioScreen {
    static final String[] TABS = {"Consequences", "Checker", "Simulate", "Compare"};
    private static final String YOURS = "yours";

    private final MainActivity a;
    private final LinearLayout root;
    private int tab;
    private String source = YOURS;
    private int opp = -1;
    private String phase = GameLabEngine.PHASES[0];
    private String trigger = "goalKick";

    GameModelStudioScreen(MainActivity activity) {
        this.a = activity;
        this.root = ProToolUi.column(activity);
    }

    void render() {
        ProToolUi.use(TrequoWorld.CREATE);
        a.body.addView(root, new LinearLayout.LayoutParams(-1, -2));
        if (GameModelAdapter.isEmpty(GameModelAdapter.load(a.store))) source = GameScenarioEngine.PRESET_KEYS[0];
        paint();
    }

    private GameLabEngine.Model model() {
        for (String k : GameScenarioEngine.PRESET_KEYS) if (k.equals(source)) return GameScenarioEngine.preset(k);
        return GameModelAdapter.load(a.store);
    }

    private String sourceName() {
        for (int i = 0; i < GameScenarioEngine.PRESET_KEYS.length; i++) {
            if (GameScenarioEngine.PRESET_KEYS[i].equals(source)) return GameScenarioEngine.PRESET_NAMES[i] + " (preset)";
        }
        return "Your model";
    }

    private void paint() {
        root.removeAllViews();
        LinearLayout top = ProToolUi.row(a);
        top.addView(ProToolUi.action(a, "←", "Back to the Game Model", () -> a.showPageBack("model")),
                new LinearLayout.LayoutParams(PremiumUi.dp(a, 52), PremiumUi.dp(a, 48)));
        LinearLayout titles = ProToolUi.column(a);
        titles.setPadding(PremiumUi.dp(a, 10), 0, 0, 0);
        titles.addView(ProToolUi.label(a, "Create · Learn", ProToolUi.accent()));
        titles.addView(ProToolUi.display(a, "Game model studio", 26, ProToolUi.fg()));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(top);

        root.addView(sourceRow());
        root.addView(opponentRow());
        LinearLayout tabs = ProToolUi.row(a);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            tabs.addView(ProToolUi.chip(a, TABS[i], i == tab, () -> { tab = index; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        root.addView(ProToolUi.hscroll(a, tabs), ProToolUi.lp(-1, -2, a, 0, 8, 0, 8));

        GameLabEngine.Model m = model();
        if (tab == 0) paintConsequences(m);
        else if (tab == 1) paintChecker(m);
        else if (tab == 2) paintSimulate(m);
        else paintCompare();

        TextView foot = ProToolUi.text(a, "Authored illustrations of how a principle tends to play out. Not match data, not AI, not an expert's verdict ("
                + GameScenarioEngine.REVIEW_STATUS + ").", 12, ProToolUi.muted(), false);
        foot.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        root.addView(foot);
        final String summary = GameModelAdapter.summaryLine(m);
        root.addView(CoachKSurfaceEntry.card(a, () -> CoachKContext.forGameModel(summary)));
    }

    // ---------------------------------------------------------------- selectors

    private View sourceRow() {
        LinearLayout row = ProToolUi.row(a);
        boolean hasOwn = !GameModelAdapter.isEmpty(GameModelAdapter.load(a.store));
        if (hasOwn) row.addView(ProToolUi.chip(a, "Your model", YOURS.equals(source), () -> { source = YOURS; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        for (int i = 0; i < GameScenarioEngine.PRESET_KEYS.length; i++) {
            final String key = GameScenarioEngine.PRESET_KEYS[i];
            row.addView(ProToolUi.chip(a, GameScenarioEngine.PRESET_NAMES[i], key.equals(source), () -> { source = key; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        LinearLayout box = ProToolUi.column(a);
        box.addView(ProToolUi.hscroll(a, row));
        if (!YOURS.equals(source)) {
            box.addView(ProToolUi.action(a, "Use as my model", "Replace my game model with this preset", this::confirmUsePreset),
                    ProToolUi.lp(-2, -2, a, 0, 6, 0, 0));
        }
        return box;
    }

    private void confirmUsePreset() {
        boolean hasOwn = !GameModelAdapter.isEmpty(GameModelAdapter.load(a.store));
        Runnable save = () -> {
            GameModelAdapter.save(a.store, GameScenarioEngine.preset(source));
            source = YOURS;
            a.toast("Saved as your model. Edit it in the Game Lab.");
            paint();
        };
        if (!hasOwn) { save.run(); return; }
        ActivityStage.confirmSheetDestructive(a, "Replace your model?",
                "Your current game model is overwritten. This cannot be undone.",
                "Replace", "Cancel", save);
    }

    private View opponentRow() {
        LinearLayout row = ProToolUi.row(a);
        row.addView(ProToolUi.chip(a, "No opponent", opp < 0, () -> { opp = -1; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        for (int i = 0; i < GameLabEngine.OPP_NAMES.length; i++) {
            final int index = i;
            row.addView(ProToolUi.chip(a, GameLabEngine.OPP_NAMES[i], opp == i, () -> { opp = index; paint(); }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        return ProToolUi.hscroll(a, row);
    }

    // ---------------------------------------------------------------- consequences

    private void paintConsequences(GameLabEngine.Model m) {
        LinearLayout phases = ProToolUi.row(a);
        for (int i = 0; i < GameLabEngine.PHASES.length; i++) {
            final String p = GameLabEngine.PHASES[i];
            phases.addView(ProToolUi.chip(a, GameLabEngine.PHASE_NAMES[i], p.equals(phase), () -> {
                phase = p;
                if (!GameLabEngine.triggerFitsPhase(phase, trigger)) trigger = firstTrigger(phase);
                paint();
            }), ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        root.addView(ProToolUi.hscroll(a, phases), ProToolUi.lp(-1, -2, a, 0, 0, 0, 6));
        if (!GameLabEngine.triggerFitsPhase(phase, trigger)) trigger = firstTrigger(phase);
        LinearLayout triggers = ProToolUi.row(a);
        for (int i = 0; i < GameLabEngine.TRIGGERS.length; i++) {
            final String t = GameLabEngine.TRIGGERS[i];
            if (!GameLabEngine.triggerFitsPhase(phase, t)) continue;
            triggers.addView(ProToolUi.chip(a, "When " + GameLabEngine.TRIGGER_TEXT[i], t.equals(trigger), () -> { trigger = t; paint(); }),
                    ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        root.addView(ProToolUi.hscroll(a, triggers), ProToolUi.lp(-1, -2, a, 0, 0, 0, 8));

        String own = GameScenarioEngine.answerFor(m, phase, trigger);
        root.addView(ProToolUi.text(a, own == null ? sourceName() + " has no answer to this trigger here."
                : sourceName() + " answers: " + GameLabEngine.actionText(GameLabEngine.indexOf(GameLabEngine.ACTIONS, own),
                        AnalysisConfidence.german()) + ".",
                14, ProToolUi.secondary(), false));
        for (GameScenarioEngine.Outcome o : GameScenarioEngine.outcomesFor(m, phase, trigger, opp)) {
            root.addView(outcomeCard(o), ProToolUi.lp(-1, -2, a, 0, 8, 0, 0));
        }
    }

    private static String firstTrigger(String phase) {
        for (String t : GameLabEngine.TRIGGERS) if (GameLabEngine.triggerFitsPhase(phase, t)) return t;
        return GameLabEngine.TRIGGERS[0];
    }

    private View outcomeCard(GameScenarioEngine.Outcome o) {
        LinearLayout card = ProToolUi.glass(a);
        LinearLayout head = ProToolUi.row(a);
        String action = GameLabEngine.actionText(
                GameLabEngine.indexOf(GameLabEngine.ACTIONS, o.action), AnalysisConfidence.german());
        TextView name = ProToolUi.text(a, capitalise(action), 16, ProToolUi.fg(), true);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(riskTag(o.risk));
        card.addView(head);
        if ("answered".equals(o.modelStance)) card.addView(ProToolUi.label(a, "Your answer", ProToolUi.accent()));
        card.addView(ProToolUi.text(a, o.immediate, 14, ProToolUi.secondary(), false), ProToolUi.lp(-1, -2, a, 0, 4, 0, 0));
        if (!o.reaction.isEmpty()) {
            card.addView(ProToolUi.label(a, o.exploits ? "Against them · exploits a weakness" : "Against them", o.exploits ? TrequoTheme.SUCCESS : ProToolUi.muted()),
                    ProToolUi.lp(-2, -2, a, 0, 8, 0, 0));
            card.addView(ProToolUi.text(a, o.reaction, 14, ProToolUi.secondary(), false));
        }
        if (!"answered".equals(o.modelStance)) card.addView(ProToolUi.text(a, o.note, 12, ProToolUi.muted(), false), ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
        card.setContentDescription(capitalise(action) + ". " + riskLabel(o.risk) + ". " + o.immediate);
        return card;
    }

    static String riskLabel(String risk) {
        return "high".equals(risk) ? "High risk" : "medium".equals(risk) ? "Medium risk" : "Low risk";
    }

    private TextView riskTag(String risk) {
        int color = "high".equals(risk) ? TrequoTheme.ERROR : "medium".equals(risk) ? TrequoTheme.WARNING : TrequoTheme.SUCCESS;
        TextView t = ProToolUi.text(a, riskLabel(risk), 11, color, true);
        t.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 2), PremiumUi.dp(a, 8), PremiumUi.dp(a, 2));
        t.setBackground(ProToolUi.plate(a, (color & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_15, (color & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_40, 6));
        return t;
    }

    static String capitalise(String s) {
        return s == null || s.isEmpty() ? "" : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    // ---------------------------------------------------------------- checker

    private void paintChecker(GameLabEngine.Model m) {
        List<GameScenarioEngine.Finding> findings = GameScenarioEngine.contradictions(m);
        root.addView(ProToolUi.text(a, findings.isEmpty()
                ? "No contradictions found by these rule-based checks. That is not a verdict that the model works."
                : findings.size() + (findings.size() == 1 ? " finding" : " findings") + " in " + sourceName() + ", by level of the model.",
                14, ProToolUi.secondary(), false));
        for (String level : GameScenarioEngine.LEVELS) {
            List<GameScenarioEngine.Finding> inLevel = new ArrayList<>();
            for (GameScenarioEngine.Finding f : findings) if (f.level.equals(level)) inLevel.add(f);
            if (inLevel.isEmpty()) continue;
            TextView head = ProToolUi.label(a, levelName(level), ProToolUi.accent());
            head.setPadding(0, PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 4));
            root.addView(head);
            for (GameScenarioEngine.Finding f : inLevel) {
                LinearLayout card = ProToolUi.glass(a);
                LinearLayout row = ProToolUi.row(a);
                row.addView(ProToolUi.text(a, f.title, 15, ProToolUi.fg(), true), new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(severityTag(f.severity));
                card.addView(row);
                card.addView(ProToolUi.text(a, f.detail, 13, ProToolUi.secondary(), false));
                root.addView(card, ProToolUi.lp(-1, -2, a, 0, 4, 0, 4));
            }
        }
    }

    static String levelName(String level) {
        switch (level) {
            case "phase": return "Phase";
            case "tension": return "Tension across phases";
            case "principle": return "Principle";
            case "formation": return "Formation";
            default: return "Role";
        }
    }

    private TextView severityTag(String severity) {
        int color = "high".equals(severity) ? TrequoTheme.ERROR : "med".equals(severity) ? TrequoTheme.WARNING : TrequoTheme.INFO;
        String label = "high".equals(severity) ? "Blocking" : "med".equals(severity) ? "Check" : "Note";
        TextView t = ProToolUi.text(a, label, 11, color, true);
        t.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 2), PremiumUi.dp(a, 8), PremiumUi.dp(a, 2));
        t.setBackground(ProToolUi.plate(a, (color & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_15, (color & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_40, 6));
        return t;
    }

    // ---------------------------------------------------------------- simulate

    private void paintSimulate(GameLabEngine.Model m) {
        GameScenarioEngine.Run run = GameScenarioEngine.simulate(m, opp, GameScenarioEngine.SAMPLE_SEQUENCE);
        if (!run.ready) {
            LinearLayout card = ProToolUi.glass(a);
            card.addView(ProToolUi.text(a, "Not ready to simulate", 16, ProToolUi.fg(), true));
            card.addView(ProToolUi.text(a, run.refusal, 14, ProToolUi.secondary(), false));
            root.addView(card);
            return;
        }
        root.addView(ProToolUi.text(a, "Five triggers in order, answered by " + sourceName() + ": "
                + run.answered + " answered, " + run.gaps + (run.gaps == 1 ? " gap." : " gaps."), 14, ProToolUi.secondary(), false));
        int n = 0;
        for (GameScenarioEngine.Step s : run.steps) {
            n++;
            LinearLayout card = ProToolUi.glass(a);
            LinearLayout head = ProToolUi.row(a);
            head.addView(ProToolUi.mono(a, String.format(Locale.ROOT, "%02d", n), 14, ProToolUi.accent()), new LinearLayout.LayoutParams(PremiumUi.dp(a, 32), -2));
            LinearLayout titles = ProToolUi.column(a);
            titles.addView(ProToolUi.label(a, GameLabEngine.phaseName(s.phase), ProToolUi.muted()));
            titles.addView(ProToolUi.text(a, "When " + GameLabEngine.TRIGGER_TEXT[GameLabEngine.indexOf(GameLabEngine.TRIGGERS, s.trigger)], 15, ProToolUi.fg(), true));
            head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
            if (s.outcome != null) head.addView(riskTag(s.outcome.risk));
            card.addView(head);
            if (s.outcome == null) {
                card.addView(ProToolUi.text(a, "Gap: your model has no answer here, so players improvise.", 13, TrequoTheme.WARNING, false), ProToolUi.lp(-1, -2, a, 0, 4, 0, 0));
            } else {
                card.addView(ProToolUi.text(a, capitalise(GameLabEngine.actionText(GameLabEngine.indexOf(GameLabEngine.ACTIONS,
                                s.outcome.action), AnalysisConfidence.german())) + ". " + s.outcome.immediate,
                        13, ProToolUi.secondary(), false), ProToolUi.lp(-1, -2, a, 0, 4, 0, 0));
                if (!s.outcome.reaction.isEmpty()) card.addView(ProToolUi.text(a, s.outcome.reaction, 13, ProToolUi.muted(), false));
            }
            root.addView(card, ProToolUi.lp(-1, -2, a, 0, 4, 0, 4));
        }
    }

    // ---------------------------------------------------------------- compare

    static Map<String, GameLabEngine.Model> comparisonSet(GameLabEngine.Model own) {
        Map<String, GameLabEngine.Model> models = new LinkedHashMap<>();
        if (own != null && !GameModelAdapter.isEmpty(own)) models.put("Your model", own);
        for (int i = 0; i < GameScenarioEngine.PRESET_KEYS.length; i++) {
            models.put(GameScenarioEngine.presetName(i, AnalysisConfidence.german()), GameScenarioEngine.preset(GameScenarioEngine.PRESET_KEYS[i]));
        }
        return models;
    }

    private void paintCompare() {
        List<GameScenarioEngine.Row> rows = GameScenarioEngine.compare(comparisonSet(GameModelAdapter.load(a.store)), opp);
        root.addView(ProToolUi.text(a, "Same stress tests and the same five triggers for every model"
                + (opp >= 0 ? ", against the " + GameLabEngine.OPP_NAMES[opp].toLowerCase(Locale.ROOT) : "") + ".", 14, ProToolUi.secondary(), false));
        LinearLayout cols = ProToolUi.row(a);
        cols.setGravity(Gravity.TOP);
        for (GameScenarioEngine.Row r : rows) cols.addView(compareColumn(r), ProToolUi.lp(PremiumUi.dp(a, 176), -2, a, 0, 8, 8, 0));
        root.addView(ProToolUi.hscroll(a, cols));
    }

    private View compareColumn(GameScenarioEngine.Row r) {
        LinearLayout col = ProToolUi.glass(a);
        col.addView(ProToolUi.display(a, r.name, 20, ProToolUi.fg()));
        col.addView(ProToolUi.label(a, r.ready ? "Ready to simulate" : "Not ready", r.ready ? TrequoTheme.SUCCESS : TrequoTheme.WARNING));
        col.addView(metric("Answered on paper", r.covered));
        col.addView(metric("Partly answered", r.partial));
        col.addView(metric("No answer yet", r.exposed));
        col.addView(metric("Not applicable", r.na));
        col.addView(metric("Blocking issues", r.highIssues));
        col.addView(metric("Contradictions", r.contradictions));
        col.addView(metric("Sample triggers answered", r.answered));
        col.addView(metric("Sample gaps", r.gaps));
        TextView weak = ProToolUi.text(a, "Weakest phase: " + GameLabEngine.phaseName(r.weakest), 12, ProToolUi.muted(), false);
        weak.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        col.addView(weak);
        col.setContentDescription(r.name + ". " + r.covered + " answered, " + r.exposed + " without an answer, " + r.contradictions + " contradictions.");
        return col;
    }

    private View metric(String label, int value) {
        LinearLayout row = ProToolUi.row(a);
        row.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        row.addView(ProToolUi.text(a, label, 12, ProToolUi.secondary(), false), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(ProToolUi.mono(a, String.valueOf(value), 14, ProToolUi.fg()));
        return row;
    }
}
