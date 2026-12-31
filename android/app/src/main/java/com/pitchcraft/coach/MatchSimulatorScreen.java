package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Match Simulator live match screen (Lane 3, Match UI, 2026-12-03).
 *
 * <p>Programmatic views, no XML layouts, no Fragments — the GameLabScreen pattern. One
 * screen for the whole simulated match: minute clock + score header, the pitch
 * ({@link MatchSimulatorPitchView}), the timeline ({@link MatchSimulatorTimelineView}),
 * the current decision card, and an event feed. At each {@link SimMoment} the decision
 * options (shape change, substitution, pressing trigger, tempo, marking) appear as
 * icon + short label cards — icon-first, minimal text. On decide, the screen calls
 * {@link MatchSimulatorEngine#resolve(MatchState, SimDecision)} and animates the
 * resulting {@link SimStretch}: its events appear on the pitch and the timeline in
 * minute order. The half-time moment opens {@link MatchSimulatorHalfTimeView} instead
 * of a normal decision card.
 *
 * <p>Wiring: the host calls {@code engine.moments(setup)} and {@code engine.initial(setup)}
 * (Lane 1) and hands the results in here; this screen never builds a setup or a state.
 * {@code resolve()} never mutates its input state: the screen chains stretches via
 * {@code stretch.nextState} ({@code state = engine.resolve(state, decision).nextState}),
 * exactly as Lane 1's contract requires. At full time the screen shows a full-time card
 * whose button fires {@link OnFullTimeListener}; the full-time debrief itself belongs
 * to Lane 4 and is not built here.
 *
 * <p>Matchday frame (transform lane 7a, P3-2, 11 Dec 2026): the simulator is wrapped as
 * a matchday — team talk, then the match, then the full-time newspaper report
 * ({@link MatchdayReportView}). The team talk is one message before kick-off, picked
 * from three, recorded in the report; it does not change the model or the engine.
 * At full time the report replaces the old full-time card, but the debrief hook is
 * unchanged ({@code sim.fulltime.debrief} still fires {@link OnFullTimeListener}).
 *
 * <p>Decisions are made by option <b>id</b> from the engine's {@code OPTION_*} vocabulary,
 * never by label. Moment kinds are the engine's {@code KIND_*} values
 * ({@code kick-off}, {@code adjustment}, {@code half-time}, {@code red-card},
 * {@code chase}/{@code protect}); the half-time moment is recognised by
 * {@link SimMoment#requiresDefendedNote()}. The half-time stretch's
 * {@code defendedNotePresent} is read and shown, never invented.
 *
 * <p>Guided decision loop (Lane S4, 12 Dec 2026): every moment runs decide →
 * commit → consequence → debrief through {@link DecisionCommitGate} (no peeking,
 * no undo), with predicted impact stated before committing
 * ({@link DecisionForecast}), assistant-coach prompts and hints faded by
 * {@link ScaffoldingPolicy} per decision type, a half-time talk picker and
 * set-piece routine plan, and a per-decision debrief ({@link DecisionDebrief})
 * that scores decision quality separately from outcome luck and records
 * portfolio + competency evidence. The host may supply Coach K and the match
 * context via {@link #setCoachAsk} / {@link #setMatchContext}; without them the
 * loop still runs, minus the challenge card and novelty context.
 *
 * <p>Every render states "Training model — not a prediction", and every xG-style number
 * is labelled illustrative. No photos are used on these screens, and none are generated.
 */
final class MatchSimulatorScreen {
    /** Maximum substitutions in a simulated match; the sub card disables at this count. */
    static final int MAX_SUBS = 5;

    /** Editorial tokens for this lane: dark editorial, cream text, Antique Gold accent. */
    static final int BG = TrequoTheme.BG;
    static final int CREAM = EditorialUi.CREAM;
    static final int GOLD = EditorialUi.GOLD;
    static final int RED = TrequoTheme.ERROR;

    /** Full-time hook for Lane 4's debrief: the final state and the whole stretch log. */
    interface OnFullTimeListener {
        void onFullTime(MatchState state, List<SimStretch> log, List<SimDecision> decisions);
    }

    private final Context context;
    private final LinearLayout root;
    private final MatchSimulatorEngine engine;
    private final List<SimMoment> moments;
    private MatchState state;
    private final Runnable onBack;
    private final OnFullTimeListener onFullTime;
    private final List<SimStretch> log = new ArrayList<>();
    private final List<SimDecision> decisions = new ArrayList<>();

    private int currentIndex = 0;
    private boolean awaitingContinue = false;
    private boolean fullTime = false;
    private SimStretch currentStretch = null;
    private SimMoment lastResolvedMoment = null;
    private String selectedOptionId = null;
    /** Matchday team talk (P3-2): the one message before kick-off, "" until picked. */
    private String teamTalkId = "";
    private String teamTalkLabel = "";
    private boolean teamTalkDone = false;
    private final List<LinearLayout> teamTalkCards = new ArrayList<>();
    private TextView kickOffButton;
    private TextView decideButton;
    private TextView selectedEventText;
    private MatchSimulatorPitchView pitchView;
    private MatchSimulatorTimelineView timelineView;
    private final List<LinearLayout> optionCards = new ArrayList<>();
    // Lane S3 opponent adaptation: declared rules, announced with cause, timeline at FT.
    private final List<OpponentAdaptationEngine.Adaptation> adaptations = new ArrayList<>();
    private final java.util.Set<String> firedAdaptations = new java.util.HashSet<>();
    private List<OpponentAdaptationEngine.Adaptation> latestAdaptations = new ArrayList<>();
    private boolean opponentEvidenceRecorded = false;
    private boolean assistantHintsShown = false;
    private TextView predictedImpactText = null;

    // Lane S1 three-stage scaffold: evidence store (lazy), fading-hint visibility,
    // and the hint body whose text follows the selected option.
    private KeyValueStore learningStore;
    private boolean learningStoreTried;
    private boolean hintShown;
    private TextView hintBody;

    // ---- Guided decision loop (Lane S4) ----
    private KeyValueStore guidanceStore;
    private CoachAsk coachAsk;
    private String matchContext = "";
    private boolean hintAsked = false;
    private String selectedTalkId = "";
    private String selectedRoutineDelivery = "";
    private DecisionDebrief.Review lastReview;
    private String challengeText = "";
    private MatchState stateBeforeDecision;
    private DecisionForecast.Impact lastForecast;
    private final List<ScaffoldingEvidenceStore.PortfolioEntry> sessionPortfolio =
            new ArrayList<>();

    /** Host hook: Coach K (challenger mode) for the per-decision challenge card. */
    void setCoachAsk(CoachAsk coachAsk) {
        this.coachAsk = coachAsk;
    }

    /** Host hook: match stakes ("Cup final", "relegation…") for novelty guidance. */
    void setMatchContext(String matchContext) {
        this.matchContext = matchContext == null ? "" : matchContext;
    }

    /** Host/test hook: evidence store; defaults to the app store on first use. */
    void setGuidanceStore(KeyValueStore store) {
        this.guidanceStore = store;
    }

    private KeyValueStore guidanceStore() {
        if (guidanceStore == null) {
            guidanceStore = new StoreKeyValue(new PitchCraftStore(context));
        }
        return guidanceStore;
    }

    /** Novelty context for a moment: match stakes first, red-card crisis second. */
    private String contextFor(SimMoment moment) {
        String ctx = ScaffoldingPolicy.contextForMatchContext(matchContext);
        if (!ctx.isEmpty()) return ctx;
        if (moment != null && SimMoment.KIND_RED_CARD.equals(moment.kind)) {
            return ScaffoldingPolicy.CONTEXT_RED_CARD_CRISIS;
        }
        return ScaffoldingPolicy.CONTEXT_STANDARD;
    }

    private ScaffoldingPolicy.Stage stageFor(SimMoment moment, String optionId) {
        return ScaffoldingEvidenceStore.stage(guidanceStore(),
                ScaffoldingPolicy.typeForMoment(moment, optionId), contextFor(moment));
    }

    private SimOption selectedOption(SimMoment moment) {
        if (moment == null || moment.options == null || selectedOptionId == null) return null;
        for (SimOption o : moment.options) {
            if (o != null && selectedOptionId.equals(o.id)) return o;
        }
        return null;
    }

    private DecisionForecast.RoutineChoice selectedRoutine() {
        for (DecisionForecast.RoutineChoice r : DecisionForecast.routineChoices(german())) {
            if (r.delivery.equals(selectedRoutineDelivery)) return r;
        }
        return null;
    }


    MatchSimulatorScreen(Context context, LinearLayout root, MatchSimulatorEngine engine,
                         List<SimMoment> moments, MatchState initialState,
                         Runnable onBack, OnFullTimeListener onFullTime) {
        this.context = context;
        this.root = root;
        this.engine = engine;
        this.moments = new ArrayList<>();
        if (moments != null) this.moments.addAll(moments);
        this.moments.sort((a, b) -> Integer.compare(a.minute, b.minute));
        this.state = initialState;
        this.onBack = onBack;
        this.onFullTime = onFullTime;
    }

    /** German chrome follows the Settings language choice (English default). */
    private boolean german() {
        return AppLanguage.german(context);
    }

    void render() {
        root.removeAllViews();
        optionCards.clear();
        teamTalkCards.clear();
        kickOffButton = null;
        decideButton = null;
        selectedEventText = null;
        pitchView = null;
        timelineView = null;

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(context,
                        german() ? "Zurück zum Simulator" : "Back to simulator", onBack)));
        top.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        root.addView(top);
        // Exhibit room, not a broadcast masthead: muted kicker,
        // huge serif title, then uncertainty as framed plaque
        // above the fold (EN+DE, verdict withheld in words).
        root.addView(MatchLabExhibit.label(context,
                MatchSimulatorChrome.mastheadKicker(german())));
        root.addView(MatchLabExhibit.displayHead(context,
                MatchSimulatorChrome.mastheadTitle(german())));
        root.addView(MatchLabExhibit.uncertaintyPlaque(context, german(),
                SimCalibration.calibrationCaption(german())));
        // matchlab20: chain + capability above score, pitch,
        // decisions and every figure/action in the play room.
        root.addView(MatchLabExhibit.chainStrip(context, german()));
        root.addView(MatchLabExhibit.capabilityPlaque(context, german()));

        if (state == null || moments.isEmpty()) {
            LinearLayout empty = MatchLabExhibit.plaque(context);
            empty.setTag("empty");
            empty.addView(MatchLabExhibit.head(context,
                    MatchSimulatorChrome.emptyTitle(german())));
            empty.addView(TrequoUi.text(context,
                    MatchSimulatorChrome.emptyBody(german()),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
            empty.addView(MatchLabExhibit.restylePlaqueAction(
                    TrequoUi.secondaryButton(context,
                            MatchSimulatorChrome.back(german()), onBack)));
            root.addView(empty);
            return;
        }

        renderScoreHeader();
        // Stage 1 GUIDED: assistant-coach brief before the kick-off decision.
        if (!fullTime && !awaitingContinue && currentIndex == 0
                && currentIndex < moments.size()) {
            SimMoment first = moments.get(currentIndex);
            SimLearningStages.Stage stage = stageFor(first);
            if (stage != SimLearningStages.Stage.OWN) {
                root.addView(SimRealismView.guidedBriefCard(context, stage,
                        SimLearningStages.evidence(learningStore(), first.kind)));
            }
        }
        renderPitchAndTimeline();
        if (fullTime) renderFullTime();
        else if (awaitingContinue) renderStretchSummary();
        else if (!teamTalkDone && state.minute == 0 && currentIndex == 0) renderTeamTalk();
        else if (currentIndex < moments.size() && isHalfTime(moments.get(currentIndex))) renderHalfTime();
        else if (currentIndex < moments.size()) renderDecisionCard(moments.get(currentIndex));
        else renderFullTime();
        renderFeed();
        root.addView(SimRealismView.modelNotesCard(context));
        boolean german = AppLanguage.german(context);
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.uncertaintyLabel(german),
                MatchLabExhibit.uncertaintyHead(german) + ". "
                        + SimCalibration.calibrationCaption(german)));
    }

    // ---- Header: minute clock + score + subs + momentum ----
    private void renderScoreHeader() {
        // R4 premium rework: broadcast score bug + momentum bar graphic.
        // Same state, same labels — numbers as graphics, not a sentence.
        String opp = opponentName();
        String right = opp.isEmpty() ? MatchSimulatorChrome.opponent(german()) : opp;
        String dataLine = state.minute + "' · " + state.shape
                + MatchSimulatorChrome.subs(german()) + state.subsUsed + "/" + MAX_SUBS
                + " · " + MatchSimulatorChrome.momentumWord(german())
                        + " " + signed(state.momentum)
                + MatchSimulatorChrome.fatigue(german())
                + state.fatigueFor + " / " + state.fatigueAgainst;
        root.addView(MatchLabExhibit.scorePlaque(context,
                MatchSimulatorChrome.you(german()),
                state.goalsFor + " – " + state.goalsAgainst, right, dataLine,
                MatchSimulatorChrome.you(german()) + " " + state.goalsFor
                        + " – " + state.goalsAgainst + " " + right + ", " + dataLine));
    }

    private String opponentName() {
        return state.opponent == null || state.opponent.name == null ? "" : state.opponent.name;
    }

    /** Opponent index into GameLabEngine's opponent keys, or -1 for a Lane 2 profile id. */
    private static int opponentIndex(MatchState state) {
        if (state == null || state.opponent == null) return -1;
        int idx = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, state.opponent.id);
        if (idx >= 0) return idx;
        return GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, state.opponent.style);
    }

    /** Line height straight from the profile (0 deep .. 1 high); 0.5 when unknown. */
    private double opponentLineHeight() {
        if (state.opponent == null) return 0.5;
        return state.opponent.lineHeight;
    }

    private String opponentFormation() {
        if (state.opponent == null || state.opponent.formation == null || state.opponent.formation.isEmpty()) return "4-4-2";
        return state.opponent.formation;
    }

    // ---- Pitch + timeline ----
    private void renderPitchAndTimeline() {
        // Pitch + timeline hang as one framed artwork: square
        // plaque, caption in words under the frame (EN+DE),
        // selected event as a plaque line inside the frame.
        LinearLayout frame = MatchLabExhibit.artworkFrame(context,
                MatchSimulatorChrome.legend(german()));
        pitchView = new MatchSimulatorPitchView(context);
        pitchView.bind(state.model, phaseFor(currentMoment()), opponentFormation(), opponentLineHeight());
        pitchView.setOnEventTap((index, event) -> showSelectedEvent(event));
        frame.addView(pitchView, new LinearLayout.LayoutParams(-1, -2));
        if (currentStretch != null) pitchView.showStretch(currentStretch, !TrequoTheme.reduceMotion(context));

        timelineView = new MatchSimulatorTimelineView(context);
        timelineView.setEvents(allEvents());
        timelineView.setPositionMs(state.minute * 60_000);
        timelineView.setOnEventTap((index, event) -> showSelectedEvent(event));
        frame.addView(timelineView, new LinearLayout.LayoutParams(-1, -2));
        selectedEventText = TrequoUi.text(context, "", TrequoTheme.TEXT_BODY, CREAM, false);
        selectedEventText.setVisibility(View.GONE);
        selectedEventText.setBackground(MatchLabExhibit.hairlineTop(context));
        int sp = PremiumUi.dp(context, 10);
        selectedEventText.setPadding(0, sp, 0, sp);
        frame.addView(selectedEventText);
        root.addView(frame);
    }

    private void showSelectedEvent(SimEvent event) {
        if (selectedEventText == null) return;
        if (event == null) {
            selectedEventText.setVisibility(View.GONE);
            return;
        }
        selectedEventText.setText(context.getString(R.string.ui_two_parts_dot,
                MatchLabExhibit.markerWord(event.type,
                        MatchSimulatorPitchView.isOurs(event.team), german()),
                context.getString(R.string.ui_event_minute,
                        event.minute, event.text == null ? "" : event.text)));
        selectedEventText.setVisibility(View.VISIBLE);
    }

    // ---- Matchday team talk (P3-2): the fixture card, then one message ----
    private void renderTeamTalk() {
        LinearLayout fixture = MatchLabExhibit.plaque(context);
        fixture.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("decisionLabel", german())));
        fixture.addView(MatchLabExhibit.label(context,
                context.getString(R.string.matchday_spieltag, dateLine())));
        String opp = opponentName();
        fixture.addView(MatchLabExhibit.head(context,
                (opp.isEmpty() ? MatchSimulatorChrome.opponentName(german()) : opp) + "  ·  " + state.shape
                        + "  ·  " + state.goalsFor + " – " + state.goalsAgainst));
        fixture.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.playWord("situationLabel", german()),
                context.getString(R.string.matchday_team_talk_intro)));
        root.addView(fixture);

        LinearLayout talks = MatchLabExhibit.plaque(context);
        talks.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("chooseLabel", german())));
        talks.addView(MatchLabExhibit.head(context,
                context.getString(R.string.matchday_team_talk_title)));
        String[] ids = {"calm", "demand", "trust"};
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            boolean selected = id.equals(teamTalkId);
            LinearLayout row = TeamTalkTrainerScreen.teamSheetRow(context,
                    String.format(Locale.US, "%02d", i + 1),
                    teamTalkLabel(id), teamTalkDetail(id), selected, false);
            row.setTag("sim.teamtalk.option." + id);
            row.setContentDescription((i + 1) + ". " + teamTalkLabel(id) + ". " + teamTalkDetail(id));
            row.setOnClickListener(v -> {
                teamTalkId = id;
                teamTalkLabel = teamTalkLabel(id);
                refreshTeamTalkCards();
                refreshKickOff();
            });
            teamTalkCards.add(row);
            talks.addView(row);
        }
        root.addView(talks);
        kickOffButton = MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(context,
                context.getString(R.string.matchday_kick_off), () -> {
                    if (teamTalkId.isEmpty()) {
                        ActivityStage.banner(context, context.getString(R.string.matchday_pick_talk));
                        return;
                    }
                    teamTalkDone = true;
                    render();
                }));
        kickOffButton.setTag("sim.teamtalk.kickoff");
        kickOffButton.setEnabled(false);
        kickOffButton.setAlpha(0.45f);
        root.addView(kickOffButton);
    }

    private void refreshTeamTalkCards() {
        for (LinearLayout card : teamTalkCards) {
            String tag = String.valueOf(card.getTag());
            boolean sel = teamTalkId != null && tag.endsWith("." + teamTalkId);
            MatchLabExhibit.rowChrome(card, sel);
        }
    }

    private void refreshKickOff() {
        boolean ok = teamTalkId != null && !teamTalkId.isEmpty();
        if (kickOffButton != null) {
            kickOffButton.setEnabled(ok);
            kickOffButton.setAlpha(ok ? 1f : 0.45f);
        }
    }

    private String teamTalkLabel(String talkId) {
        switch (talkId) {
            case "calm": return context.getString(R.string.matchday_talk_calm);
            case "demand": return context.getString(R.string.matchday_talk_demand);
            case "trust": return context.getString(R.string.matchday_talk_trust);
            default: return "";
        }
    }

    private String teamTalkDetail(String talkId) {
        switch (talkId) {
            case "calm": return context.getString(R.string.matchday_talk_calm_detail);
            case "demand": return context.getString(R.string.matchday_talk_demand_detail);
            case "trust": return context.getString(R.string.matchday_talk_trust_detail);
            default: return "";
        }
    }

    /** "11 December 2026" — the matchday date line, in the device locale. */
    private String dateLine() {
        return new SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(new Date());
    }

    // ---- Decision card ----
    private void renderDecisionCard(SimMoment moment) {
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("decisionLabel", german())));
        card.addView(MatchLabExhibit.head(context, moment.minute + "' · " + moment.title));
        card.addView(MatchLabExhibit.uncertaintyPlaque(context, german(),
                MatchLabExhibit.playWord("readBody", german())));
        if (moment.situation != null && !moment.situation.isEmpty()) {
            card.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.playWord("situationLabel", german()),
                    moment.situation));
        }
        root.addView(card);
        OpponentLearning.Stage stage = opponentStage();
        if (stage == OpponentLearning.Stage.GUIDED) {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchSimulatorChrome.assistantPrefix(german()).trim(),
                    opponentIdentity().promptForMinute(moment.minute, german())));
        } else if (stage == OpponentLearning.Stage.FADING && !assistantHintsShown) {
            TextView hints = MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(context,
                    MatchSimulatorChrome.assistantHint(german()), () -> {
                assistantHintsShown = true;
                render();
            }));
            hints.setTag("sim.opponent.hint");
            root.addView(hints);
        } else if (stage == OpponentLearning.Stage.FADING) {
            root.addView(MatchLabExhibit.plaqueLine(context,
                    MatchSimulatorChrome.assistantPrefix(german()).trim(),
                    opponentIdentity().promptForMinute(moment.minute, german())));
        }
        String type = ScaffoldingPolicy.typeForMoment(moment, selectedOptionId);
        root.addView(GuidedDecisionView.guidanceCard(context, stageFor(moment, selectedOptionId),
                type, state, moment, selectedOption(moment), hintAsked,
                () -> { hintAsked = true; render(); }));
        if (SimMoment.KIND_KICK_OFF.equals(moment.kind)
                || SimMoment.KIND_ADJUSTMENT.equals(moment.kind)) {
            root.addView(GuidedDecisionView.routinePicker(context,
                    ScaffoldingEvidenceStore.stage(guidanceStore(),
                            ScaffoldingPolicy.TYPE_SET_PIECE, contextFor(moment)),
                    state, selectedRoutineDelivery, hintAsked,
                    id -> {
                        selectedRoutineDelivery = id.equals(selectedRoutineDelivery) ? "" : id;
                        render();
                    }));
        }
        LinearLayout optionsRoom = MatchLabExhibit.plaque(context);
        optionsRoom.setTag("sim.options.room");
        optionsRoom.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("chooseLabel", german())));
        optionsRoom.addView(MatchLabExhibit.head(context,
                MatchLabExhibit.playWord("chooseHead", german())));
        root.addView(optionsRoom);
        if (moment.options != null) {
            int optionIndex = 0;
            for (SimOption o : moment.options) {
                if (o == null) continue;
                optionIndex++;
                boolean isSub = isSubOption(o);
                boolean subExhausted = isSub && state.subsUsed >= MAX_SUBS;
                LinearLayout option = MatchSimulatorOptionCard.optionCard(context, o,
                        isSub, subExhausted,
                        String.format(Locale.US, "%02d", optionIndex),
                        o.id.equals(selectedOptionId));
                option.setTag("sim.option." + o.id);
                final String id = o.id;
                if (!subExhausted) {
                    option.setOnClickListener(v -> {
                        selectedOptionId = id;
                        // Re-render so the predicted impact for this option is
                        // stated before committing (Lane S4), which also rebuilds
                        // the S1 hint body for the new selection.
                        render();
                    });
                }
                optionCards.add(option);
                optionsRoom.addView(option);
            }
        }
        // Stages 1–2: predicted-impact hint (GUIDED shown, FADING on demand, OWN none).
        hintBody = null;
        SimLearningStages.Stage learningStage = stageFor(moment);
        View hint = SimRealismView.hintCard(context, moment, state, selectedOptionId,
                learningStage, SimLearningStages.evidence(learningStore(), moment.kind),
                hintShown, () -> {
                    hintShown = true;
                    render();
                });
        if (hint != null) {
            root.addView(hint);
            View body = hint.findViewWithTag("sim.realism.hint.body");
            if (body instanceof TextView) hintBody = (TextView) body;
        }
        decideButton = MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(context,
                MatchSimulatorChrome.commit(german()), () -> decide(moment)));
        decideButton.setTag("sim.decide");
        decideButton.setEnabled(selectedOptionId != null);
        decideButton.setAlpha(selectedOptionId != null ? 1f : 0.45f);
        predictedImpactText = TrequoUi.text(context, "", TrequoTheme.TEXT_BODY,
                CREAM, false);
        predictedImpactText.setVisibility(View.GONE);
        root.addView(predictedImpactText);
        root.addView(decideButton);
    }

    /** Delegates to {@link MatchSimulatorOptionCard} (C-13 split, solve-partials 2026-12-22). */
    static boolean isSubOption(SimOption o) {
        return MatchSimulatorOptionCard.isSubOption(o);
    }

    static LinearLayout optionCard(Context context, SimOption o, boolean isSub, boolean disabled) {
        return MatchSimulatorOptionCard.optionCard(context, o, isSub, disabled);
    }

    static String iconFor(SimOption o) {
        return MatchSimulatorOptionCard.iconFor(o);
    }

    private void decide(SimMoment moment) {
        if (selectedOptionId == null) {
            PremiumUi.toast(context, MatchSimulatorChrome.pickOption(german()));
            return;
        }
        SimOption picked = null;
        if (moment.options != null) for (SimOption o : moment.options) {
            if (o != null && selectedOptionId.equals(o.id)) picked = o;
        }
        if (picked != null && isSubOption(picked) && state.subsUsed >= MAX_SUBS) {
            PremiumUi.toast(context, MatchSimulatorChrome.noSubs(german()));
            return;
        }
        SimDecision decision = new SimDecision(moment.id, selectedOptionId, "");
        commitAndReveal(moment, picked, decision, null);
    }

    /**
     * Decide → commit → consequence → debrief (Lane S4). The gate locks the call
     * before the engine resolves anything, the consequence is revealed only after
     * commitment, and the debrief scores the decision (not the bounce) and records
     * portfolio + first-attempt evidence. No undo path exists.
     */
    private void commitAndReveal(SimMoment moment, SimOption picked, SimDecision decision,
                                 DecisionForecast.TalkChoice talk) {
        DecisionCommitGate gate = new DecisionCommitGate(moment.id);
        long now = System.currentTimeMillis();
        if (!gate.commit(decision, now)) {
            PremiumUi.toast(context, MatchSimulatorChrome.lockFailed(german()));
            return;
        }
        stateBeforeDecision = state;
        lastForecast = DecisionForecast.forOption(state, moment, picked, german());
        boolean firstAttempt = isFirstAttemptAt(moment, now);
        SimStretch stretch = engine.resolve(state, decision);
        recordScoredDecision(moment, decision, stretch);
        // resolve() never mutates its input: the next state comes from the stretch.
        if (stretch != null && gate.reveal(stretch)) {
            log.add(stretch);
            decisions.add(decision);
            state = stretch.nextState;
            evaluateOpponentAdaptation();
            lastReview = DecisionDebrief.review(stateBeforeDecision, moment, picked,
                    decision, lastForecast, stretch, talk, selectedRoutine(), german());
            DecisionDebrief.record(guidanceStore(), lastReview, contextFor(moment),
                    now, firstAttempt);
            sessionPortfolio.add(0, new ScaffoldingEvidenceStore.PortfolioEntry(
                    lastReview.type, contextFor(moment), lastReview.minute,
                    lastReview.momentTitle, lastReview.optionLabel,
                    lastReview.defendedNote, lastReview.overall, lastReview.luckWord,
                    lastReview.outcomeLine, firstAttempt, now));
            gate.debriefed();
        }
        currentStretch = stretch;
        lastResolvedMoment = moment;
        awaitingContinue = true;
        selectedOptionId = null;
        challengeText = "";
        render();
    }

    /** Day-scale first-attempt check against the portfolio's last entry at this moment. */
    private boolean isFirstAttemptAt(SimMoment moment, long now) {
        long previous = 0;
        for (ScaffoldingEvidenceStore.PortfolioEntry e :
                ScaffoldingEvidenceStore.portfolio(guidanceStore())) {
            if (e.momentTitle.equals(moment.title) && e.at > previous) previous = e.at;
        }
        return DecisionCommitGate.isFirstAttempt(previous, 0, now);
    }

    /** Coach K challenge for the last debriefed decision, with real context. */
    private void requestChallenge() {
        if (coachAsk == null || lastReview == null) return;
        DecisionDebrief.requestChallenge(new CoachKChallenge(coachAsk), lastReview,
                stateBeforeDecision, lastResolvedMoment, lastForecast,
                new Challenger.Callback() {
                    @Override
                    public void onChallenge(Challenger.Challenge challenge) {
                        challengeText = challenge.text;
                        render();
                    }

                    @Override
                    public void onUnavailable(String reason) {
                        challengeText = reason;
                        render();
                    }
                }, german());
    }

    // ---- Stretch summary + continue ----
    private void renderStretchSummary() {
        if (currentStretch == null) { awaitingContinue = false; render(); return; }
        LinearLayout card = MatchLabExhibit.plaque(context);
        card.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("stretchLabel", german())));
        card.addView(MatchLabExhibit.head(context, MatchSimulatorChrome.whatHappened(german())));
        card.addView(MatchLabExhibit.uncertaintyPlaque(context, german(),
                MatchLabExhibit.playWord("readBody", german())));
        if (currentStretch.summary != null && !currentStretch.summary.isEmpty()) {
            // The summary already ends with its own illustrative-xG line (Lane 1) — shown as-is, not repeated.
            card.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.playWord("readLabel", german()),
                    currentStretch.summary));
        }
        card.addView(MatchLabExhibit.plaqueLine(context,
                german() ? "Phase in Zahlen" : "Stretch in numbers",
                MatchSimulatorChrome.stretchLine(german(), currentStretch,
                        signed(currentStretch.momentum))));
        if (lastResolvedMoment != null && lastResolvedMoment.requiresDefendedNote()) {
            // Read from the stretch, never invented: the engine records whether a note was present.
            card.addView(MatchLabExhibit.plaqueLine(context,
                    german() ? "Verteidigte Notiz" : "Defended note",
                    MatchSimulatorChrome.defendedNote(german(), currentStretch.defendedNotePresent)));
        }
        for (OpponentAdaptationEngine.Adaptation a : latestAdaptations) {
            card.addView(MatchLabExhibit.plaqueLine(context,
                    MatchSimulatorChrome.adapted(german()).trim(),
                    a.timelineLine() + " "
                            + MatchSimulatorChrome.whatItOpens(german())
                            + a.whatItOpens));
        }
        root.addView(card);
        if (lastReview != null) {
            root.addView(GuidedDecisionView.debriefCard(context, lastReview, challengeText,
                    coachAsk == null ? null : this::requestChallenge));
        }
        GuidedDecisionView.MomentumGraphView graph =
                new GuidedDecisionView.MomentumGraphView(context);
        graph.bind(log, decisions);
        graph.setTag("sim.guided.momentum");
        LinearLayout momentumFrame = MatchLabExhibit.artworkFrame(context,
                MatchLabExhibit.guideWord("momentumLabel", german())
                        + " \u00b7 " + MatchLabExhibit.playWord(
                                "readLabel", german()));
        momentumFrame.addView(graph, new LinearLayout.LayoutParams(-1, -2));
        root.addView(momentumFrame);
        root.addView(GuidedDecisionView.decisionTimeline(context, sessionPortfolio));
        TextView cont = MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(context,
                MatchSimulatorChrome.continueLabel(german()), this::advance));
        cont.setTag("sim.continue");
        root.addView(cont);
    }

    private void advance() {
        currentIndex++;
        awaitingContinue = false;
        currentStretch = null;
        selectedOptionId = null;
        hintAsked = false;
        challengeText = "";
        if (currentIndex >= moments.size() || state.minute >= 90) fullTime = true;
        render();
    }

    // ---- Half-time ----
    private void renderHalfTime() {
        SimMoment moment = moments.get(currentIndex);
        ScaffoldingPolicy.Stage talkStage = ScaffoldingEvidenceStore.stage(guidanceStore(),
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, contextFor(moment));
        if (ScaffoldingPolicy.workedExampleVisible(talkStage)) {
            root.addView(GuidedDecisionView.workedExampleCard(context));
        }
        root.addView(GuidedDecisionView.guidanceCard(context, talkStage,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state, moment, null, hintAsked,
                () -> { hintAsked = true; render(); }));
        root.addView(GuidedDecisionView.talkPicker(context, talkStage, state,
                selectedTalkId, hintAsked,
                id -> { selectedTalkId = id; render(); }));
        if (ScaffoldingPolicy.hintsVisible(talkStage, hintAsked) && moment.options != null) {
            LinearLayout forecasts = MatchLabExhibit.plaque(context);
            forecasts.addView(MatchLabExhibit.label(context,
                    MatchLabExhibit.playWord("readLabel", german())));
            forecasts.addView(MatchLabExhibit.head(context,
                    MatchSimulatorChrome.predictedHeading(german())));
            forecasts.addView(MatchLabExhibit.uncertaintyPlaque(context,
                    german(), MatchLabExhibit.playWord(
                            "readBody", german())));
            for (SimOption o : moment.options) {
                if (o == null) continue;
                forecasts.addView(MatchLabExhibit.plaqueLine(context, o.label,
                        DecisionForecast.forOption(state, moment, o, german()).line()));
            }
            root.addView(forecasts);
        }
        MatchSimulatorHalfTimeView ht = new MatchSimulatorHalfTimeView(context, state, moment, log,
                failingPrinciples(state, log, german()),
                decision -> {
                    SimOption picked = null;
                    if (moment.options != null) for (SimOption o : moment.options) {
                        if (o != null && o.id.equals(decision.optionId)) picked = o;
                    }
                    commitAndReveal(moment, picked, decision,
                            DecisionForecast.talkById(selectedTalkId, german()));
                });
        ht.setTag("sim.halftime");
        root.addView(ht);
    }

    /** The half-time moment: the engine's KIND_HALF_TIME — the only kind that requires a defended note. */
    static boolean isHalfTime(SimMoment moment) {
        return moment != null && moment.requiresDefendedNote();
    }

    /** Game Model phase the pitch shows for a moment, from its KIND_* value. Defaults to attack. */
    static String phaseFor(SimMoment moment) {
        if (moment == null || moment.kind == null) return "attack";
        switch (moment.kind) {
            case SimMoment.KIND_KICK_OFF: return "buildUp";
            case SimMoment.KIND_RED_CARD:
            case SimMoment.KIND_PROTECT: return "defend";
            case SimMoment.KIND_ADJUSTMENT:
            case SimMoment.KIND_HALF_TIME:
            case SimMoment.KIND_CHASE:
            default: return "attack";
        }
    }

    private SimMoment currentMoment() {
        return currentIndex >= 0 && currentIndex < moments.size() ? moments.get(currentIndex) : null;
    }

    /**
     * What is failing, named plainly: the Game Model critique of the coach's own model
     * (high/medium flags only) plus what the stretch log shows. Empty when nothing is
     * exposed yet — the half-time view says so rather than inventing a problem.
     */
    static List<String> failingPrinciples(MatchState state, List<SimStretch> log) {
        return failingPrinciples(state, log, false);
    }

    /** Delegates to {@link MatchSimulatorChrome} (C-13 split, german-simchrome 2026-12-27). */
    static List<String> failingPrinciples(MatchState state, List<SimStretch> log,
                                          boolean german) {
        return MatchSimulatorChrome.failingPrinciples(state, log, german);
    }


    // ---- Lane S3: opponent identity, adaptation, debrief ----

    private OpponentIdentity opponentIdentity() {
        return OpponentIdentity.forProfile(state == null ? null : state.opponent);
    }

    private java.util.Map<String, OpponentLearning.Evidence> opponentEvidence() {
        try {
            return OpponentLearning.parseEvidence(
                    new PitchCraftStore(context).get(OpponentLearning.EVIDENCE_KEY, ""));
        } catch (RuntimeException e) {
            return new java.util.HashMap<>();
        }
    }

    private OpponentLearning.Stage opponentStage() {
        return OpponentLearning.stageFor(OpponentLearning.evidenceFor(
                opponentEvidence(), opponentIdentity().key));
    }

    private int opponentTier() {
        // Same computation the setup screen declared pre-match — never hotter in-match.
        return OpponentLearning.recommendedTier(opponentEvidence(), opponentIdentity().key);
    }

    /** After each stretch: read the decision history, announce new adaptations with cause. */
    private void evaluateOpponentAdaptation() {
        latestAdaptations = new ArrayList<>();
        if (state == null) return;
        List<String> history = new ArrayList<>();
        for (SimDecision d : decisions) history.add(d.optionId);
        List<OpponentAdaptationEngine.Adaptation> fresh = OpponentAdaptationEngine.evaluate(
                opponentIdentity(), opponentTier(), history, state.minute,
                state.goalsFor, state.goalsAgainst, firedAdaptations);
        for (OpponentAdaptationEngine.Adaptation a : fresh) {
            firedAdaptations.add(a.ruleId);
            adaptations.add(a);
            latestAdaptations.add(a);
        }
        OpponentAdaptationEngine.applyToState(state, fresh);
    }

    /** Stage-3 feedback at full time: timeline, rubric, Coach K, evidence recorded once. */
    private void renderOpponentDebrief() {
        OpponentIdentity identity = opponentIdentity();
        root.addView(OpponentBriefView.timelineCard(context, adaptations));
        boolean defended = false;
        for (SimStretch stretch : log) if (stretch.defendedNotePresent) defended = true;
        OpponentLearning.Rubric rubric = OpponentLearning.score(identity, decisions,
                adaptations, state.goalsFor, state.goalsAgainst, defended, german());
        root.addView(OpponentBriefView.debriefCard(context, identity, rubric));
        if (!opponentEvidenceRecorded) {
            opponentEvidenceRecorded = true;
            try {
                PitchCraftStore store = new PitchCraftStore(context);
                java.util.Map<String, OpponentLearning.Evidence> evidence =
                        OpponentLearning.parseEvidence(store.get(OpponentLearning.EVIDENCE_KEY, ""));
                OpponentLearning.record(evidence, identity.key, rubric);
                store.put(OpponentLearning.EVIDENCE_KEY,
                        OpponentLearning.serializeEvidence(evidence));
            } catch (RuntimeException ignored) {
                // Evidence is learning bookkeeping; never break full time over it.
            }
        }
    }

    // ---- Full time: the newspaper report (P3-2), then the model and opponent debriefs ----
    private void renderFullTime() {
        MatchdayReportView report = new MatchdayReportView(context, state, log, decisions,
                teamTalkLabel, dateLine(),
                () -> {
                    if (onFullTime != null) {
                        onFullTime.onFullTime(state, new ArrayList<>(log), new ArrayList<>(decisions));
                    }
                });
        root.addView(report);
        root.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.uncertaintyLabel(AppLanguage.german(context)),
                AppLanguage.german(context)
                        ? "Trainingsmodell — keine Prognose. Der Bericht arbeitet mit den "
                                + "Entscheidungen, die du verteidigt hast, nicht mit dem Ergebnis."
                        : "Training model — not a prediction. The report works from the "
                                + "decisions you defended, not from the scoreline."));
        // Stage 3 FEEDBACK: model-vs-reality debrief, then the opponent debrief.
        root.addView(SimRealismView.debriefPanel(context,
                SimModelDebrief.build(state, log, AppLanguage.german(context))));
        renderOpponentDebrief();
    }

    // ---- Event feed, in minute order ----
    private void renderFeed() {
        List<SimEvent> all = allEvents();
        if (all.isEmpty()) return;
        LinearLayout feed = MatchLabExhibit.plaque(context);
        feed.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.playWord("feedLabel", german())));
        feed.addView(MatchLabExhibit.head(context, MatchSimulatorChrome.events(german())));
        for (SimEvent e : all) {
            feed.addView(MatchLabExhibit.indexRow(context, e.minute + "'",
                    e.text == null ? "" : e.text,
                    MatchLabExhibit.markerWord(e.type,
                            MatchSimulatorPitchView.isOurs(e.team), german()),
                    false));
        }
        root.addView(feed);
    }

    private List<SimEvent> allEvents() {
        List<SimEvent> all = new ArrayList<>();
        for (SimStretch s : log) {
            if (s != null && s.events != null) for (SimEvent e : s.events) if (e != null) all.add(e);
        }
        all.sort((a, b) -> Integer.compare(a.minute, b.minute));
        return all;
    }

    /** "+2" / "-1" / "0" for a momentum value (Lane 1: int, -5..5). */
    static String signed(Object number) {
        String s = MatchSimulatorHalfTimeView.fmt(number);
        if (!s.startsWith("-") && !"0".equals(s)) return "+" + s;
        return s;
    }

    // ---- Lane S1 learning stages ----

    /** Evidence store for the fade rule, built from context; null if unavailable. */
    private KeyValueStore learningStore() {
        if (!learningStoreTried) {
            learningStoreTried = true;
            try {
                learningStore = new StoreKeyValue(new PitchCraftStore(context));
            } catch (Exception e) {
                learningStore = null;
            }
        }
        return learningStore;
    }

    private SimLearningStages.Stage stageFor(SimMoment moment) {
        return SimLearningStages.stageFor(learningStore(),
                moment == null ? "" : moment.kind);
    }

    /** Score the decision into the fade-rule evidence; never blocks play. */
    private void recordScoredDecision(SimMoment moment, SimDecision decision,
                                      SimStretch stretch) {
        hintShown = false;
        if (moment == null || stretch == null) return;
        try {
            SimLearningStages.record(learningStore(), moment.kind,
                    SimLearningStages.rubricScore(decision, stretch));
        } catch (Exception ignored) {
            // Evidence recording must never break the match.
        }
    }

    // ---- State for tests and the host ----
    int currentMomentIndex() {
        return currentIndex;
    }

    MatchState state() {
        return state;
    }

    List<SimStretch> log() {
        return new ArrayList<>(log);
    }

    /** The decisions parallel to log(), in the same order (assembly: Lane 3 kept no list; added so the debrief can read the defended half-time note). */
    List<SimDecision> decisions() { return new ArrayList<>(decisions); }

    /** True once the matchday team talk has been picked and kicked off. */
    boolean teamTalkDone() {
        return teamTalkDone;
    }

    /** The picked team-talk id ("" until picked): calm / demand / trust. */
    String teamTalkId() {
        return teamTalkId;
    }

    /** The picked team-talk label, as recorded in the full-time report. */
    String teamTalkLabel() {
        return teamTalkLabel;
    }

    /** The team-talk rows, for tests to pick through. */
    List<LinearLayout> teamTalkCards() {
        return new ArrayList<>(teamTalkCards);
    }

    boolean isFullTime() {
        return fullTime;
    }

    SimMoment currentMomentPublic() {
        return currentMoment();
    }

    List<LinearLayout> optionCards() {
        return new ArrayList<>(optionCards);
    }

    MatchSimulatorPitchView pitchView() {
        return pitchView;
    }

    MatchSimulatorTimelineView timelineView() {
        return timelineView;
    }

    /** Last per-decision debrief (Lane S4), or null before the first decision. */
    DecisionDebrief.Review lastReview() {
        return lastReview;
    }

    /** Chosen half-time talk id ("" until picked). */
    String selectedTalkId() {
        return selectedTalkId;
    }

    /** Scaffolding stage for the current moment's decision type. */
    ScaffoldingPolicy.Stage currentStage() {
        SimMoment moment = currentMoment();
        return moment == null ? ScaffoldingPolicy.Stage.GUIDED
                : stageFor(moment, selectedOptionId);
    }
}
