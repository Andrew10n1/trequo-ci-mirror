package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Match Simulator setup (Lane 2 — opponents + setup + model import).
 *
 * Same patterns as {@link GameLabScreen}: programmatic views, no XML, {@link TrequoTheme} /
 * {@link TrequoUi} / {@link EditorialUi} for styling, state rebuilt in {@link #render()}.
 *
 * The screen picks an opponent, a context and a game state, shows the coach's real game model
 * (loaded through {@link GameModelAdapter} from {@code gamelab.model}), and starts the match.
 * When the model is empty it walks the coach through a minimal 3-step builder first — formation,
 * one build-up principle + one defend principle, one role — using only
 * {@link GameLabEngine} constants, and stores the result back under {@code gamelab.model}.
 *
 * The last setup is stored under {@code matchsim.setup.v1} (opponent id, context, game state,
 * seed). The model itself is never duplicated here.
 *
 * Exhibit genre (matchlab15 whole-family redesign): setup is a room --
 * label, huge serif head, uncertainty plaque above every figure/choice,
 * opponent/context/state/model/prediction/builder as hairline plaques,
 * data only as plaque lines, selection a visible word under the one
 * gold hairline, no cream-pill chips, no raised cards, no gold captions.
 *
 * Honesty, stated on the screen: the simulator is a training model, not a prediction. It tests
 * whether the coach's written principles answer situations against an opponent shape; it does
 * not say who wins, and no profile claims otherwise.
 */
final class MatchSetupScreen {
    /** Hooks into the host (same pattern as GameLabScreen.Host). */
    interface Host {
        /** The coach pressed Start with a complete setup. The engine (Lane 1) runs from here. */
        void onStart(MatchSetup setup);
    }

    /** The chosen setup. Stored as one {@code ;}-separated line under {@code matchsim.setup.v1}. */
    static final class MatchSetup {
        /** Fields written by {@link #serialize()}: opponent, context, game state, seed. */
        static final int FIELD_COUNT = 4;

        final String opponentId;
        final String context;
        final String gameState;
        final long seed;

        MatchSetup(String opponentId, String context, String gameState, long seed) {
            this.opponentId = opponentId;
            this.context = context;
            this.gameState = gameState;
            this.seed = seed;
        }

        String serialize() { return opponentId + ";" + context + ";" + gameState + ";" + seed; }

        /** Null when the stored line is missing, malformed, or names an unknown opponent. */
        static MatchSetup parse(String s) {
            if (s == null || s.isEmpty()) return null;
            String[] f = s.split(";", -1);
            if (f.length != FIELD_COUNT) return null;
            if (MatchOpponentProfiles.byId(f[0]) == null) return null;
            if (GameLabEngine.indexOf(CONTEXTS, f[1]) < 0) return null;
            if (GameLabEngine.indexOf(GAME_STATES, f[2]) < 0) return null;
            try {
                return new MatchSetup(f[0], f[1], f[2], Long.parseLong(f[3]));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /** Storage key for the last setup. The model stays in {@code gamelab.model}, never here. */
    static final String SETUP_KEY = "matchsim.setup.v1";

    static final String[] CONTEXTS = {"league", "cup", "title"};
    static final String[] CONTEXT_LABELS = {"League game", "Cup tie", "Chasing the title"};
    static final String[] GAME_STATES = {"level", "ahead", "behind"};
    static final String[] GAME_STATE_LABELS = {"Level", "Ahead", "Behind"};
    /** Prediction steps for the calibration card, in the Calibration scale order. */
    static final String[] PREDICTIONS = {"0", "25", "50", "75", "100"};
    static final String[] PREDICTION_LABELS = {"0 %", "25 %", "50 %", "75 %", "100 %"};

    private static final int TEXT = TrequoTheme.TEXT;

    private final Context context;
    private final PitchCraftStore store;
    private final LinearLayout root;
    private final Runnable onBack;
    private final Host host;

    private GameLabEngine.Model model;
    private String selectedOpponentId = "high-press";
    private String selectedContext = "league";
    private String selectedGameState = "level";
    /** The learner's pre-match prediction in percent, or "" for none. */
    private String predictedPercent = "";
    /** Lane S3: fading stage shows the brief only on demand. */
    private boolean briefHintsShown = false;

    // Guided builder state (only used while builderOpen).
    private boolean builderOpen;
    private int builderStep;
    private String builderFormation = "4-3-3";
    private String builderBuildUpTrigger = "goalKick";
    private String builderBuildUpAction = "playThrough";
    private String builderDefendTrigger = "backPass";
    private String builderDefendAction = "press";
    private String builderRole = "holdingSix";

    MatchSetupScreen(Context context, PitchCraftStore store, LinearLayout root, Runnable onBack, Host host) {
        this.context = context;
        this.store = store;
        this.root = root;
        this.onBack = onBack;
        this.host = host;
        this.model = GameModelAdapter.load(store);
        MatchSetup last = MatchSetup.parse(store.get(SETUP_KEY, ""));
        if (last != null) {
            selectedOpponentId = last.opponentId;
            selectedContext = last.context;
            selectedGameState = last.gameState;
        }
    }

    void render() {
        root.removeAllViews();
        boolean german = AppLanguage.german(context);
        root.addView(MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(context,
                        german ? "Zur\u00fcck" : "Back", onBack)));
        root.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.entryWord("setupLabel", german)));
        root.addView(MatchLabExhibit.displayHead(context,
                german ? "Richte das Spiel ein" : "Set up the match"));
        // Uncertainty plaque above every choice/figure: one seeded
        // run is a thin sample, so the honest read compares runs
        // and the debrief sensitivity re-grade instead of treating
        // one score as a measurement. Same honesty strings.
        root.addView(MatchLabExhibit.uncertaintyPlaque(context, german,
                "A training model, not a prediction. It tests whether "
                        + "your written principles answer situations "
                        + "against an opponent shape \u2014 it does not "
                        + "say who wins. "
                        + context.getString(
                                R.string.matchsim_uncertainty_line)
                        + " " + MatchLabExhibit.entryWord(
                                "readBody", german)));
        root.addView(MatchLabExhibit.chainStrip(context, german));
        root.addView(MatchLabExhibit.capabilityPlaque(context, german));

        roomHead("opponentLabel", "Opponent");
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("readLabel", german),
                "Pick who you train against. The source label on each "
                        + "plaque says where the profile comes from."));
        for (OpponentProfile p : MatchOpponentProfiles.ALL) root.addView(opponentCard(p));
        root.addView(MatchLabExhibit.plaqueLine(context, null,
                MatchOpponentProfiles.STATSBOMB_ATTRIBUTION));
        renderOpponentBrief();

        roomHead("contextLabel", "Context");
        root.addView(chipRow(CONTEXTS, CONTEXT_LABELS, selectedContext, v -> { selectedContext = v; render(); }, "matchsim.context."));

        roomHead("stateLabel", "Game state");
        root.addView(MatchLabExhibit.plaqueLine(context, null,
                "The score when the simulated spell starts."));
        root.addView(chipRow(GAME_STATES, GAME_STATE_LABELS, selectedGameState, v -> { selectedGameState = v; render(); }, "matchsim.state."));

        roomHead("modelLabel", "Your model");
        if (GameModelAdapter.isEmpty(model)) {
            root.addView(MatchLabExhibit.emptyPlaque(context,
                    "No game model yet",
                    "The simulator needs your principles to test. Build a starter model in three steps \u2014 "
                            + "it saves to your Game Model, where you can change it any time."));
            TextView build = compactButton("Build a starter model", () -> { builderOpen = true; builderStep = 0; render(); });
            build.setTag("matchsim.builder.open");
            root.addView(build);
        } else {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.entryWord("modelLabel", german),
                    GameModelAdapter.summaryLine(model)));
            root.addView(MatchLabExhibit.dataRow(context,
                    MatchLabExhibit.entryWord("figuresSpoken", german),
                    principlesLine()));
        }
        if (builderOpen) renderBuilder();

        // Calibration (P0-7): a prediction before the match, so the result can be
        // read against it. Optional — an unpredicted match simply carries no gap.
        roomHead("predictionLabel", "Your prediction");
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("readLabel", german),
                "Before you start: how much of it will you get right? "
                        + "The debrief compares this with what the "
                        + "findings showed. Nothing here changes the "
                        + "result."));
        root.addView(chipRow(PREDICTIONS, PREDICTION_LABELS, predictedPercent, v -> {
            predictedPercent = v;
            render();
        }, "matchsim.predict."));
        // A2: prediction now commits to AssessmentCalibration (locked,
        // settled at debrief); legacy settled history stays read-merged.
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("warningLabel", german),
                CalibrationHosts.honestyLine(new StoreKeyValue(store))));
        if (CalibrationHosts.simulatorOvershootStreak(new StoreKeyValue(store))) {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.entryWord("warningLabel", german),
                    "Two matches in a row you expected more than the "
                            + "findings showed. This one starts one "
                            + "difficulty step down, so the result is "
                            + "easier to read."));
        }

        TextView start = button(GameModelAdapter.isEmpty(model)
                ? "Start the match (needs a model first)" : "Start the match", () -> {
            MatchSetup setup = new MatchSetup(selectedOpponentId, selectedContext, selectedGameState,
                    System.currentTimeMillis());
            store.put(SETUP_KEY, setup.serialize());
            if (!predictedPercent.isEmpty()) {
                KeyValueStore kv = new StoreKeyValue(store);
                CalibrationHosts.installOutcomeSink(kv);
                // Supersede, never stack: a stale legacy pending is dropped
                // unsettled so one match is never counted in both stores.
                new Calibration.Store(kv).discardPending(Calibration.KIND_MATCH);
                AssessmentCalibration.commit(kv, AssessmentCalibration.TASK_SIMULATOR,
                        CalibrationHosts.simulatorId(setup.opponentId + "-" + setup.seed),
                        "", Integer.parseInt(predictedPercent), 0,
                        System.currentTimeMillis());
            }
            if (host != null) host.onStart(setup);
        });
        start.setTag("matchsim.start");
        start.setEnabled(!GameModelAdapter.isEmpty(model));
        start.setAlpha(GameModelAdapter.isEmpty(model) ? 0.5f : 1f);
        root.addView(start);
        if (GameModelAdapter.isEmpty(model)) {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.entryWord("nextStep", german),
                    "Build a starter model above to start. Nothing is "
                            + "simulated without your model."));
        }

        // Team building (Lane S2): squad construction as a guided decision loop.
        TextView squad = button("Build your team — roles, chemistry, budget", () ->
                new SquadBuilderScreen(context, store, root, this::render).render());
        squad.setTag("matchsim.squadBuilder");
        root.addView(squad);
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("nextStep", german),
                "Pick the XI, predict where chances come from, then "
                        + "score the build. Fictional archetypes; "
                        + "modelled simplifications, stated on the "
                        + "screen."));
    }

    /** Room head: muted label over cream serif, EN+DE. */
    private void roomHead(String key, String english) {
        boolean german = AppLanguage.german(context);
        root.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.entryWord(key, german)));
        root.addView(MatchLabExhibit.head(context,
                german ? MatchLabExhibit.entryWord(key, true)
                        : english));
    }

    /** "Build-up 1 · Attack 0 · Defend 1 · Win the ball 0 · Lose the ball 0", in phase order. */
    private String principlesLine() {
        int[] counts = GameModelAdapter.principlesPerPhase(model);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < GameLabEngine.PHASES.length; i++) {
            if (i > 0) sb.append(" \u00b7 ");
            sb.append(GameLabEngine.PHASE_NAMES[i]).append(' ').append(counts[i]);
        }
        boolean shapesDiffer = false;
        for (String ph : GameLabEngine.PHASES) {
            if (!model.formation.get(ph).equals(model.formation.get("buildUp"))) shapesDiffer = true;
        }
        if (shapesDiffer) sb.append(" (shapes differ per phase)");
        return sb.toString();
    }


    /**
     * Lane S3 opposition brief, stage-aware: GUIDED shows the full brief (shape/press
     * diagram, prompts, predicted impact, worked example); FADING hides it behind an
     * on-demand button; OWN shows no hints — he reads them himself. The adaptivity tier
     * is always declared, in every stage: difficulty is never secret.
     */
    private void renderOpponentBrief() {
        OpponentProfile profile = MatchOpponentProfiles.byId(selectedOpponentId);
        if (profile == null) return;
        OpponentIdentity identity = OpponentIdentity.forProfile(profile);
        java.util.Map<String, OpponentLearning.Evidence> evidence =
                OpponentLearning.parseEvidence(store.get(OpponentLearning.EVIDENCE_KEY, ""));
        OpponentLearning.Stage stage = OpponentLearning.stageFor(
                OpponentLearning.evidenceFor(evidence, identity.key));
        int tier = OpponentLearning.recommendedTier(evidence, identity.key);
        boolean german = AppLanguage.german(context);
        root.addView(MatchLabExhibit.label(context,
                OpponentLearning.stageLine(stage, identity, german)));
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("readLabel", german),
                OpponentAdaptationEngine.tierDeclaration(tier, german)));
        if (stage == OpponentLearning.Stage.OWN) {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.entryWord("readLabel", german), german
                            ? "Kein Briefing. " + identity.name(true) + ", " + profile.formation
                                    + " — lies ihre Grundordnung, ihr Pressing und ihre Auslöser selbst. Die Nachbesprechung prüft deine Lesart."
                            : "No brief. " + identity.name + ", " + profile.formation
                                    + " \u2014 read their shape, press and triggers yourself. The debrief checks the reading."));
            return;
        }
        if (stage == OpponentLearning.Stage.FADING && !briefHintsShown) {
            TextView hints = compactButton(german ? "Co-Trainer — Briefing-Hinweise zeigen"
                    : "Assistant coach — show brief hints", () -> {
                briefHintsShown = true;
                render();
            });
            hints.setTag("matchsim.opponent.hints");
            root.addView(hints);
            return;
        }
        root.addView(OpponentBriefView.briefCard(context, identity, profile, model,
                OpponentLearning.stageLine(stage, identity, german),
                OpponentLearning.ladderLine(evidence, identity.key, german)));
    }

    private View opponentCard(OpponentProfile p) {
        boolean on = p.id.equals(selectedOpponentId);
        boolean german = AppLanguage.german(context);
        LinearLayout card = MatchLabExhibit.plaque(context);
        MatchLabExhibit.rowChrome(card, on);
        card.setClickable(true);
        card.setFocusable(true);
        TrequoA11y.buttonRole(card);
        card.setTag("matchsim.opponent." + p.id);
        card.setContentDescription(p.name + ", " + p.formation + ", " + p.style
                + (on ? ", " + MatchLabExhibit.entryWord(
                        "selected", german) : ""));
        card.setOnClickListener(v -> { selectedOpponentId = p.id; briefHintsShown = false; render(); });
        card.addView(MatchLabExhibit.label(context,
                p.isStatsBomb() ? "StatsBomb data" : "Authored"));
        card.addView(MatchLabExhibit.head(context, p.name));
        if (on) card.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.entryWord("selected", german)));
        card.addView(MatchLabExhibit.plaqueLine(context, null,
                p.formation + " \u00b7 " + p.style + " \u00b7 "
                        + p.lineLabel()));
        card.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.entryWord("readLabel", german),
                "Vulnerable to "
                        + GameLabEngine.weaknessLabel(p.weakness)
                        + " \u2014 on paper, not a prediction."));
        StringBuilder strengths = new StringBuilder();
        for (int i = 0; i < p.strengths.length; i++) {
            if (i > 0) strengths.append(" \u00b7 ");
            strengths.append(p.strengths[i]);
        }
        card.addView(MatchLabExhibit.plaqueLine(context, null,
                strengths.toString()));
        card.addView(MatchLabExhibit.plaqueLine(context, null,
                p.sourceNote));
        return card;
    }

    /** Choice room without pills: one plaque choice tab per
     *  value, selected named in visible words EN+DE under the
     *  one gold hairline; same values, tags and handlers. */
    private LinearLayout chipRow(String[] values, String[] labels, String selected,
            java.util.function.Consumer<String> onPick, String tagPrefix) {
        boolean german = AppLanguage.german(context);
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < values.length; i++) {
            final String v = values[i];
            boolean on = v.equals(selected);
            TextView tab = MatchLabExhibit.choiceTab(context,
                    labels[i] + (on ? " \u00b7 " + MatchLabExhibit
                            .entryWord("selected", german) : ""),
                    on, german, () -> onPick.accept(v));
            tab.setTag(tagPrefix + v);
            col.addView(tab);
        }
        return col;
    }

    // ---- Guided builder: 3 steps, only GameLabEngine constants ----

    private void renderBuilder() {
        roomHead("builderLabel", "Build a starter model");
        String[] steps = {"Step 1 of 3 \u2014 Shape", "Step 2 of 3 \u2014 Two principles", "Step 3 of 3 \u2014 One role"};
        root.addView(MatchLabExhibit.label(context, steps[builderStep]));
        if (builderStep == 0) {
            root.addView(MatchLabExhibit.plaqueLine(context, null,
                    "Pick the shape your team starts in. You can set a "
                            + "different shape per phase later in the "
                            + "Game Model."));
            root.addView(chipRow(GameLabEngine.FORMATIONS, GameLabEngine.FORMATIONS, builderFormation,
                    v -> { builderFormation = v; render(); }, "matchsim.builder.formation."));
        } else if (builderStep == 1) {
            root.addView(MatchLabExhibit.head(context,
                    "Build-up \u2014 when the keeper has the ball"));
            root.addView(valueSpinner(GameLabEngine.TRIGGERS, triggerTexts(GameLabEngine.TRIGGERS),
                    builderBuildUpTrigger, v -> builderBuildUpTrigger = v));
            root.addView(valueSpinner(GameLabEngine.ACTIONS, actionTexts(GameLabEngine.ACTIONS),
                    builderBuildUpAction, v -> builderBuildUpAction = v));
            root.addView(MatchLabExhibit.head(context,
                    "Defend \u2014 when the opponent has the ball"));
            root.addView(valueSpinner(GameLabEngine.TRIGGERS, triggerTexts(GameLabEngine.TRIGGERS),
                    builderDefendTrigger, v -> builderDefendTrigger = v));
            root.addView(valueSpinner(GameLabEngine.ACTIONS, actionTexts(GameLabEngine.ACTIONS),
                    builderDefendAction, v -> builderDefendAction = v));
            root.addView(MatchLabExhibit.plaqueLine(context, null,
                    "One principle per phase is enough to start. Add "
                            + "more in the Game Model."));
        } else {
            root.addView(MatchLabExhibit.plaqueLine(context, null,
                    "Pick one role. It goes to a sensible default "
                            + "player \u2014 the keeper for a sweeper "
                            + "keeper, an outfield player for the rest "
                            + "\u2014 and you can move it in the Game "
                            + "Model."));
            root.addView(chipRow(GameLabEngine.ROLES, GameLabEngine.ROLE_TEXT, builderRole,
                    v -> { builderRole = v; render(); }, "matchsim.builder.role."));
        }

        LinearLayout nav = new LinearLayout(context);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        if (builderStep > 0) {
            TextView back = compactButton("\u2190 Back", () -> { builderStep--; render(); });
            back.setTag("matchsim.builder.back");
            nav.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        if (builderStep < 2) {
            TextView next = compactButton("Next \u2192", () -> { builderStep++; render(); });
            next.setTag("matchsim.builder.next");
            nav.addView(next, new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            TextView save = compactButton("Save starter model", () -> {
                GameLabEngine.Model starter = GameModelAdapter.buildStarter(builderFormation,
                        builderBuildUpTrigger, builderBuildUpAction,
                        builderDefendTrigger, builderDefendAction, builderRole);
                GameModelAdapter.save(store, starter);
                model = GameModelAdapter.load(store);
                builderOpen = false;
                render();
            });
            save.setTag("matchsim.builder.save");
            nav.addView(save, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(nav);
        root.addView(compactButton("Cancel", () -> { builderOpen = false; render(); }));
    }

    private String[] triggerTexts(String[] triggers) {
        String[] out = new String[triggers.length];
        for (int i = 0; i < triggers.length; i++) out[i] = "When " + GameLabEngine.TRIGGER_TEXT[i];
        return out;
    }

    private String[] actionTexts(String[] actions) {
        String[] out = new String[actions.length];
        boolean german = AppLanguage.german(context);
        for (int i = 0; i < actions.length; i++) out[i] = GameLabEngine.actionText(i, german);
        return out;
    }

    /** Choice field over display labels that reports back the constant value. */
    private ActivityStage.ChoiceField valueSpinner(String[] values, String[] display, String selected,
            java.util.function.Consumer<String> onPick) {
        int idx = GameLabEngine.indexOf(values, selected);
        ActivityStage.ChoiceField s = ActivityStage.choiceField(context, "Choose", display,
                Math.max(0, idx), position -> onPick.accept(values[position]));
        s.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        ((LinearLayout.LayoutParams) s.getLayoutParams()).setMargins(0, PremiumUi.dp(context, 6), 0, PremiumUi.dp(context, 6));
        return s;
    }


    /** Plaque action: same text/handler/tag, hairline not pill. */
    private TextView compactButton(String value, Runnable action) {
        return button(value, action);
    }

    private TextView button(String value, Runnable action) {
        TextView b = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.actionButton(new Button(context), value,
                        false, TEXT, action));
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return b;
    }
}
