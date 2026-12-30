package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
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
    private static final int MUTED = TrequoTheme.TEXT_MUTED;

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
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.addView(TrequoUi.secondaryButton(top.getContext(), "\u2190 Back", onBack));
        root.addView(top);

        root.addView(label("MATCH SIMULATOR \u00b7 SETUP", TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM, true));
        root.addView(label("Set up the match", TrequoTheme.TEXT_TITLE, TEXT, true));
        root.addView(label("A training model, not a prediction. It tests whether your written principles "
                + "answer situations against an opponent shape — it does not say who wins.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Uncertainty, stated before any run: one seeded run is a thin
        // sample (the engine RNG places events/chances), so the honest
        // read compares runs and the debrief sensitivity re-grade
        // (MatchSimHub) instead of treating one score as a measurement.
        root.addView(label(context.getString(R.string.matchsim_uncertainty_line),
                TrequoTheme.TEXT_CAPTION, MUTED, false));

        root.addView(label("Opponent", TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label("Pick who you train against. The source label on each card says where the "
                + "profile comes from.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (OpponentProfile p : MatchOpponentProfiles.ALL) root.addView(opponentCard(p));
        root.addView(label(MatchOpponentProfiles.STATSBOMB_ATTRIBUTION,
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        renderOpponentBrief();

        root.addView(label("Context", TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(chipRow(CONTEXTS, CONTEXT_LABELS, selectedContext, v -> { selectedContext = v; render(); }, "matchsim.context."));

        root.addView(label("Game state", TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label("The score when the simulated spell starts.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(chipRow(GAME_STATES, GAME_STATE_LABELS, selectedGameState, v -> { selectedGameState = v; render(); }, "matchsim.state."));

        root.addView(label("Your model", TrequoTheme.TEXT_HEADING, TEXT, true));
        if (GameModelAdapter.isEmpty(model)) {
            root.addView(TrequoUi.stateCard(context, "empty", "No game model yet",
                    "The simulator needs your principles to test. Build a starter model in three steps — "
                            + "it saves to your Game Model, where you can change it any time.", null, null));
            Button build = compactButton("Build a starter model", () -> { builderOpen = true; builderStep = 0; render(); });
            build.setTag("matchsim.builder.open");
            root.addView(build);
        } else {
            root.addView(label(GameModelAdapter.summaryLine(model), TrequoTheme.TEXT_BODY, TEXT, false));
            root.addView(label(principlesLine(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        if (builderOpen) renderBuilder();

        // Calibration (P0-7): a prediction before the match, so the result can be
        // read against it. Optional — an unpredicted match simply carries no gap.
        root.addView(label("Your prediction", TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label("Before you start: how much of it will you get right? The debrief compares "
                        + "this with what the findings showed. Nothing here changes the result.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(chipRow(PREDICTIONS, PREDICTION_LABELS, predictedPercent, v -> {
            predictedPercent = v;
            render();
        }, "matchsim.predict."));
        // A2: prediction now commits to AssessmentCalibration (locked,
        // settled at debrief); legacy settled history stays read-merged.
        root.addView(label(CalibrationHosts.honestyLine(new StoreKeyValue(store)),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        if (CalibrationHosts.simulatorOvershootStreak(new StoreKeyValue(store))) {
            root.addView(label("Two matches in a row you expected more than the findings showed. "
                            + "This one starts one difficulty step down, so the result is easier to read.",
                    TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, false));
        }

        Button start = button(GameModelAdapter.isEmpty(model)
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
            root.addView(label("Build a starter model above to start. Nothing is simulated without your model.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }

        // Team building (Lane S2): squad construction as a guided decision loop.
        Button squad = button("Build your team — roles, chemistry, budget", () ->
                new SquadBuilderScreen(context, store, root, this::render).render());
        squad.setTag("matchsim.squadBuilder");
        root.addView(squad);
        root.addView(label("Pick the XI, predict where chances come from, then score the build. "
                        + "Fictional archetypes; modelled simplifications, stated on the screen.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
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
        root.addView(label(OpponentLearning.stageLine(stage, identity, german),
                TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true));
        root.addView(label(OpponentAdaptationEngine.tierDeclaration(tier, german),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        if (stage == OpponentLearning.Stage.OWN) {
            root.addView(label(german
                            ? "Kein Briefing. " + identity.name(true) + ", " + profile.formation
                                    + " — lies ihre Grundordnung, ihr Pressing und ihre Auslöser selbst. Die Nachbesprechung prüft deine Lesart."
                            : "No brief. " + identity.name + ", " + profile.formation
                                    + " — read their shape, press and triggers yourself. The debrief checks the reading.",
                    TrequoTheme.TEXT_BODY, TEXT, false));
            return;
        }
        if (stage == OpponentLearning.Stage.FADING && !briefHintsShown) {
            Button hints = compactButton(german ? "Co-Trainer — Briefing-Hinweise zeigen"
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
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(TrequoUi.fill(context, TrequoTheme.SURFACE_RAISED, 3,
                on ? TrequoTheme.accent() : TrequoTheme.BORDER, on ? 2 : 1));
        card.setPadding(PremiumUi.dp(context, 12), PremiumUi.dp(context, 12), PremiumUi.dp(context, 12), PremiumUi.dp(context, 12));
        card.setClickable(true);
        TrequoA11y.buttonRole(card);
        card.setTag("matchsim.opponent." + p.id);
        card.setContentDescription(p.name + ", " + p.formation + ", " + p.style
                + (on ? ", selected" : ""));
        card.setOnClickListener(v -> { selectedOpponentId = p.id; briefHintsShown = false; render(); });

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView name = label(p.name, TrequoTheme.TEXT_BODY, TEXT, true);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView source = label(p.isStatsBomb() ? "STATSBOMB DATA" : "AUTHORED",
                TrequoTheme.TEXT_CAPTION, p.isStatsBomb() ? EditorialUi.GOLD : MUTED, true);
        head.addView(source, new LinearLayout.LayoutParams(-2, -2));
        card.addView(head);

        card.addView(label(p.formation + " \u00b7 " + p.style + " \u00b7 " + p.lineLabel(),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(label("Vulnerable to " + GameLabEngine.weaknessLabel(p.weakness)
                + " — on paper, not a prediction.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        StringBuilder strengths = new StringBuilder();
        for (int i = 0; i < p.strengths.length; i++) {
            if (i > 0) strengths.append(" \u00b7 ");
            strengths.append(p.strengths[i]);
        }
        card.addView(label(strengths.toString(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        card.addView(label(p.sourceNote, TrequoTheme.TEXT_CAPTION, MUTED, false));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, PremiumUi.dp(context, 4), 0, PremiumUi.dp(context, 4));
        card.setLayoutParams(lp);
        return card;
    }

    /**
     * Chips in rows of at most three, so long labels (role names) never squeeze into slivers.
     * The selected chip is the cream pill (same pattern as GameLabScreen).
     */
    private LinearLayout chipRow(String[] values, String[] labels, String selected,
            java.util.function.Consumer<String> onPick, String tagPrefix) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        for (int start = 0; start < values.length; start += 3) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = start; i < start + 3 && i < values.length; i++) {
                final String v = values[i];
                Button b = compactButton(labels[i], () -> onPick.accept(v));
                b.setTag(tagPrefix + v);
                markSelected(b, v.equals(selected));
                row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            col.addView(row);
        }
        return col;
    }

    // ---- Guided builder: 3 steps, only GameLabEngine constants ----

    private void renderBuilder() {
        root.addView(label("Build a starter model", TrequoTheme.TEXT_HEADING, TEXT, true));
        String[] steps = {"Step 1 of 3 — Shape", "Step 2 of 3 — Two principles", "Step 3 of 3 — One role"};
        root.addView(label(steps[builderStep], TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true));
        if (builderStep == 0) {
            root.addView(label("Pick the shape your team starts in. You can set a different shape per "
                    + "phase later in the Game Model.", TrequoTheme.TEXT_CAPTION, MUTED, false));
            root.addView(chipRow(GameLabEngine.FORMATIONS, GameLabEngine.FORMATIONS, builderFormation,
                    v -> { builderFormation = v; render(); }, "matchsim.builder.formation."));
        } else if (builderStep == 1) {
            root.addView(label("Build-up — when the keeper has the ball:",
                    TrequoTheme.TEXT_BODY, TEXT, true));
            root.addView(valueSpinner(GameLabEngine.TRIGGERS, triggerTexts(GameLabEngine.TRIGGERS),
                    builderBuildUpTrigger, v -> builderBuildUpTrigger = v));
            root.addView(valueSpinner(GameLabEngine.ACTIONS, actionTexts(GameLabEngine.ACTIONS),
                    builderBuildUpAction, v -> builderBuildUpAction = v));
            root.addView(label("Defend — when the opponent has the ball:",
                    TrequoTheme.TEXT_BODY, TEXT, true));
            root.addView(valueSpinner(GameLabEngine.TRIGGERS, triggerTexts(GameLabEngine.TRIGGERS),
                    builderDefendTrigger, v -> builderDefendTrigger = v));
            root.addView(valueSpinner(GameLabEngine.ACTIONS, actionTexts(GameLabEngine.ACTIONS),
                    builderDefendAction, v -> builderDefendAction = v));
            root.addView(label("One principle per phase is enough to start. Add more in the Game Model.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        } else {
            root.addView(label("Pick one role. It goes to a sensible default player — the keeper for a "
                    + "sweeper keeper, an outfield player for the rest — and you can move it in the "
                    + "Game Model.", TrequoTheme.TEXT_CAPTION, MUTED, false));
            root.addView(chipRow(GameLabEngine.ROLES, GameLabEngine.ROLE_TEXT, builderRole,
                    v -> { builderRole = v; render(); }, "matchsim.builder.role."));
        }

        LinearLayout nav = new LinearLayout(context);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        if (builderStep > 0) {
            Button back = compactButton("\u2190 Back", () -> { builderStep--; render(); });
            back.setTag("matchsim.builder.back");
            nav.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        if (builderStep < 2) {
            Button next = compactButton("Next \u2192", () -> { builderStep++; render(); });
            next.setTag("matchsim.builder.next");
            nav.addView(next, new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            Button save = compactButton("Save starter model", () -> {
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


    /** Tighter button: 48dp minimum height keeps the touch target (GameLabScreen pattern). */
    private Button compactButton(String value, Runnable action) {
        Button b = button(value, action);
        b.setMinHeight(PremiumUi.dp(context, 48));
        b.setMinimumHeight(PremiumUi.dp(context, 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(PremiumUi.dp(context, 3), 0, PremiumUi.dp(context, 3), 0);
        return b;
    }

    private Button button(String value, Runnable action) {
        Button b = TrequoUi.actionButton(new Button(context), value, false, TEXT, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2)); // full width, no margins: callers override on addView; setLayoutParams(null) throws NPE
        return b;
    }

    /** Selected choice is a filled cream chip; others keep the quiet surface (GameLabScreen pattern). */
    private void markSelected(Button b, boolean on) {
        if (!on) { b.setAlpha(0.85f); return; }
        b.setAlpha(1f);
        b.setBackground(TrequoUi.fill(context, EditorialUi.CREAM, 6, 0, 0));
        b.setTextColor(EditorialUi.INK);
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 8, 0, 4);
        return t;
    }
}
