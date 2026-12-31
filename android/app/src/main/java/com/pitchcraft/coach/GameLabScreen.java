package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Native Game Model screen: phase tabs, shape + principles + roles on a drawn pitch, stress tests and the rule-based
 * sparring partner, plus a Simulate tab that validates the model and says whether it is ready for the Match
 * Simulator (which reads this same model from "gamelab.model"). State is stored in PitchCraftStore under
 * "gamelab.model" so it is included in the existing backup.
 * Rule-of-thumb checks written by the app author; not predictions, not AI, not source-verified.
 * Assessed practice: a stress-test run — one situation, or all of them from Simulate — can be recorded
 * as a portfolio entry with its verdict, so the work is visible in Profile → Portfolio and accumulates.
 * Deepening 4 (4 Dec 2026): 21 situations in five groups, and the sparring partner attacks the
 * weakest phase and the principles no situation has ever passed; Simulate shows the per-phase
 * record and the portfolio progression (streaks, weakest assessed phase).
 */
final class GameLabScreen {
    /** Hooks into the host activity (existing Coach K and lesson patterns). */
    interface Host {
        /** Ask Coach K in game-model mode through the existing endpoint. Callbacks run on the UI thread. */
        void askCoach(String question, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError);
        /** Title of a lesson id, or null when the lesson does not exist. */
        String lessonTitle(String id);
        boolean lessonUnlocked(String id);
        void openLesson(String id);
        void showTracks();
        /**
         * Open the Decision Trainer, where the Match Simulator starts. The simulator reads this
         * screen's model directly, so there is nothing to hand over — this is the way in. The
         * default does nothing; the host overrides it. When the Match Simulator update lands,
         * this becomes the simulator's own setup page.
         */
        default void openDecisionTrainer() { }
        /**
         * True while the coach is still on the Game Model route and the
         * activity is alive, so a late Coach K callback may repaint. The
         * default preserves hosts with no route to check; the real host
         * (CreateHub) overrides it. Route audit (b) slice 10: this screen
         * renders into the shared body, so an unguarded late render()
         * wiped whatever page the coach had moved to.
         */
        default boolean stillCurrent() { return true; }
    }

    private static final int TEXT = TrequoTheme.TEXT;
    private static final int MUTED = TrequoTheme.TEXT_MUTED;
    private static final int GREEN = TrequoTheme.SUCCESS;
    private static final int BG = TrequoTheme.BG;
    private static final String KEY = "gamelab.model";
    private static final String SPARRING_KEY = "gamelab.sparring.v1";

    private final Context context;
    private final PitchCraftStore store;
    private final PracticalPortfolioStore portfolioStore;
    private final LinearLayout root;
    private final Runnable onBack;
    private final Host host;
    private String coachReply = "";
    private String coachError = "";
    private String coachQuestion = "";
    private boolean coachBusy = false;
    // Route audit (b) slice 10: one Game Model ask in flight process-wide.
    // This screen is rebuilt per visit (new GameLabScreen in MainActivity),
    // so the instance coachBusy flag alone let leave-and-return spawn a
    // parallel ask; the static gate mirrors CoachKScreen/ReviewUi.
    private static final SubmitGuard.Gate ASK_GATE = new SubmitGuard.Gate();
    // The instance currently painting the shared body, weakly held so a
    // late callback from a superseded instance (leave-and-return rebuilt
    // the screen) cannot repaint over its replacement even when the coach
    // is back on the Game Model route. Set on every render().
    private static java.lang.ref.WeakReference<GameLabScreen> currentScreen;
    private GameLabEngine.Model model;
    private int phase = 0;
    private int section = 0;
    private boolean introOpen = false;
    private int selected = -1;
    private int triggerPick = 0;
    private int actionPick = 0;
    private int scenarioPick = 0;
    private GameLabEngine.Result result;
    // Display language for this render (device locale de); refreshed
    // in render() so every section resolves the same flag.
    private boolean german = AnalysisConfidence.german();
    private List<GameLabEngine.Result> allResults = null;

    GameLabScreen(Context context, PitchCraftStore store, LinearLayout root, Runnable onBack, Host host) {
        this.context = context; this.store = store; this.root = root; this.onBack = onBack; this.host = host;
        this.portfolioStore = new PracticalPortfolioStore(new StoreKeyValue(store));
        this.model = GameLabEngine.Model.parse(GameModelStore.open(store).gameLabRaw());
    }

    void render() {
        german = AnalysisConfidence.german();
        currentScreen = new java.lang.ref.WeakReference<>(this);
        root.removeAllViews();
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        // Audit 4 Dec 2026: back navigation is a muted text link app-wide; the
        // secondaryButton's gold label made "← Create" the loudest thing in the top row.
        TextView back = TrequoUi.secondaryButton(top.getContext(), GameLabScreenCopy.copy(german, GameLabScreenCopy.C_BACK_CREATE), onBack);
        back.setTextColor(MUTED);
        top.addView(back);
        top.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        // Wrap width in the horizontal top row: button() defaults to full
        // width for the vertical root, which would stretch this pill.
        top.addView(compactButton(introOpen ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_ABOUT_LESS) : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_ABOUT_MORE), () -> { introOpen = !introOpen; render(); }),
                new LinearLayout.LayoutParams(-2, -2));
        root.addView(top);
        // Audit 4 Dec 2026: the kicker was the primary text colour — kickers are muted
        // (simplification pass). The title below carries the screen.
        TextView kicker = label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_KICKER), TrequoTheme.TEXT_CAPTION, MUTED, true);
        kicker.setLetterSpacing(0.12f);
        root.addView(kicker);
        TextView title = TrequoA11y.heading(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TITLE), TrequoTheme.TEXT_TITLE, TEXT, true));
        title.setTypeface(TrequoType.display(context));
        root.addView(title);
        // Exhibit plaques (matchlab21): chain, uncertainty and
        // capability above tabs, pitch and every figure, so the
        // simulation room itself shows notes feeding principles,
        // model, simulation and feedback. Data as plaque only.
        root.addView(MatchLabExhibit.chainStrip(context, german));
        root.addView(MatchLabExhibit.uncertaintyPlaque(context, german, null));
        root.addView(MatchLabExhibit.capabilityPlaque(context, german));
        root.addView(label(introOpen
                ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_INTRO_OPEN)
                : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_INTRO_CLOSED), TrequoTheme.TEXT_CAPTION, MUTED, false));

        tabStrip("gamelab.phase.", GameLabScreenCopy.phaseNames(german), phase, idx -> { phase = idx; selected = -1; render(); });

        String ph = GameLabEngine.PHASES[phase];
        GameLabView pitch = new GameLabView(context);
        int opp = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, GameLabEngine.SCENARIOS.get(scenarioPick).oppKey);
        pitch.bind(model, ph, opp, selected, i -> { selected = i; section = 0; render(); });
        pitch.setDrag((i, x, y) -> { model.pos.get(ph).put(i, new int[]{x, y}); result = null; save(); render(); }, null);
        // Signature touch (audit 4 Dec 2026): the green board in a purple frame — the
        // same 8dp mount MatchLabScreen.boardFrame gives the study board. The lab's
        // pitch sat bare on the ground; framed, it reads as the FM board it is.
        // Framed artwork, not a rounded cockpit card: hairline
        // plaque frame, gold nowhere spent on the mount.
        LinearLayout frame = MatchLabExhibit.plaque(context);
        frame.setPadding(PremiumUi.dp(context, 8), PremiumUi.dp(context, 8), PremiumUi.dp(context, 8), PremiumUi.dp(context, 8));
        frame.addView(pitch, new LinearLayout.LayoutParams(-1, -2));
        root.addView(frame, new LinearLayout.LayoutParams(-1, -2));

        // One section at a time keeps the screen short. The pitch and phase tabs above stay in every section.
        List<GameLabEngine.Principle> list = model.principles.get(ph);
        // Stateful sparring (audit fix #27): the flags from the last render go in, what changed
        // comes out — and this run's flags are stored for the next render.
        GameLabEngine.Sparring sparring = GameLabEngine.critique(model, opp, previousFlagTitles());
        saveFlagTitles(sparring.current);
        List<String[]> flags = sparring.current;
        String[] names = { GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TAB_SHAPE),
                list.isEmpty() ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TAB_PRINCIPLES) : GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TAB_PRINCIPLES_COUNT, list.size()),
                GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TAB_TEST),
                flags.isEmpty() ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TAB_SPARRING) : GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TAB_SPARRING_COUNT, flags.size()),
                GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TAB_SIMULATE) };
        tabStrip("gamelab.section.", names, section, idx -> { section = idx; render(); });

        // One renderer per section, in the same order as the tabs above. The phase, its
        // principles, the opponent and the sparring report are captured per render.
        final String shownPhase = ph;
        final List<GameLabEngine.Principle> shownPrinciples = list;
        final int shownOpp = opp;
        final GameLabEngine.Sparring shownSparring = sparring;
        Runnable[] sections = {
                () -> sectionShape(shownPhase),
                () -> sectionPrinciples(shownPhase, shownPrinciples),
                this::sectionTest,
                () -> sectionSparring(shownOpp, shownSparring),
                this::sectionSimulate
        };
        // Owner loop (2026-12-31): notes -> principles -> game model ->
        // sparring/stress-test -> revision -> retest, as one guided panel
        // above whichever section is open, so feedback never ends as dead
        // text and the next move is always named with its uncertainty.
        loopPanel(shownSparring);
        sections[Math.max(0, Math.min(section, sections.length - 1))].run();
    }

    /**
     * The GameLab loop panel: current step from stored evidence only
     * (notebook entries, written principles, covered phases, stored
     * stress/sparring results, last recorded revision), guided
     * explain/example/next/uncertainty in the display language, and one
     * action button that really moves the loop — saving an observation
     * prompt or a revision into the notebook (notebook.entries, the same
     * store ProfileNotebookSection reads), or opening the section where
     * the step is done. No score and no invented number: the only counts
     * shown are the coach's own stored ones.
     */
    private void loopPanel(GameLabEngine.Sparring sparring) {
        JSONArray notes = store.getArray("notebook.entries");
        int noteCount = notes == null ? 0 : notes.length();
        int[] perPhase = GameLabEngine.principlesPerPhase(model);
        int principles = 0;
        int covered = 0;
        int firstEmpty = -1;
        for (int i = 0; i < perPhase.length; i++) {
            principles += perPhase[i];
            if (perPhase[i] > 0) covered++;
            else if (firstEmpty < 0) firstEmpty = i;
        }
        JSONObject aggregate = GameLabResults.aggregate(new StoreKeyValue(store));
        long evidenceAt = 0;
        JSONObject scenarios = aggregate.optJSONObject("scenarios");
        if (scenarios != null) {
            java.util.Iterator<String> ids = scenarios.keys();
            while (ids.hasNext()) {
                JSONObject entry = scenarios.optJSONObject(ids.next());
                if (entry != null) evidenceAt = Math.max(evidenceAt, entry.optLong("at", 0));
            }
        }
        JSONObject sparringRecord = aggregate.optJSONObject("sparring");
        if (sparringRecord != null) {
            evidenceAt = Math.max(evidenceAt, sparringRecord.optLong("at", 0));
        }
        int openFlags = sparring.current.size()
                + (aggregate.optJSONArray("exposed") == null ? 0 : aggregate.optJSONArray("exposed").length())
                + (aggregate.optJSONArray("partial") == null ? 0 : aggregate.optJSONArray("partial").length());
        long revisionAt = 0;
        try {
            revisionAt = Long.parseLong(store.get(GameLabLoop.REVISION_KEY, "0").trim());
        } catch (Exception ignored) {
            revisionAt = 0;
        }
        GameLabLoop.Step step = GameLabLoop.step(noteCount, principles, covered,
                GameLabEngine.PHASES.length, openFlags, evidenceAt, revisionAt);
        TextView heading = label(GameLabLoop.heading(german), TrequoTheme.TEXT_HEADING, TEXT, true);
        heading.setTag("gamelab.loop.heading");
        heading.setContentDescription(ChainState.read(new StoreKeyValue(store)).talkBack(german));
        root.addView(heading);
        TextView steps = label(GameLabLoop.stepLine(step, german), TrequoTheme.TEXT_CAPTION, MUTED, true);
        steps.setTag("gamelab.loop.steps");
        steps.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(steps);
        root.addView(label(GameLabLoop.explain(step, noteCount, principles, covered,
                GameLabEngine.PHASES.length, openFlags, german),
                TrequoTheme.TEXT_BODY, TEXT, false));
        root.addView(label(GameLabLoop.example(step, german), TrequoTheme.TEXT_BODY, MUTED, false));
        // The newest notebook note is the raw material for the principle
        // step; showing it here is what wires notes into the model
        // instead of leaving them in a separate room.
        if (step == GameLabLoop.Step.PRINCIPLE && noteCount > 0) {
            JSONObject newest = notes.optJSONObject(noteCount - 1);
            String text = newest == null ? "" : newest.optString("text").trim();
            if (!text.isEmpty()) {
                root.addView(label((german ? "Neueste Notiz: " : "Newest note: ") + text,
                        TrequoTheme.TEXT_BODY, MUTED, false));
            }
        }
        root.addView(label(GameLabLoop.next(step, german), TrequoTheme.TEXT_BODY, TEXT, false));
        root.addView(label(GameLabLoop.uncertainty(step, german),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        final int emptyPhase = firstEmpty;
        Button action = compactButton(GameLabLoop.actionLabel(step, german), () -> {
            switch (GameLabLoop.actionFor(step)) {
                case SAVE_OBSERVATION_PROMPT:
                    saveNotebookEntry(GameLabLoop.observationPrompt(german));
                    break;
                case OPEN_PRINCIPLES:
                    section = 1;
                    break;
                case OPEN_EMPTY_PHASE:
                    if (emptyPhase >= 0) phase = emptyPhase;
                    section = 1;
                    break;
                case RECORD_REVISION: {
                    String flagTitle = sparring.current.isEmpty() ? "" : sparring.current.get(0)[1];
                    String flagTry = sparring.current.isEmpty() || sparring.current.get(0).length < 4
                            ? "" : sparring.current.get(0)[3];
                    saveNotebookEntry(GameLabLoop.revisionNote(flagTitle, flagTry, german));
                    store.put(GameLabLoop.REVISION_KEY,
                            String.valueOf(System.currentTimeMillis()));
                    break;
                }
                case OPEN_TEST:
                default:
                    section = 2;
                    break;
            }
            render();
        });
        action.setTag("gamelab.loop.action");
        action.setContentDescription(GameLabLoop.actionLabel(step, german) + ". " + GameLabLoop.next(step, german));
        root.addView(action);
    }

    /** Appends one loop entry to the shared notebook store, tagged for search. */
    private void saveNotebookEntry(String text) {
        try {
            JSONArray notes = store.getArray("notebook.entries");
            if (notes == null) notes = new JSONArray();
            JSONObject note = new JSONObject();
            note.put("text", text);
            note.put("tags", GameLabLoop.NOTE_TAG);
            note.put("created", System.currentTimeMillis());
            notes.put(note);
            store.put("notebook.entries", notes.toString());
            PremiumUi.toast(context, GameLabLoop.savedToast(german));
        } catch (Exception e) {
            android.util.Log.w("TrequoCode", "GameLab loop note not saved: "
                    + e.getClass().getSimpleName());
        }
    }

    /** The flag titles from the last sparring run, or an empty list on the first run. */
    private List<String> previousFlagTitles() {
        List<String> out = new ArrayList<>();
        String raw = store.get(SPARRING_KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            String t = line.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private void saveFlagTitles(List<String[]> flags) {
        StringBuilder sb = new StringBuilder();
        for (String[] f : flags) {
            if (f.length < 2 || f[1] == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(f[1]);
        }
        store.put(SPARRING_KEY, sb.toString());
    }

    private void sectionShape(String ph) {
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SHAPE_HEADING), TrequoTheme.TEXT_HEADING, TEXT, true));
        java.util.List<Button> forms = new java.util.ArrayList<>();
        for (final String f : GameLabEngine.FORMATIONS) {
            Button b = compactButton(f, () -> { model.formation.put(ph, f); model.pos.get(ph).clear(); result = null; save(); render(); });
            b.setTextSize(TrequoTheme.TEXT_LABEL);
            markSelected(b, f.equals(model.formation.get(ph)));
            forms.add(b);
        }
        addChips(forms, -2);
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SHAPE_DRAG_HINT), TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SHAPE_OPPONENT), TrequoTheme.TEXT_BODY, TEXT, true));
        java.util.List<Button> oforms = new java.util.ArrayList<>();
        for (final String f : GameLabEngine.FORMATIONS) {
            Button b = compactButton(f, () -> { model.opp.put(ph, f); save(); render(); });
            b.setTextSize(TrequoTheme.TEXT_LABEL);
            markSelected(b, f.equals(model.oppShape(ph)));
            oforms.add(b);
        }
        addChips(oforms, -2);
        root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SHAPE_RESET), () -> { model.pos.get(ph).clear(); result = null; save(); render(); }));

        if (selected >= 0) {
            root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_PLAYER_ROLE, selected + 1, GameLabCopy.phaseName(ph, german)), TrequoTheme.TEXT_BODY, TEXT, true));
            List<String> names = new ArrayList<>();
            names.add(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_ROLE_NONE));
            for (String r : GameLabScreenCopy.roleTexts(german)) names.add(r);
            String cur = model.roles.get(ph).get(selected);
            int curIdx = cur == null ? 0 : GameLabEngine.indexOf(GameLabEngine.ROLES, cur) + 1;
            root.addView(spinner(names.toArray(new String[0]), curIdx, p -> {
                if (p == 0) model.roles.get(ph).remove(selected); else model.roles.get(ph).put(selected, GameLabEngine.ROLES[p - 1]);
                result = null; save();
            }));
            root.addView(compactButton(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_PLAYER_DONE, selected + 1), () -> { selected = -1; render(); }));
        } else {
            root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_PLAYER_TAP_HINT), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    private void sectionPrinciples(String ph, List<GameLabEngine.Principle> list) {
        root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_PRINCIPLES_HEADING, GameLabCopy.phaseName(ph, german)), TrequoTheme.TEXT_HEADING, TEXT, true));
        if (list.isEmpty()) root.addView(TrequoUi.stateCard(context, "empty", GameLabScreenCopy.copy(german, GameLabScreenCopy.C_PRINCIPLES_EMPTY_TITLE), GameLabScreenCopy.copy(german, GameLabScreenCopy.C_PRINCIPLES_EMPTY_BODY), null, null));
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            float dd = context.getResources().getDisplayMetrics().density;
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) (52 * dd));
            // Audit 4 Dec 2026: the number was gold once per principle — gold repeated
            // down a list while the screen had no gold primary action. Muted; the serif
            // face keeps the number's character.
            TextView num = label(String.valueOf(i + 1), TrequoTheme.TEXT_HEADING, MUTED, true);
            num.setTypeface(TrequoType.display(context));
            num.setMinWidth((int) (28 * dd));
            row.addView(num);
            row.addView(label(GameLabCopy.principleText(list.get(i), AnalysisConfidence.german()), TrequoTheme.TEXT_BODY, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
            Button del = compactButton("\u2715", () ->
                // Destructive, no undo (route audit (b) slice 7): confirm
                // first, naming the principle that goes.
                ActivityStage.confirmSheetDestructive(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_REMOVE_TITLE),
                        GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_REMOVE_BODY, GameLabCopy.principleText(list.get(idx), german)),
                        GameLabScreenCopy.copy(german, GameLabScreenCopy.C_REMOVE_CONFIRM), GameLabScreenCopy.copy(german, GameLabScreenCopy.C_REMOVE_KEEP),
                        () -> { list.remove(idx); result = null; save(); render(); }));
            del.setContentDescription(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_REMOVE_CD, i + 1));
            row.addView(del);
            root.addView(row);
            if (!GameLabEngine.triggerFitsPhase(ph, list.get(i).trigger)) {
                root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TRIGGER_BELONGS, GameLabCopy.fittingPhaseNames(list.get(i).trigger, german), GameLabCopy.phaseName(ph, german)), TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
            }
            View rl = new View(context);
            rl.setBackgroundColor(TrequoTheme.BORDER);
            root.addView(rl, new LinearLayout.LayoutParams(-1, Math.max(1, (int) dd)));
        }
        root.addView(spinner(GameLabScreenCopy.triggerTexts(german), triggerPick, p -> triggerPick = p));
        root.addView(spinner(GameLabScreenCopy.actionTexts(german), actionPick, p -> actionPick = p));
        root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_ADD_PRINCIPLE), () -> {
            model.add(ph, GameLabEngine.TRIGGERS[triggerPick], GameLabEngine.ACTIONS[actionPick]);
            result = null; save(); render();
        }));
    }

    private void sectionTest() {
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TEST_HEADING), TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TEST_INTRO), TrequoTheme.TEXT_CAPTION, MUTED, false));
        int tagged = GameLabEngine.withTag("set-piece").size() + GameLabEngine.withTag("red-card").size()
                + GameLabEngine.withTag("game-state").size() + GameLabEngine.withTag("transition").size()
                + GameLabEngine.withTag("build-up").size();
        root.addView(label(GameLabScreenCopy.fmt(german,
                        GameLabEngine.SCENARIOS.size() == 1
                                ? GameLabScreenCopy.C_TEST_GROUPS_ONE
                                : GameLabScreenCopy.C_TEST_GROUPS_OTHER,
                        GameLabEngine.SCENARIOS.size(), GameLabEngine.withTag("set-piece").size(), GameLabEngine.withTag("red-card").size(), GameLabEngine.withTag("game-state").size(), GameLabEngine.withTag("transition").size(), GameLabEngine.withTag("build-up").size(), GameLabEngine.SCENARIOS.size() - tagged),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        String[] titles = new String[GameLabEngine.SCENARIOS.size()];
        for (int i = 0; i < titles.length; i++) titles[i] = GameLabScenarioCopy.title(GameLabEngine.SCENARIOS.get(i), AnalysisConfidence.german());
        root.addView(spinner(titles, scenarioPick, p -> { if (p != scenarioPick) { scenarioPick = p; result = null; render(); } }));
        Button runOne = compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_RUN_ONE), () -> {
            result = GameLabEngine.run(model, GameLabEngine.SCENARIOS.get(scenarioPick));
            GameLabResults.recordStressTest(new StoreKeyValue(store), result, System.currentTimeMillis());
            saveResult(result);
            allResults = null;
            render();
        });
        runOne.setTag("gamelab.run.one"); // chain-walk stable finder (train74)
        root.addView(runOne);
        JSONObject stored = GameLabEngine.parseResults(store.get(GameLabEngine.RESULTS_KEY, "{}"));
        int covered = GameLabEngine.countStatus(stored, "covered");
        int partial = GameLabEngine.countStatus(stored, "partial");
        int exposed = GameLabEngine.countStatus(stored, "exposed");
        if (covered + partial + exposed > 0) {
            root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TEST_STORED, covered, GameLabEngine.SCENARIOS.size(), partial, exposed, GameLabEngine.coveredPhases(stored).size(), GameLabEngine.PHASES.length),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_RUN_ALL), () -> { allResults = GameLabEngine.runAll(model); result = null; render(); }));
        if (allResults != null) {
            for (int i = 0; i < allResults.size(); i++) {
                final int idx = i;
                GameLabEngine.Result r = allResults.get(i);
                root.addView(compactButton(r.statusLabel() + " \u00b7 " + GameLabScenarioCopy.title(r.scenario, AnalysisConfidence.german()), () -> {
                    scenarioPick = idx;
                    result = GameLabEngine.run(model, GameLabEngine.SCENARIOS.get(idx));
                    allResults = null;
                    render();
                }));
            }
        }
        if (result != null) renderResult(result);
        if (result != null && !"na".equals(result.status)) {
            root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_RECORD_ASSESSED), () -> {
                GameLabEngine.AssessedRun assessed = GameLabEngine.assess(model, result.scenario);
                // The detail is the compact verdict line (status, checks, blocking issues); the
                // store caps text at 120 chars, and the full verdict wording is on this screen.
                recordLab(PracticalPortfolio.LabEntry.KIND_ASSESSED, result.scenario.title,
                        assessed.summaryLine(), assessed.passed, result.scenario.id);
                render();
            }));
            PracticalPortfolio portfolio = portfolioStore.load();
            int done = 0;
            for (PracticalPortfolio.LabEntry e : portfolio.labEntries)
                if (PracticalPortfolio.LabEntry.KIND_ASSESSED.equals(e.kind) && result.scenario.id.equals(e.sourceId)) done++;
            if (done > 0) root.addView(label(GameLabScreenCopy.fmt(german, done == 1 ? GameLabScreenCopy.C_RECORDED_TIMES_ONE : GameLabScreenCopy.C_RECORDED_TIMES_OTHER, done), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    /** Persists one stress-test result per scenario under gamelab.results.v1, so the
     * result survives the screen and feeds the competency model and the portfolio.
     * A result that cannot be stored is still shown; the screen is the record then. */
    private void saveResult(GameLabEngine.Result r) {
        try {
            JSONObject all = GameLabEngine.parseResults(store.get(GameLabEngine.RESULTS_KEY, "{}"));
            JSONObject entry = new JSONObject();
            entry.put("status", r.status);
            entry.put("open", r.open.size());
            entry.put("at", System.currentTimeMillis());
            all.put(r.scenario.id, entry);
            store.put(GameLabEngine.RESULTS_KEY, all.toString());
        } catch (Exception e) {
                android.util.Log.w("TrequoCode", "GameLab result not saved: "
                        + e.getClass().getSimpleName());
            }
    }

    private void sectionSparring(int opp, GameLabEngine.Sparring sparring) {
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SPARRING_HEADING), TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SPARRING_CAPTION), TrequoTheme.TEXT_CAPTION, MUTED, false));
        List<String[]> flags = sparring.current;
        // Persist the sparring verdict (deduped inside: unchanged flags write nothing, so the
        // per-render call below cannot spam the log). Audit P1 #8, 5 Dec 2026.
        GameLabResults.recordSparringIfChanged(new StoreKeyValue(store), flags, opp, System.currentTimeMillis());
        for (String cleared : sparring.cleared) {
            root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_CLEARED, cleared), TrequoTheme.TEXT_BODY, GREEN, false));
        }
        // Rubric v2 (item 3): the four reasoning checks, read off the model's own structure —
        // a missed check names the missing move, never a grade.
        JSONObject reasoning = GameLabEngine.reasoningChecks(model, opp);
        root.addView(label(GameLabScreenCopy.reasoningSummary(reasoning.optJSONObject("checks"), german), TrequoTheme.TEXT_BODY, MUTED, false));
        if (host != null) {
            root.addView(compactButton(coachBusy ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_THINKING) : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_CHALLENGE), () -> {
                if (coachBusy) return;
                coachQuestion = GameLabEngine.summaryWithChallenge(model, opp);
                askCoachK();
            }));
            // Lane E (3 Dec 2026): the reply is an editorial passage — serif body with a byline and the
            // AI label — never a chat bubble. An error is a state card with a retry that repeats the
            // captured summary; the old code rendered the error text as if it were the reply, which
            // mislabelled a failure as coaching. Deliberate behaviour correction; see MANIFEST.md.
            if (!coachReply.isEmpty()) {
                LinearLayout passage = new LinearLayout(context);
                passage.setOrientation(LinearLayout.VERTICAL);
                passage.setPadding(0, PremiumUi.dp(context, 12), 0, PremiumUi.dp(context, 4));
                // Audit 4 Dec 2026: the byline was gold — kickers are muted. The reply
                // itself is the value here, not its label.
                TextView byline = label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_BYLINE), TrequoTheme.TEXT_LABEL, MUTED, true);
                byline.setLetterSpacing(0.12f);
                passage.addView(byline);
                TextView body = label(coachReply, TrequoTheme.TEXT_BODY + 1, TEXT, false);
                body.setTypeface(TrequoType.body(context));
                passage.addView(body);
                passage.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_AI_LABEL), TrequoTheme.TEXT_CAPTION, MUTED, false));
                root.addView(passage);
                // Merged from main (Game Model sparring follow-ups): offered under the reply.
                GameLabEngine.Result weakest = null;
                for (GameLabEngine.Result r : GameLabEngine.runAll(model)) {
                    if ("exposed".equals(r.status) || "partial".equals(r.status)) { weakest = r; break; }
                }
                if (weakest != null && !coachBusy) {
                    final GameLabEngine.Result target = weakest;
                    root.addView(compactButton(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_FOLLOWUP_WEAKEST, GameLabScenarioCopy.title(target.scenario, german)), () -> {
                        if (coachBusy) return;
                        coachQuestion = GameLabEngine.summaryWithChallenge(model, opp)
                                + "\nFollow-up — attack the weakest point (" + target.scenario.title + "): what exactly breaks, and what single change fixes it?";
                        askCoachK();
                    }));
                }
                if (model.principles.get("setPiece").isEmpty() && !coachBusy) {
                    root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_FOLLOWUP_SET_PIECE), () -> {
                        if (coachBusy) return;
                        coachQuestion = GameLabEngine.summaryWithChallenge(model, opp)
                                + "\nFollow-up — my model has no set-piece plan at all. Attack that gap: what does an opponent do to us from set pieces, for and against?";
                        askCoachK();
                    }));
                }
                // Deeper sparring: press Coach K on the weakest phase itself, not just the
                // weakest single situation — the phase is where the model keeps failing.
                if (!coachBusy) {
                    final String weakestPhase = GameLabEngine.weakestPhase(model);
                    root.addView(compactButton(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_FOLLOWUP_PHASE, GameLabCopy.phaseName(weakestPhase, german)), () -> {
                        if (coachBusy) return;
                        coachQuestion = GameLabEngine.summaryWithChallenge(model, opp)
                                + "\nFollow-up — attack the weakest phase (" + GameLabEngine.phaseName(weakestPhase) + "): " + GameLabEngine.weakestPhaseLine(model) + " What exactly breaks, and what single change fixes it?";
                        askCoachK();
                    }));
                }
            } else if (!coachError.isEmpty()) {
                root.addView(TrequoUi.stateCard(context, "error", GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_ERROR_TITLE),
                        coachError, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TRY_AGAIN), () -> {
                            if (coachBusy) return;
                            askCoachK();
                        }));
            }
        }
        if (flags.isEmpty()) root.addView(TrequoUi.stateCard(context, "empty", GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NO_PROBLEMS_TITLE), GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NO_PROBLEMS_BODY), null, null));
        for (String[] f : flags) {
            int c = "high".equals(f[0]) ? TrequoTheme.SEVERITY_HIGH : "med".equals(f[0]) ? TrequoTheme.SEVERITY_MED : MUTED;
            root.addView(label(f[1], 14, c, true));
            root.addView(label(f[2], TrequoTheme.TEXT_BODY, MUTED, false));
            // Audit 4 Dec 2026: "Try:" was gold once per flag — gold spent on a
            // suggestion. Secondary text now; the severity colour carries the flag.
            root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TRY_LINE, f[3]), 13, TrequoTheme.TEXT_SECONDARY, false));
            // ...and the flags ran together with no separation (principles and result
            // steps both have hairline rules between rows). One rule per flag.
            View flagRule = new View(context);
            flagRule.setBackgroundColor(TrequoTheme.BORDER);
            root.addView(flagRule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(context, 1))));
        }
        // Flags clear: the partner escalates instead of going quiet, with the first open
        // stress-test question as the next challenge for Coach K.
        if (flags.isEmpty() && !sparring.challenge.isEmpty() && host != null) {
            root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NEXT_LEVEL), TrequoTheme.TEXT_HEADING, TEXT, true));
            root.addView(label(sparring.challenge, TrequoTheme.TEXT_BODY, TEXT, false));
            root.addView(compactButton(coachBusy ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_THINKING) : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_CHALLENGE_ONLINE), () -> {
                if (coachBusy) return;
                coachQuestion = sparring.challenge;
                askCoachK();
            }));
        }
    }

    /**
     * Single-flight Coach K ask for every sparring entry point above
     * (route audit (b) slice 10). The gate is acquired before any state
     * is cleared, so a busy tap — only reachable from a rebuilt screen
     * while an earlier ask is still in flight — banners and leaves this
     * screen and the in-flight reply untouched. The gate releases first
     * in every terminal callback, before the still-current check, so a
     * dropped late reply cannot hold it; the reply/error is stored on
     * this instance either way, but render() only runs while this
     * instance is still the one painting the Game Model route, never
     * over another page or a rebuilt replacement screen. A
     * synchronous throw from the host is folded into the error state
     * instead of crashing the tap.
     */
    /** True while this instance may repaint: still the current screen on its route. */
    private boolean isCurrentScreen() {
        return currentScreen != null && currentScreen.get() == this && host.stillCurrent();
    }

    private void askCoachK() {
        if (!ASK_GATE.tryAcquire()) {
            ActivityStage.banner(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_BUSY_BANNER));
            return;
        }
        coachBusy = true; coachReply = ""; coachError = "";
        render();
        try {
            host.askCoach(coachQuestion,
                    reply -> {
                        ASK_GATE.release();
                        coachBusy = false; coachReply = reply;
                        if (isCurrentScreen()) render();
                    },
                    error -> {
                        ASK_GATE.release();
                        coachBusy = false; coachError = error;
                        if (isCurrentScreen()) render();
                    });
        } catch (RuntimeException e) {
            ASK_GATE.release();
            coachBusy = false;
            coachError = GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_COACH_UNAVAILABLE, e.getMessage());
            if (isCurrentScreen()) render();
        }
    }

    private void sectionSimulate() {
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SIMULATE_HEADING), TrequoTheme.TEXT_HEADING, TEXT, true));
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SIMULATE_INTRO), TrequoTheme.TEXT_CAPTION, MUTED, false));
        List<String[]> issues = GameLabEngine.validate(model);
        boolean ready = GameLabEngine.readyForSimulation(model);
        int high = 0;
        for (String[] v : issues) if ("high".equals(v[0])) high++;
        root.addView(label(ready ? GameLabScreenCopy.copy(german, GameLabScreenCopy.C_READY) : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NOT_READY) + (high > 0 ? GameLabScreenCopy.fmt(german, high == 1 ? GameLabScreenCopy.C_BLOCKING_ISSUES_ONE : GameLabScreenCopy.C_BLOCKING_ISSUES_OTHER, high) : ""),
                TrequoTheme.TEXT_HEADING, ready ? TrequoTheme.SUCCESS : TrequoTheme.WARNING, true));
        int[] per = GameLabEngine.principlesPerPhase(model);
        StringBuilder cov = new StringBuilder();
        for (int i = 0; i < GameLabEngine.PHASES.length; i++) {
            if (i > 0) cov.append(" \u00b7 ");
            cov.append(GameLabCopy.phaseName(GameLabEngine.PHASES[i], german)).append(" ").append(per[i]);
        }
        root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_PRINCIPLES_PER_PHASE, cov.toString()), TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Per-phase record: how much is written there, and how much of it holds up in the
        // situations that test that phase — plus the weakest phase in plain words.
        for (GameLabEngine.PhaseReport r : GameLabEngine.phaseReports(model)) {
            root.addView(label(GameLabScreenCopy.fmt(german, r.principles == 1 ? GameLabScreenCopy.C_PHASE_REPORT_ONE : GameLabScreenCopy.C_PHASE_REPORT_OTHER,
                    GameLabCopy.phaseName(r.phase, german), r.principles, r.checksPassed, r.checksTotal),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        root.addView(label(GameLabEngine.weakestPhaseLine(model), TrequoTheme.TEXT_BODY, TEXT, false));
        if (issues.isEmpty()) {
            root.addView(TrequoUi.stateCard(context, "empty", GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NO_PROBLEMS_TITLE), GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NO_PROBLEMS_BODY), null, null));
        }
        for (String[] f : issues) {
            int c = "high".equals(f[0]) ? TrequoTheme.SEVERITY_HIGH : "med".equals(f[0]) ? TrequoTheme.SEVERITY_MED : MUTED;
            root.addView(label(f[1], 14, c, true));
            root.addView(label(f[2], TrequoTheme.TEXT_BODY, MUTED, false));
            root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TRY_LINE, f[3]), 13, EditorialUi.GOLD, false));
        }
        List<String> untested = new ArrayList<>();
        for (GameLabEngine.Result r : GameLabEngine.runAll(model)) if ("na".equals(r.status)) untested.add(GameLabScenarioCopy.title(r.scenario, AnalysisConfidence.german()));
        if (!untested.isEmpty()) {
            root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_NOT_TESTED), TrequoTheme.TEXT_CAPTION, MUTED, false));
            for (String t : untested) root.addView(label("\u00b7 " + t, TrequoTheme.TEXT_BODY, MUTED, false));
        }
        root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_RECORD_FULL_RUN), () -> {
            List<GameLabEngine.AssessedRun> runs = GameLabEngine.assessAll(model);
            int passed = GameLabEngine.passedCount(runs);
            int applicable = GameLabEngine.applicableCount(runs);
            recordLab(PracticalPortfolio.LabEntry.KIND_ASSESSED, "Full assessed run",
                    passed + " of " + applicable + " applicable situations passed · "
                            + GameLabEngine.SCENARIOS.size() + " situations tested",
                    passed == applicable && applicable > 0, "all");
            render();
        }));
        PracticalPortfolio portfolio = portfolioStore.load();
        int assessed = portfolio.labCount(PracticalPortfolio.LabEntry.KIND_ASSESSED);
        if (assessed > 0) {
            root.addView(label(GameLabScreenCopy.fmt(german, assessed == 1 ? GameLabScreenCopy.C_LAB_EVIDENCE_ONE : GameLabScreenCopy.C_LAB_EVIDENCE_OTHER,
                    assessed, portfolio.labPassed(PracticalPortfolio.LabEntry.KIND_ASSESSED)),
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            String progression = PracticalPortfolio.progressionLine(portfolio.labEntries);
            if (!progression.isEmpty()) root.addView(label(progression, TrequoTheme.TEXT_CAPTION, MUTED, false));
            int shown = 0;
            for (int i = portfolio.labEntries.size() - 1; i >= 0 && shown < 5; i--) {
                PracticalPortfolio.LabEntry e = portfolio.labEntries.get(i);
                if (!PracticalPortfolio.LabEntry.KIND_ASSESSED.equals(e.kind)) continue;
                root.addView(label(PracticalPortfolio.labLine(e), TrequoTheme.TEXT_CAPTION, MUTED, false));
                shown++;
            }
        }
        if (host != null) {
            root.addView(compactButton(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_OPEN_TRAINER), () -> host.openDecisionTrainer()));
        }
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_SIMULATOR_NOTE),
                TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    /** One row at normal font scale; above 1.15x the chips wrap into rows of two so words never break mid-word. */
    private void addChips(java.util.List<Button> chips, int height) {
        boolean big = context.getResources().getConfiguration().fontScale > 1.15f;
        int per = big ? 2 : chips.size();
        for (int start = 0; start < chips.size(); start += per) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = start; i < start + per; i++) {
                if (i < chips.size()) row.addView(chips.get(i), new LinearLayout.LayoutParams(0, big ? -2 : height, 1f));
                else row.addView(new android.view.View(context), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            root.addView(row);
        }
    }

    /** One horizontally scrolling strip of text tabs: the selected tab is gold with an underline, every tab is at least 48dp tall. */
    private void tabStrip(String tagPrefix, String[] names, int current, java.util.function.IntConsumer onPick) {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(context);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            boolean on = i == current;
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(context);
            t.setText(names[i]);
            t.setTextSize(TrequoTheme.TEXT_LABEL);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            t.setTextColor(on ? TrequoTheme.accent() : MUTED);
            t.setGravity(android.view.Gravity.CENTER);
            t.setPadding(PremiumUi.dp(context, 14), 0, PremiumUi.dp(context, 14), 0);
            t.setMaxLines(1);
            // Audit 4 Dec 2026: 46dp — below the app's 48dp touch target (the comment
            // above already promised 48). Now 48, as promised.
            t.setMinHeight(PremiumUi.dp(context, 48));
            t.setMinimumHeight(PremiumUi.dp(context, 48));
            cell.addView(t, new LinearLayout.LayoutParams(-2, -2));
            View bar = new View(context);
            bar.setBackgroundColor(on ? TrequoTheme.accent() : PremiumUi.TRANSPARENT);
            cell.addView(bar, new LinearLayout.LayoutParams(-1, PremiumUi.dp(context, 2)));
            cell.setTag(tagPrefix + i);
            cell.setClickable(true);
            TrequoA11y.buttonRole(cell);
            cell.setSelected(on);
            cell.setContentDescription(on ? GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_TAB_SELECTED, names[i]) : names[i]);
            cell.setOnClickListener(v -> onPick.accept(idx));
            row.addView(cell, new LinearLayout.LayoutParams(-2, -2));
        }
        hs.addView(row, new android.widget.FrameLayout.LayoutParams(-2, -2));
        root.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        View rule = new View(context);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        root.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(context, 1) / 2)));
    }


    /** Tighter button: 48dp minimum height keeps the touch target (PremiumUi.TOUCH_DP), small side padding fits five tabs on 360dp. */
    private Button compactButton(String value, Runnable action) {
        Button b = button(value, action);
        b.setMinHeight(PremiumUi.dp(context, 48));
        b.setMinimumHeight(PremiumUi.dp(context, 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(PremiumUi.dp(context, 3), 0, PremiumUi.dp(context, 3), 0);
        return b;
    }

    private void renderResult(GameLabEngine.Result r) {
        int c = "na".equals(r.status) ? MUTED : "covered".equals(r.status) ? TrequoTheme.SUCCESS : "partial".equals(r.status) ? TrequoTheme.WARNING : TrequoTheme.ERROR;
        float dd = context.getResources().getDisplayMetrics().density;
        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setTag("gamelab.result.status");
        View bar = new View(context);
        bar.setBackgroundColor(c);
        head.addView(bar, new LinearLayout.LayoutParams((int) (4 * dd), -1));
        TextView ht = label(r.statusLabel() + " \u00b7 " + GameLabScenarioCopy.title(r.scenario, AnalysisConfidence.german()), TrequoTheme.TEXT_HEADING, c, true);
        ht.setPadding((int) (10 * dd), (int) (6 * dd), 0, (int) (6 * dd));
        head.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.setMargins(0, (int) (8 * dd), 0, (int) (4 * dd));
        root.addView(head, hlp);
        int n = 0;
        for (GameLabEngine.Step s : r.steps) {
            String mark = s.ok == null ? "" : s.ok ? "\u2713 " : "\u2715 ";
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setTag("gamelab.result.step." + n);
            row.setPadding(0, (int) (8 * dd), 0, (int) (8 * dd));
            // Audit 4 Dec 2026: as the principle numbers — gold repeated down a list.
            // Muted; the serif face stays.
            TextView num = label(String.valueOf(++n), TrequoTheme.TEXT_HEADING, MUTED, true);
            num.setTypeface(TrequoType.display(context));
            num.setMinWidth((int) (28 * dd));
            row.addView(num, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout col = new LinearLayout(context);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(label(mark + s.label, 14, s.ok == null ? TEXT : s.ok ? TrequoTheme.SUCCESS : TrequoTheme.ERROR, true));
            col.addView(label(s.text, TrequoTheme.TEXT_BODY, MUTED, false));
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            root.addView(row);
            View rl = new View(context);
            rl.setBackgroundColor(TrequoTheme.BORDER);
            root.addView(rl, new LinearLayout.LayoutParams(-1, Math.max(1, (int) dd)));
        }
        StringBuilder a = new StringBuilder();
        for (String s : GameLabScenarioCopy.assumptions(r.scenario, german)) a.append(s).append(' ');
        root.addView(label(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_ASSUMPTIONS, a.toString()), TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(label(german ? GameLabScenarioCopy.groundedNote(r.scenario, true)
                : r.grounded ? r.scenario.groundedNote : GameLabScreenCopy.copy(german, GameLabScreenCopy.C_AUTHORED_NOTE), TrequoTheme.TEXT_CAPTION, MUTED, false));
        if (!r.open.isEmpty() && host != null) {
            boolean header = false;
            for (final String id : r.scenario.lessons) {
                String title = host.lessonTitle(id);
                if (title == null) continue;
                if (!header) { root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_STUDY_NEXT), TrequoTheme.TEXT_CAPTION, MUTED, false)); header = true; }
                final boolean open = host.lessonUnlocked(id);
                root.addView(compactButton(open ? title : GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_LOCKED_LESSON, title), () -> { if (open) host.openLesson(id); else host.showTracks(); }));
            }
        }
        root.addView(label(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_QUALITATIVE_NOTE), TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    private void save() { GameModelStore.open(store).putGameLabRaw(model.serialize()); }

    /** Writes one lab-work entry into the practical portfolio; only called when the coach did the work. */
    private void recordLab(String kind, String title, String detail, boolean passed, String sourceId) {
        PracticalPortfolio.LabEntry e = PracticalPortfolio.lab(kind, title, detail, passed, sourceId);
        if (e == null) return;
        PracticalPortfolio portfolio = portfolioStore.load();
        portfolio.labEntries.add(e);
        if (portfolioStore.save(portfolio)) PremiumUi.toast(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TOAST_RECORDED));
        else PremiumUi.toast(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_TOAST_NOT_SAVED));
    }

    private interface Pick { void on(int index); }

    private ActivityStage.ChoiceField spinner(String[] items, int selectedIndex, Pick pick) {
        ActivityStage.ChoiceField s = ActivityStage.choiceField(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_CHOOSE), items,
                selectedIndex, pick::on);
        float dd = context.getResources().getDisplayMetrics().density;
        s.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        ((LinearLayout.LayoutParams) s.getLayoutParams()).setMargins(0, (int) (6 * dd), 0, (int) (6 * dd));
        s.setTag("gamelab.picker");
        return s;
    }

    private Button button(String value, Runnable action) {
        Button b = TrequoUi.actionButton(new Button(context), value, false, TEXT, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2)); // full width, no margins: callers override on addView; setLayoutParams(null) throws NPE
        return b;
    }

    /** Selected choice is a filled accent chip; others keep the quiet surface. */
    private void markSelected(Button b, boolean on) {
        if (!on) { b.setAlpha(0.85f); return; }
        b.setAlpha(1f);
        // Audit 4 Dec 2026: the selected chip was a cream pill — the pre-purple
        // treatment. Selection states keep their gold (simplification pass); the chip
        // is now the gold pill with an on-accent label, as the tabs are gold text.
        b.setBackground(TrequoUi.fill(context, TrequoTheme.accent(), 6, 0, 0));
        b.setTextColor(TrequoTheme.onAccent());
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        // Audit 4 Dec 2026: this was raw pixels (8px/4px) — on a 3x screen the labels
        // had ~3dp/1dp of air and the whole screen's rhythm collapsed with density.
        // Density-scaled now, like every other label helper in the app.
        t.setPadding(0, PremiumUi.dp(context, 8), 0, PremiumUi.dp(context, 4));
        return t;
    }
}
