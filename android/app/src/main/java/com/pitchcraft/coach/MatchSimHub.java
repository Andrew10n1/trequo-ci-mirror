package com.pitchcraft.coach;

import java.util.List;

/**
 * Match Simulator wiring (MainActivity split, 16 Dec 2026): maps the setup screen's choices to the engine, starts the
 * match screen and runs the full-time debrief. The pure mapping helpers are static so tests reach them without an
 * activity; MainActivity keeps one-line delegates for existing callers.
 */
final class MatchSimHub {
    private final MainActivity a;

    MatchSimHub(MainActivity activity) {
        this.a = activity;
    }

    /** Registers the real opponent provider (Lane 2 data) on the engine (Lane 1). The engine otherwise falls back to its four GameLab training opponents. */
    static void registerOpponentProvider() {
        MatchSimulatorEngine.setOpponentProvider(opponentId -> {
            OpponentProfile p = MatchOpponentProfiles.byId(opponentId);
            // byId() returns null for unknown ids, and the engine dereferences the profile — fall back to the built-in training opponent, never null.
            return p != null ? p : MatchSimulatorEngine.defaultProfile(opponentId);
        });
    }

    /** Lane 2 setup -> Lane 1 setup (mapping table, CONTRACT.md §2.3). Pure except for the model argument. */
    static MatchSetup toEngineSetup(GameLabEngine.Model model, MatchSetupScreen.MatchSetup setup, int difficulty) {
        String gameState = "ahead".equals(setup.gameState) ? MatchSetup.GAME_STATE_LEADING
                : "behind".equals(setup.gameState) ? MatchSetup.GAME_STATE_TRAILING
                : MatchSetup.GAME_STATE_LEVEL;
        return new MatchSetup(model, setup.opponentId, setup.context, gameState, setup.seed, difficulty);
    }

    /** Stable match id: opponent + seed. The exercise id becomes "match-sim-<opponentId>-<seed>". */
    static String matchIdFor(MatchSetupScreen.MatchSetup setup) {
        return setup.opponentId + "-" + setup.seed;
    }

    /** Final state for the debrief (Lane 4): the LAST stretch's nextState, never the kick-off state. Falls back to the initial state when the log is empty. */
    static MatchState finalStateOf(MatchState initial, List<SimStretch> log) {
        if (log != null && !log.isEmpty()) {
            SimStretch last = log.get(log.size() - 1);
            if (last != null && last.nextState != null) return last.nextState;
        }
        return initial;
    }

    /** Match start: register the real opponents, convert the setup, run the engine, open the match screen (Lane 3). Difficulty comes from the debrief lane (MatchSimulatorDebrief.readDifficulty); the key is written by adaptDifficulty at debrief time. */
    void start(MatchSetupScreen.MatchSetup setup) {
        registerOpponentProvider();
        int difficulty = MatchSimulatorDebrief.readDifficulty(new StoreKeyValue(a.store));
        // Calibration (P0-7): after two overshoots the match starts one step easier.
        difficulty = new Calibration.Store(new StoreKeyValue(a.store)).easierDifficulty(difficulty);
        MatchSetup engineSetup = toEngineSetup(GameModelAdapter.load(a.store), setup, difficulty);
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        String matchId = matchIdFor(setup);
        long matchStartedAt = System.currentTimeMillis();
        java.util.List<SimMoment> moments = engine.moments(engineSetup);
        MatchSimulatorScreen simScreen = new MatchSimulatorScreen(a, a.body, engine,
                moments,
                engine.initial(engineSetup, difficulty),
                () -> a.showPage("matchsim"),
                (state, log, decisions) -> openDebrief(matchId, state, log, decisions,
                        setup.context, matchStartedAt, moments));
        // Guided decision loop (Lane S4): Coach K challenger + match stakes for
        // novelty guidance (first cup final / relegation fight re-guides briefly).
        simScreen.setCoachAsk(a.coachAsk());
        simScreen.setMatchContext(setup.context);
        simScreen.render();
    }

    /** Full-time hook (Lane 4 debrief): runs the debrief, shows its view, closes exactly one session. Requires Lane 3's extended OnFullTimeListener (CONTRACT.md §6): the decisions list is parallel to the stretches list, in minute order. */
    /** Caller without the shown moments: debrief runs, counterfactual grades stay empty. */
    void openDebrief(String matchId, MatchState initialState, List<SimStretch> log,
            List<SimDecision> decisions, String matchContext, long matchStartedAt) {
        openDebrief(matchId, initialState, log, decisions, matchContext, matchStartedAt, null);
    }

    void openDebrief(String matchId, MatchState initialState, List<SimStretch> log,
            List<SimDecision> decisions, String matchContext, long matchStartedAt,
            List<SimMoment> moments) {
        MatchState finalState = finalStateOf(initialState, log);
        // Counterfactual decision grades (premium20 lane A): replay every decision
        // branched from its pre-decision state. Pure engine work, no record written;
        // the grades ride on the debrief outcome for the view.
        List<SimCounterfactual.Grade> grades = SimCounterfactual.gradeMatch(
                new MatchSimulatorEngine(), initialState, moments, log, decisions,
                SimCounterfactual.DEFAULT_REPLICATIONS);
        // Sensitivity (calibration lane): re-grade every decision under
        // difficulty +/-1 and +/-15% calibrated chance volume/quality. A
        // verdict that flips is handed over as WITHIN_NOISE, never upgraded.
        List<SimSensitivity.Result> sensitivities = SimSensitivity.analyseMatch(
                new MatchSimulatorEngine(), initialState, moments, log, decisions,
                SimSensitivity.DEFAULT_REPLICATIONS);
        // Philosophy lab (owner 27 Dec 2026): test the model as written against
        // an empty model across every training opponent, paired seeds. Pure
        // engine work; feedback rides on the debrief outcome for the view.
        SimPhilosophyLab.Report philosophy = initialState == null ? null
                : SimPhilosophyLab.test(new MatchSimulatorEngine(),
                        SimPhilosophyLab.Variant.of("Your model", initialState.model),
                        SimPhilosophyLab.Variant.of("Empty model",
                                new GameLabEngine.Model()),
                        SimPhilosophyLab.Config.debrief());
        boolean fromSession = a.matchsimFromSession;
        a.matchsimFromSession = false;
        final boolean german = AppLanguage.german(a);
        MatchSimulatorDebrief debrief = new MatchSimulatorDebrief(new StoreKeyValue(a.store),
                new CoachKChallenge(a.coachAsk()), german);
        debrief.runDebrief(matchId, finalState, log, decisions, matchContext, matchStartedAt,
                new MatchSimulatorDebrief.Listener() {
                    @Override public void onStage1(MatchSimulatorDebrief.Outcome outcome) {
                        a.matchsimDebrief = null;
                        a.matchsimPreviousDebrief = null;
                        // Calibration (P0-7): resolve the pre-match prediction against the
                        // findings that were actually tested — held principles only.
                        String calibrationLine = "";
                        int tested = 0, held = 0;
                        if (outcome.findings != null) {
                            for (MatchSimulatorDebrief.PrincipleFinding f : outcome.findings) {
                                if (f.status == MatchSimulatorDebrief.FindingStatus.NOT_TESTED) continue;
                                tested++;
                                if (f.status == MatchSimulatorDebrief.FindingStatus.HELD) held++;
                            }
                        }
                        if (tested > 0) {
                            Calibration.Store cal = new Calibration.Store(new StoreKeyValue(a.store));
                            Calibration.Entry settled = cal.settle(Calibration.KIND_MATCH, "",
                                    Calibration.percent(held, tested));
                            calibrationLine = Calibration.report(settled, german);
                        }
                        if (fromSession) {
                            // In-session sim: do NOT close a session here. Hand the exercise
                            // id to the daily session's exercise list via the pending key;
                            // the session flow includes it and clears the key when consumed.
                            // The view shows no session comparison yet — the session has
                            // not closed. Until the consumer lands, the key persists and
                            // the rubric record sits un-aggregated (CONTRACT.md §6).
                            new StoreKeyValue(a.store).put(a.KEY_PENDING_EXERCISE, outcome.exerciseId);
                            List<SessionDebrief> history = SessionDebrief.history(new StoreKeyValue(a.store));
                            if (!history.isEmpty()) a.matchsimPreviousDebrief = history.get(history.size() - 1);
                        } else {
                            a.matchsimDebrief = MatchSimulatorDebrief.closeStandaloneSession(
                                    new StoreKeyValue(a.store), "match-sim-session-" + matchId,
                                    outcome.exerciseId, matchStartedAt, System.currentTimeMillis());
                            List<SessionDebrief> history = SessionDebrief.history(new StoreKeyValue(a.store));
                            if (history.size() >= 2) a.matchsimPreviousDebrief = history.get(history.size() - 2);
                        }
                        a.matchsimDebriefView = new MatchSimulatorDebriefView(a);
                        a.matchsimDebriefView.setOutcome(outcome, a.matchsimDebrief, a.matchsimPreviousDebrief);
                        a.matchsimDebriefView.setCalibration(calibrationLine,
                                MatchSimulatorDebriefAuditText.calibrationSub(
                                        held, tested, german));
                        a.body.removeAllViews();
                        a.body.addView(a.matchsimDebriefView);
                    }
                    @Override public void onStage2(MatchSimulatorDebrief.Outcome outcome) {
                        // Stage 2 arrives on the challenger's thread: refresh on the UI thread.
                        a.runOnUiThread(() -> {
                            if (a.matchsimDebriefView != null) {
                                a.matchsimDebriefView.setOutcome(outcome, a.matchsimDebrief, a.matchsimPreviousDebrief);
                            }
                        });
                    }
                }, grades, philosophy, sensitivities);
    }
}
