package com.pitchcraft.coach;
import android.app.Activity;
import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Decision Trainer as the "You Decide" column (Lane E, UI/UX transformation, 3 Dec 2026).
 *
 * The magazine concept: a real situation presented as a feature — kicker, serif headline, standfirst,
 * the situation drawn on the board — the learner's choice, then the verdict. The chalkboard
 * instrument is used where the decision actually happens: the pitch diagram with magnetic discs and
 * chalk arrows, the cues ticked in chalk, the chosen option marked in gold chalk (gold is the
 * decision, and only the decision). Everything around the board is editorial: serif headlines,
 * standfirsts, figure captions, ruled sections.
 *
 * Behaviour is unchanged from the main-HEAD screen: same flow (notice cues, pick an action, give
 * reasoning, read the feedback), same engine calls (one {@link DecisionEngine#record} per decision —
 * scored once), same revisit scheduling, same Coach K challenge through the existing CoachAsk path,
 * same rubric-gated mastery (none of it lives here). Real coaching language comes from the authored
 * scenarios (pressing triggers, Restverteidigung, decision protocols); nothing is invented here.
 *
 * Scenario families (12 Dec 2026): rung 1 is a worked example — the reasoning is shown in
 * full and NO attempt is recorded ({@link DecisionEngine#markWorkedExampleSeen} only
 * unlocks the guided rung), so it can never count as first-attempt evidence. Rung 2 is
 * cue-guided, rung 3 is cold with closer options and unnamed cues; the scaffold fades as
 * the theme's stored rung rises. Hypothetical situations are labelled as such, and every
 * verdict stays authored-not-validated coaching judgment.
 *
 * T4 (dark-purple redesign, 4 Dec 2026; re-tokened to dark violet paper, 15 Dec 2026): the
 * Decision Trainer as an FM "team talk / big decision"
 * card — the scenario is the headline, the options are a team-sheet list (shirt number, move glyph,
 * move name), the verdict is an FM-style decision outcome. Gold is {@link TrequoTheme#accent()}
 * throughout (the default accent is violet #B896FF on paper #201438); the pitch stays green
 * (tactical tokens, never recoloured). No numeric grade exists for a decision — the engine gives a
 * verdict word and a cue reading, never a score (see {@link DecisionEngine#review}) — so the gold
 * numerals in the verdict are real counts from the stored feedback (key cues spotted of key cues),
 * never an invented rating. Chrome only: no logic, store-key, page-key or copy changes.
 */
final class DecisionTrainerScreen {
    private final Activity a;
    private final LinearLayout body;
    private final DecisionEngine engine;
    private final Runnable onBack;
    private final CoachAsk coach;
    private final KeyValueStore kv;
    private final Runnable onOpenFeedback;
    private final Runnable onOpenSimulator;

    private String scenarioId;
    private boolean feedbackStep = false;
    private String optionId = null;
    private final List<String> cues = new ArrayList<>();
    private String reasoning = "";
    /** Pre-verdict certainty tap (P2, 6 Dec 2026); 0 until the learner taps a level. */
    private int certainty = 0;
    private JSONObject result = null;
    /** Adaptive-difficulty readout after the last recorded decision (audit Area 3 wiring). */
    private String adaptiveLine = "";
    /** Predicted-vs-actual line after a transfer attempt (P0-7 calibration). */
    private String transferCalibrationLine = "";
    private String coachReply = "";
    private FeedbackLoop feedbackLoop;
    private FeedbackLoop.Result loopResult;
    private FeedbackLoopView loopView;
    private Runnable loopRetry;
    /** The practice task the last loop run earned; shown with the result, reset on a new run. */
    private PracticeTask loopTask;
    private final Set<String> openFolds = new HashSet<>();
    private View verdictAnchor = null;
    private View questionAnchor = null;
    private long seed = System.nanoTime();

    private DecisionTrainerScreen(Activity a, LinearLayout body, DecisionEngine engine, Runnable onBack,
                                  CoachAsk coach, KeyValueStore kv, Runnable onOpenFeedback, Runnable onOpenSimulator) {
        this.kv = kv;
        this.a = a;
        this.body = body;
        this.engine = engine;
        this.onBack = onBack;
        this.coach = coach;
        this.onOpenFeedback = onOpenFeedback;
        this.onOpenSimulator = onOpenSimulator;
    }

    /** Feedback loop built from the existing Coach K hook; null when construction fails, so a loop failure never breaks the screen. No logged match data bears on a hypothetical scenario, so the source is an empty log and the data check honestly says TOO_THIN. */
    private static FeedbackLoop safeLoop(CoachAsk coach, KeyValueStore kv) {
        try { return FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv); } catch (Exception ignored) { return null; }
    }

    static String readAsset(Activity a, String name) throws Exception {
        AssetManager am = a.getAssets();
        try (InputStream in = am.open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    /**
     * Appends the StatsBomb scenarios (generated from real match data — see
     * {@code docs/video-data-study/deepening-2-2026-12-03.md}) to the authored ones.
     * Best-effort and never throws: a missing or malformed file returns the authored
     * list unchanged. Scenarios already present (same id) are not duplicated.
     */
    static JSONArray withStatsBombScenarios(Activity a, JSONArray authored) {
        try {
            JSONArray extra = new JSONObject(readAsset(a, "decision_scenarios_statsbomb.json"))
                    .optJSONArray("scenarios");
            JSONArray merged = mergeScenarios(authored, extra);
            // Runtime generation: imported matches get scenarios too, not just the shipped sample.
            // The generator is pure and gated by the same minimum-n rules; best-effort, never throws.
            StatsBombStore sb = new StatsBombStore(new StoreKeyValue(new PitchCraftStore(a)));
            for (StatsBombStore.Match m : sb.all()) {
                if (m == null || m.events == null || m.events.isEmpty()) continue;
                String note = m.sample && m.totalEvents > m.events.size()
                        ? m.events.size() + " of " + m.totalEvents + " events" : "";
                List<StatsBombScenarios.Scenario> generated = StatsBombScenarios.scenarios(
                        m.events, m.homeTeam, m.awayTeam,
                        StatsBombStore.label(m), note);
                merged = mergeScenarios(merged,
                        StatsBombScenarios.toFileJson(generated, StatsBombStore.label(m))
                                .optJSONArray("scenarios"));
            }
            return merged;
        } catch (Exception ignored) {
            // Missing or broken StatsBomb file, or a bad merge: the authored scenarios stand
            // alone. The merge runs inside the try so this method never throws (J16, 4 Dec 2026).
            return authored;
        }
    }

    /** Pure merge: authored first, then the extra scenarios, by id, skipping empty ids. */
    static JSONArray mergeScenarios(JSONArray authored, JSONArray extra) {
        JSONArray out = new JSONArray();
        if (authored != null) {
            for (int i = 0; i < authored.length(); i++) {
                // A non-object authored element must be skipped, not stored: optJSONObject
                // returns null for it, and the dedup loop below would NPE on it (J16, 4 Dec 2026).
                JSONObject s = authored.optJSONObject(i);
                if (s == null) continue;
                out.put(s);
            }
        }
        if (extra != null) {
            for (int i = 0; i < extra.length(); i++) {
                JSONObject s = extra.optJSONObject(i);
                if (s == null) continue;
                String id = s.optString("id");
                if (id.isEmpty()) continue;
                boolean seen = false;
                for (int j = 0; j < out.length(); j++) {
                    JSONObject o = out.optJSONObject(j);
                    if (o != null && id.equals(o.optString("id"))) {
                        seen = true;
                        break;
                    }
                }
                if (!seen) out.put(s);
            }
        }
        return out;
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, CoachAsk coach) {
        render(a, body, kv, onBack, coach, null);
    }

    /** Additive overload: {@code onOpenFeedback} opens the Feedback debrief for this decision (may be null). */
    static void render(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, CoachAsk coach,
                       Runnable onOpenFeedback) {
        render(a, body, kv, onBack, coach, onOpenFeedback, null);
    }

    /** Job 4 merge: the redesign's Feedback link ({@code onOpenFeedback}) and main's Match Simulator entry
     * ({@code onOpenSimulator}); each may be null, which hides it. */
    static void render(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, CoachAsk coach,
                       Runnable onOpenFeedback, Runnable onOpenSimulator) {
        body.removeAllViews();
        try {
            JSONArray scenarios = new JSONObject(readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
            // Lane 6 deepening 2: the real StatsBomb scenarios load alongside the authored
            // ones, in the same queue. A missing or broken StatsBomb file never breaks the
            // trainer: the authored scenarios still load on their own.
            scenarios = withStatsBombScenarios(a, scenarios);
            if (scenarios == null || scenarios.length() == 0) {
                // Round 2: the empty state keeps the column's masthead, so a missing
                // scenario file still reads as this screen, not a blank page.
                header(a, body, "LEARN · YOU DECIDE", "You Decide", onBack);
                body.addView(TrequoUi.stateCard(a, "empty", "No decision situations yet",
                        "The bundled scenario file is empty. Decision practice returns when it ships with situations in it.",
                        "Back to Learn", onBack));
                return;
            }
            DecisionEngine engine = new DecisionEngine(scenarios, kv);
            DecisionTrainerScreen s = new DecisionTrainerScreen(a, body, engine, onBack, coach, kv, onOpenFeedback, onOpenSimulator);
            s.feedbackLoop = safeLoop(coach, kv);
            List<String> q = engine.queue(System.currentTimeMillis());
            String firstId = null;
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s0 = scenarios.optJSONObject(i);
                if (s0 != null) { firstId = s0.optString("id"); break; }
            }
            if (!q.isEmpty()) s.scenarioId = q.get(0);
            else if (firstId != null) s.scenarioId = firstId;
            else {
                body.addView(TrequoUi.stateCard(a, "empty", "No decision situations yet",
                        "The bundled scenario file has no usable situations in it.", "Back to Learn", onBack));
                return;
            }
            s.paint();
        } catch (Exception e) {
            // Round 2: the error state keeps the masthead (as the empty state does),
            // and a null/blank exception message never renders as the literal "null".
            header(a, body, "LEARN · YOU DECIDE", "You Decide", onBack);
            String detail = e.getMessage();
            if (detail == null || detail.trim().isEmpty()) detail = "The scenario file could not be read.";
            body.addView(TrequoUi.stateCard(a, "error", "Decision Trainer could not load its scenarios", detail, "Try again",
                    () -> render(a, body, kv, onBack, coach, onOpenFeedback, onOpenSimulator)));
        }
    }

    private void resetScenario(String id) {
        scenarioId = id; feedbackStep = false; optionId = null; cues.clear(); reasoning = "";
        certainty = 0; result = null; coachReply = "";
        transferCalibrationLine = "";
        loopResult = null; loopView = null; loopRetry = null; loopTask = null;
        openFolds.clear();
        seed = System.nanoTime(); // new order for a new situation; Try again keeps the order
    }

    /** Option and cue lists are authored strong-first and key-cues-first, so show them in a seeded random order.
     * F8: a non-object element (a string, a number, null) is skipped, never rendered — a malformed
     * element must not crash the choice. Package-private so the render test can pin the guard. */
    static List<JSONObject> shuffled(JSONArray arr, long seed) {
        List<JSONObject> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) out.add(o); // a non-object element is not an option or cue; skip it
        }
        Collections.shuffle(out, new Random(seed));
        return out;
    }

    private void paint() {
        body.removeAllViews();
        verdictAnchor = null;
        JSONObject sc = engine.get(scenarioId);
        if (sc == null) {
            body.addView(BroadcastUi.hero(a, "You decide", "The moment is missing.",
                    "This saved situation is no longer in the scenario list."));
            body.addView(BroadcastUi.spacer(a, 14));
            body.addView(button(a, "Back to Learn", true, onBack));
            return;
        }
        // R3 broadcast staging: the first viewport is the match moment, not administration.
        // Session, picker, weak-theme queue and simulator remain available below the decision.
        String theme = sc.optString("theme");
        // Worked examples (rung 1) are shown but never scored, so they are not in the denominator.
        int trainable = 0;
        for (int i = 0; i < engine.scenarios().length(); i++) {
            JSONObject s0 = engine.scenarios().optJSONObject(i);
            if (s0 != null && DecisionEngine.rungOfScenario(s0) != 1) trainable++;
        }
        if (trainable <= 0) trainable = engine.scenarios().length();
        String progress = engine.triedCount() + "/" + trainable + " tried";
        JSONObject match = sc.optJSONObject("match");
        String sourceChip = match != null ? "REAL MATCH" : "HYPOTHETICAL";
        // Keep an explicit way back at the top: the R3 hero replaced the editorial header that
        // carried it, so it must not sit below the hero where the reader has to scroll to leave.
        body.addView(button(a, "← Back", false, onBack));
        body.addView(BroadcastUi.spacer(a, 6));
        body.addView(BroadcastUi.hero(a,
                theme.isEmpty() ? "You decide" : theme,
                sc.optString("title"),
                feedbackStep ? "Your call is locked. Read the evidence." : "Read the board. Make the call.",
                sourceChip, progress, sessionLabel(System.currentTimeMillis())));
        body.addView(BroadcastUi.spacer(a, 14));
        LinearLayout panel = ChalkUi.pitchPanel(a);
        PitchView pitch = new PitchView(a, sc);
        if (feedbackStep && result != null) {
            JSONObject fb = result.optJSONObject("feedback");
            if (fb != null) pitch.setVerdict(fb.optString("verdictLabel"));
        }
        questionAnchor = panel;
        panel.addView(pitch, new LinearLayout.LayoutParams(-1, -2));
        body.addView(PremiumUi.pitchMount(a, panel, "THE MOMENT OF CHOICE"));
        body.addView(BroadcastUi.spacer(a, 8));
        LinearLayout legend = BroadcastUi.row(a);
        legend.addView(BroadcastUi.chip(a, "● YOUR TEAM"));
        TextView opp = BroadcastUi.chip(a, "● OPPONENT");
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, -2);
        op.leftMargin = PremiumUi.dp(a, 8);
        legend.addView(opp, op);
        TextView you = BroadcastUi.chip(a, "◎ YOU");
        LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-2, -2);
        yp.leftMargin = PremiumUi.dp(a, 8);
        legend.addView(you, yp);
        body.addView(legend);
        body.addView(BroadcastUi.spacer(a, 18));

        TextView question = text(a, sc.optString("question"), 28, TrequoTheme.TEXT, true);
        question.setTypeface(TrequoType.display(a));
        question.setIncludeFontPadding(false);
        question.setLineSpacing(PremiumUi.dp(a, 3), 1f);
        body.addView(question);
        // Rung disclosure from the learning lane: a worked example is shown, never scored.
        int rung = DecisionEngine.rungOfScenario(sc);
        if (!feedbackStep && rung == 1) {
            body.addView(BroadcastUi.spacer(a, 6));
            body.addView(text(a, "Worked example — reasoning shown, nothing is scored.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        } else if (!feedbackStep && rung == 3) {
            body.addView(BroadcastUi.spacer(a, 6));
            body.addView(text(a, "Cold — closer options, no cue is named for you.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        body.addView(BroadcastUi.spacer(a, 12));

        LinearLayout detail = new LinearLayout(a);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.addView(text(a, sc.optString("setup"), TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false));
        if (match != null) {
            detail.addView(BroadcastUi.spacer(a, 8));
            detail.addView(text(a, match.optString("home") + " v " + match.optString("away")
                    + " · " + match.optString("competition") + " · " + match.optString("score")
                    + " at " + match.optInt("minute") + "'. Outcome revealed only in feedback.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        body.addView(BroadcastUi.expandable(a, "Situation detail",
                match != null ? "Real match · outcome hidden until you commit" : "Hypothetical scenario",
                detail));
        body.addView(BroadcastUi.spacer(a, 16));

        if (!feedbackStep && DecisionEngine.rungOfScenario(sc) == 1) paintWorkedExample(sc);
        else if (!feedbackStep) paintChoose(sc); else paintFeedback(sc);
        body.addView(BroadcastUi.spacer(a, 22));
        paintHubExtras();
        paintMasterCase();
    }

    /** Decide hub utilities, staged below the moment so they never bury the decision. */
    private void paintHubExtras() {
        body.addView(BroadcastUi.label(a, "Decide hub", BroadcastUi.GOLD));
        body.addView(BroadcastUi.spacer(a, 8));
        if (onOpenSimulator != null) {
            LinearLayout sim = PhotoCard.create(a, R.drawable.photo_stadium_aerial, 150,
                    "MATCH SIMULATOR", "Live the consequences", TrequoWorld.HOME);
            LinearLayout simBody = PhotoCard.content(sim);
            simBody.addView(EditorialUi.body(a, "Build the team. Own the season.", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY));
            simBody.addView(button(a, "Open simulator", false, onOpenSimulator));
            body.addView(sim);
            body.addView(BroadcastUi.spacer(a, 12));
        }
        List<String> struggling = engine.struggles();
        if (!struggling.isEmpty()) {
            Map<String, List<String>> byTheme = new LinkedHashMap<>();
            for (String id : struggling) {
                JSONObject s = engine.get(id);
                if (s == null) continue;
                String theme = s.optString("theme");
                List<String> list = byTheme.get(theme);
                if (list == null) { list = new ArrayList<>(); byTheme.put(theme, list); }
                list.add(s.optString("title"));
            }
            LinearLayout detail = new LinearLayout(a);
            detail.setOrientation(LinearLayout.VERTICAL);
            for (Map.Entry<String, List<String>> e : byTheme.entrySet()) {
                detail.addView(text(a, e.getKey() + ": " + String.join("; ", e.getValue()),
                        TrequoTheme.TEXT_BODY, INK, false));
            }
            final String first = struggling.get(0);
            detail.addView(button(a, "Retry first weak situation", true,
                    () -> { resetScenario(first); paint(); scrollToTop(body); }));
            body.addView(BroadcastUi.expandable(a, "Work on",
                    struggling.size() + " weak situation" + (struggling.size() == 1 ? "" : "s"), detail));
            body.addView(BroadcastUi.spacer(a, 12));
        }
        String[] themes = new String[engine.scenarios().length()];
        int selected = 0;
        for (int i = 0; i < themes.length; i++) {
            JSONObject s = engine.scenarios().optJSONObject(i);
            if (s == null) { themes[i] = ""; continue; }
            themes[i] = s.optString("theme");
            if (s.optString("id").equals(scenarioId)) selected = i;
        }
        // Several scenarios share one theme ("Pressing" x4): number repeats so the chips can be told apart.
        Map<String, Integer> themeTotal = new HashMap<>();
        for (String t : themes) themeTotal.put(t, themeTotal.containsKey(t) ? themeTotal.get(t) + 1 : 1);
        Map<String, Integer> themeSeen = new HashMap<>();
        for (int i = 0; i < themes.length; i++) {
            if (themes[i].isEmpty() || themeTotal.get(themes[i]) < 2) continue;
            int n = themeSeen.containsKey(themes[i]) ? themeSeen.get(themes[i]) + 1 : 1;
            themeSeen.put(themes[i], n);
            themes[i] = themes[i] + " " + n;
        }
        body.addView(BroadcastUi.label(a, "All situations", TrequoTheme.TEXT_MUTED));
        body.addView(BroadcastUi.spacer(a, 6));
        chipRow(a, body, themes, selected, idx -> {
            JSONObject s = engine.scenarios().optJSONObject(idx);
            if (s == null) return;
            String id = s.optString("id");
            if (id.equals(scenarioId)) return;
            resetScenario(id);
            paint();
            scrollToTop(body);
        });
        body.addView(BroadcastUi.spacer(a, 12));
    }

    /**
     * Master case (P1 MasterCase): one real moment from a stored match, frozen before the
     * outcome. The learner calls what happens next, then sees the actual event, its locator
     * and a transfer task. The choice is kept per case; a case that does not parse (or fails
     * the shippable rules) is simply absent, never patched.
     */
    private void paintMasterCase() {
        MasterCase.Case c = null;
        try {
            List<MasterCase.Case> cases = MasterCase.load(readAsset(a, MasterCase.assetName()));
            if (!cases.isEmpty()) c = cases.get(0);
        } catch (Exception ignored) {
            return;
        }
        if (c == null) return;
        final MasterCase.Case shown = c;
        int chosen = MasterCase.choice(kv, c.id);
        LinearLayout card = ReviewUi.card(a, body, TrequoTheme.accent());
        card.addView(text(a, "Master case · " + c.title, TrequoTheme.TEXT_LABEL, INK, true));
        card.addView(text(a, c.prompt, TrequoTheme.TEXT_BODY, INK, false));
        if (chosen < 0) {
            for (int i = 0; i < c.options.size(); i++) {
                final int pick = i;
                card.addView(button(a, c.options.get(i), false, () -> {
                    MasterCase.setChoice(kv, shown.id, pick);
                    paint();
                }));
            }
        } else {
            boolean right = chosen == c.correctIndex;
            card.addView(text(a, right ? "You called it right." : "The moment went another way. Your call: "
                    + c.options.get(Math.min(chosen, c.options.size() - 1)),
                    TrequoTheme.TEXT_BODY, right ? TrequoTheme.SUCCESS : TrequoTheme.ERROR_TEXT, true));
            card.addView(text(a, "What happened: " + c.actualOutcome, TrequoTheme.TEXT_BODY, INK, false));
            card.addView(text(a, "Take it to your own match: " + c.transferTask,
                    TrequoTheme.TEXT_BODY, MUTED, false));
            if (!c.locator.isEmpty()) card.addView(text(a, c.locator, TrequoTheme.TEXT_CAPTION, MUTED, false));
            if (!c.sourceNote.isEmpty()) card.addView(text(a, c.sourceNote, TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }


    /** One chalk-ticked row: a hand-drawn box and the cue text. Tapping toggles the tick. */
    private LinearLayout chalkCueRow(JSONObject cue) {
        String id = cue.optString("id");
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 64));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 12), PremiumUi.dp(a, 14), PremiumUi.dp(a, 12));
        row.setBackground(TrequoUi.fill(a, cues.contains(id) ? TrequoTheme.SURFACE_RAISED : TrequoTheme.SURFACE,
                4, cues.contains(id) ? BroadcastUi.GOLD : TrequoTheme.BORDER, cues.contains(id) ? 2 : 1));
        final ChalkUi.ChalkMark mark = new ChalkUi.ChalkMark(a, ChalkUi.ChalkMark.BOX);
        mark.setMarked(cues.contains(id));
        row.addView(mark);
        TextView label = text(a, cue.optString("t"), 16, TrequoTheme.TEXT, cues.contains(id));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = PremiumUi.dp(a, 10);
        row.addView(label, lp);
        row.setContentDescription(cue.optString("t") + (cues.contains(id) ? ", ticked" : ", not ticked"));
        row.setOnClickListener(v -> {
            if (cues.contains(id)) cues.remove(id); else cues.add(id);
            mark.setMarked(cues.contains(id));
            row.setContentDescription(cue.optString("t") + (cues.contains(id) ? ", ticked" : ", not ticked"));
        });
        return row;
    }

    /** One option as a team-sheet line (T4): shirt number, move glyph, move name — an FM team sheet,
     * not a sentence list. The glyph comes from the option's own words ({@link CoachMarks#optionKindFor});
     * the tag is the move's name, with the first three words added only when two options in this
     * scenario share a move — otherwise two press options would be indistinguishable. The full option
     * text stays as the row's content description (screen readers) and reappears in full in the verdict
     * card ("What you chose"). The chosen option takes the gold mark — gold is the decision.
 *
 * Polish pass 4 Dec 2026 (UI audit, worker 4 — Decide): chrome only, no behaviour, store-key,
 * page-key, scoring or copy changes except the two duplicated lines removed (the "YOU DECIDE"
 * repeat in the kicker and the protocol line that restated the three step headings). Kicker
 * muted (gold is reserved for the primary action + the one key value), air added between the
 * stacked sections and cards, cue rows ruled like option rows, debrief entries spaced, nav
 * buttons given a gap, stats label spaced by margin instead of literal spaces, raw sizes
 * replaced by the type-scale tokens.
 *
 * Round 2, 4 Dec 2026 (UI audit, Decide follow-up — the push to 10/10): still chrome only.
 * Letterspaced kickers (theme + "THE VERDICT"), serif step headings sharing the title's voice,
 * the figure caption as serif italic ruled off from the question, the verdict's reason as a
 * serif italic standfirst, the last tight seams given air (choice/cost, nav/Feedback button,
 * reply/AI label, alternatives/limits, sources/judgment), and the empty/error states keep the
 * column masthead with a null-safe error detail. Shared PitchView and ReviewUi untouched. */
    private LinearLayout chalkOptionRow(JSONObject option, java.util.List<JSONObject> allOptions, int shirtNo) {
        String id = option.optString("id");
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(a, 92));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 14), PremiumUi.dp(a, 16), PremiumUi.dp(a, 14));
        boolean chosenRow = id.equals(optionId);
        row.setBackground(TrequoUi.fill(a, chosenRow ? TrequoTheme.SURFACE_RAISED : TrequoTheme.SURFACE,
                4, chosenRow ? BroadcastUi.GOLD : TrequoTheme.BORDER, chosenRow ? 2 : 1));
        row.setElevation(chosenRow ? PremiumUi.dp(a, 6) : PremiumUi.dp(a, 2));
        // The shirt number: the team's list position, a gold serif numeral — chrome only.
        TextView number = text(a, String.valueOf(shirtNo), TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT_MUTED, true);
        number.setTypeface(TrequoType.display(a));
        number.setGravity(Gravity.CENTER);
        number.setMinWidth(PremiumUi.dp(a, 28));
        row.addView(number);
        row.addView(new MoveMarkView(a, CoachMarks.optionKindFor(option.optString("t")),
                id.equals(optionId)));
        LinearLayout copy = new LinearLayout(a);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView label = text(a, optionTag(option, allOptions), 21,
                id.equals(optionId) ? BroadcastUi.GOLD : TrequoTheme.TEXT, true);
        label.setTypeface(TrequoType.display(a));
        label.setIncludeFontPadding(false);
        copy.addView(label);
        TextView full = text(a, option.optString("t"), 13, TrequoTheme.TEXT_SECONDARY, false);
        full.setLineSpacing(PremiumUi.dp(a, 3), 1f);
        copy.addView(full);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = PremiumUi.dp(a, 12);
        row.addView(copy, lp);
        if (chosenRow) row.addView(BroadcastUi.chip(a, "YOUR CALL"));
        row.setContentDescription(option.optString("t") + (id.equals(optionId) ? ", your call" : ""));
        row.setOnClickListener(v -> {
            optionId = id;
            paint();
        });
        return row;
    }

    /** The move's name; disambiguated with the first three words when the move repeats in this scenario. */
    static String optionTag(JSONObject option, java.util.List<JSONObject> allOptions) {
        CoachMarks.MoveKind kind = CoachMarks.optionKindFor(option.optString("t"));
        String name;
        switch (kind) {
            case PRESS: name = "Press"; break;
            case HOLD: name = "Hold"; break;
            case DROP: name = "Drop"; break;
            case SWITCH: name = "Switch"; break;
            case DELAY: name = "Delay"; break;
            default: name = "Option"; break;
        }
        if (allOptions != null) {
            int same = 0;
            for (JSONObject o : allOptions) {
                if (CoachMarks.optionKindFor(o.optString("t")) == kind) same++;
            }
            if (same > 1) {
                String[] words = option.optString("t").trim().split("\\s+");
                StringBuilder first = new StringBuilder();
                for (int i = 0; i < Math.min(3, words.length); i++) {
                    if (i > 0) first.append(' ');
                    first.append(words[i]);
                }
                return name + " — " + first;
            }
        }
        return name;
    }

    /**
     * The session label: the session is the day's unit, keyed by date. A decision, a note and a
     * debrief all carry it, so every feedback screen knows the session it belongs to (owner:
     * daily sessions, 3 Dec 2026). The key is "session:yyyy-MM-dd" — see CONTRACT.md.
     */
    static String sessionLabel(long now) {
        return "Session · " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                .format(new java.util.Date(now));
    }

    static String sessionKey(long now) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
        return "session:" + f.format(new java.util.Date(now));
    }

    /** The verdict mark, drawn in chalk. See {@link CoachMarks#drawVerdictMark}. */
    private static final class VerdictMarkView extends View {
        private final CoachMarks.VerdictMark mark;
        private final Paint gold = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint chalk = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);

        VerdictMarkView(Activity a, CoachMarks.VerdictMark mark) {
            super(a);
            this.mark = mark;
            // Decorative: the verdict headline beside it carries the words.
            TrequoA11y.decorative(this);
            gold.setStyle(Paint.Style.FILL);
            gold.setColor(TrequoTheme.accent());
            chalk.setStyle(Paint.Style.STROKE);
            chalk.setColor(TrequoTheme.TEXT);
            chalk.setStrokeWidth(Math.max(2f, a.getResources().getDisplayMetrics().density * 1.5f));
            chalk.setStrokeCap(Paint.Cap.ROUND);
            empty.setStyle(Paint.Style.STROKE);
            empty.setColor(TrequoTheme.BORDER);
            empty.setStrokeWidth(Math.max(1f, a.getResources().getDisplayMetrics().density));
        }

        @Override protected void onMeasure(int w, int h) {
            int size = Math.round(28 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(size, size);
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float r = Math.min(getWidth(), getHeight()) * 0.38f;
            CoachMarks.drawVerdictMark(cv, getWidth() / 2f, getHeight() / 2f, r, mark, gold, chalk, empty);
        }
    }

    /** The move glyph, drawn in chalk; gold when this is the learner's call. */
    private static final class MoveMarkView extends View {
        private final CoachMarks.MoveKind kind;
        private final boolean chosen;
        private final Paint chalk = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gold = new Paint(Paint.ANTI_ALIAS_FLAG);

        MoveMarkView(Activity a, CoachMarks.MoveKind kind, boolean chosen) {
            super(a);
            this.kind = kind;
            this.chosen = chosen;
            // Decorative: the option row's description carries the text
            // and the ", your call" chosen state.
            TrequoA11y.decorative(this);
            chalk.setStyle(Paint.Style.STROKE);
            chalk.setColor(chosen ? TrequoTheme.accent() : TrequoTheme.TEXT);
            chalk.setStrokeWidth(Math.max(2f, a.getResources().getDisplayMetrics().density * 1.5f));
            chalk.setStrokeCap(Paint.Cap.ROUND);
            gold.setStyle(Paint.Style.STROKE);
            gold.setColor(TrequoTheme.accent());
            gold.setStrokeWidth(Math.max(2f, a.getResources().getDisplayMetrics().density * 1.5f));
            gold.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onMeasure(int w, int h) {
            int size = Math.round(32 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(size, size);
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float r = Math.min(getWidth(), getHeight()) * 0.36f;
            CoachMarks.drawMoveMark(cv, getWidth() / 2f, getHeight() / 2f, r, kind, chalk, gold);
            if (chosen) {
                cv.drawCircle(getWidth() / 2f, getHeight() / 2f, r + 4 * getResources().getDisplayMetrics().density, gold);
            }
        }
    }

    /**
     * Rung 1, the worked example (stage 1 GUIDED): the cue walk and the modelled
     * reasoning are shown in full. Nothing here calls record() — reading the example
     * only unlocks the guided rung, so it never becomes first-attempt evidence.
     */
    private void paintWorkedExample(JSONObject sc) {
        JSONObject worked = sc.optJSONObject("workedExample");
        LinearLayout card = compactCard(a, body, 0);
        card.addView(serifHeading("Worked example — read the reasoning"));
        if (worked != null) {
            JSONArray walk = worked.optJSONArray("cueWalk");
            for (int i = 0; walk != null && i < walk.length(); i++) {
                card.addView(text(a, walk.optString(i), TrequoTheme.TEXT_BODY, INK, false));
            }
            String chosen = "";
            JSONArray options = sc.optJSONArray("options");
            for (int i = 0; options != null && i < options.length(); i++) {
                JSONObject o = options.optJSONObject(i);
                if (o != null && worked.optString("optionId").equals(o.optString("id"))) chosen = o.optString("t");
            }
            if (!chosen.isEmpty()) {
                card.addView(text(a, "The decision: " + chosen, TrequoTheme.TEXT_BODY, INK, true));
            }
            card.addView(text(a, "\u201c" + worked.optString("reasoning") + "\u201d",
                    TrequoTheme.TEXT_BODY, INK, false));
            String fade = worked.optString("fadeNote");
            if (!fade.isEmpty()) card.addView(text(a, fade, TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        card.addView(text(a, "Authored, not validated — this verdict is the build's coaching judgment, not expert grading. Reading this example is not scored and does not count as an attempt.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        final JSONObject next = engine.nextInFamily(scenarioId);
        if (next != null) {
            final String nextId = next.optString("id");
            card.addView(button(a, "Now try it guided", true, () -> {
                engine.markWorkedExampleSeen(scenarioId);
                resetScenario(nextId);
                paint();
                scrollToTop(body);
            }));
        } else {
            card.addView(button(a, "Continue", true, () -> {
                engine.markWorkedExampleSeen(scenarioId);
                paint();
                scrollToTop(body);
            }));
        }
    }

    private void paintChoose(JSONObject sc) {
        LinearLayout c1 = compactCard(a, body, 0);
        c1.addView(PremiumUi.sectionHead(a, "01", "Read"));
        int rung = DecisionEngine.rungOfScenario(sc);
        c1.addView(text(a, rung == 3
                        ? "Cold rung: tick only what changes the call. None is named for you."
                        : rung == 2
                        ? "Guided rung: tick only what changes the call. Some do not."
                        : "Tick only what changes the call.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        java.util.List<JSONObject> cueList = shuffled(sc.optJSONArray("cues"), seed);
        for (int i = 0; i < cueList.size(); i++) {
            if (i > 0) c1.addView(AnalyseHubArt.rule(a));
            c1.addView(chalkCueRow(cueList.get(i)));
        }
        LinearLayout c2 = compactCard(a, body, 0);
        c2.addView(PremiumUi.sectionHead(a, "02", "Make the call"));
        c2.addView(text(a, "One move. No reveal until you commit.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        body.addView(spacer(a, 8));
        java.util.List<JSONObject> options = shuffled(sc.optJSONArray("options"), seed + 1);
        for (int i = 0; i < options.size(); i++) {
            if (i > 0) c2.addView(AnalyseHubArt.rule(a));
            c2.addView(chalkOptionRow(options.get(i), options, i + 1));
        }
        body.addView(spacer(a, 8));
        LinearLayout c3 = compactCard(a, body, 0);
        c3.addView(PremiumUi.sectionHead(a, "03", "Why?"));
        EditText why = edit(a, "Your reasoning, including what could go wrong…", reasoning, 2);
        c3.addView(why);
        LinearLayout cq = compactCard(a, body, 0);
        cq.addView(BroadcastUi.label(a, "Confidence", BroadcastUi.GOLD));
        cq.addView(serifHeading("How sure are you?"));
        cq.addView(text(a, "One tap. Calibration is measured later.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        LinearLayout sure = new LinearLayout(a);
        sure.setOrientation(LinearLayout.HORIZONTAL);
        for (int level = ConfidenceCalibration.GUESSING; level <= ConfidenceCalibration.CERTAIN; level++) {
            final int pick = level;
            boolean on = certainty == pick;
            TextView b = button(a, (on ? "\u25cf " : "") + ConfidenceCalibration.label(pick, AppLanguage.german(a)), false, () -> {
                reasoning = why.getText().toString();
                certainty = on ? 0 : pick;
                paint();
                // Lane 10: locking a prediction is an outcome moment. Announce on the
                // body (the button itself was repainted away) with haptic punctuation.
                if (certainty > 0) {
                    TrequoA11y.punctuate(body, TrequoA11y.Moment.PREDICTION_LOCKED,
                            "Prediction locked: " + ConfidenceCalibration.label(certainty, AppLanguage.german(a)) + ".");
                } else {
                    TrequoA11y.announce(body, "Prediction cleared.");
                }
            });
            b.setContentDescription("Certainty: " + ConfidenceCalibration.label(pick, AppLanguage.german(a))
                    + (on ? ", selected" : ""));
            BroadcastUi.safeLabel(b);
            b.setMinimumHeight(PremiumUi.dp(a, 56));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(TrequoTheme.space(a, 1), 0, TrequoTheme.space(a, 1), 0);
            sure.addView(b, lp);
        }
        cq.addView(sure);
        c3.addView(button(a, "Lock it in → verdict", true, () -> {
            reasoning = why.getText().toString();
            if (optionId == null) { PremiumUi.toast(a, "Pick what you would do."); return; }
            try {
                long now = System.currentTimeMillis();
                // Scored once: a single record() call persists exactly one attempt with one verdict.
                result = engine.record(scenarioId, optionId, cues, reasoning, now, certainty);
                if (certainty > 0) {
                    // A lost calibration entry never blocks the feedback it was tapped for.
                    boolean correct = "strong".equals(result.optString("verdict")) || "defensible".equals(result.optString("verdict"));
                    ConfidenceCalibration.record(kv, scenarioId, sc.optString("theme"), certainty, correct,
                            result.optBoolean("first", true), now);
                }
                // Audit Area 3 (12 Dec 2026): feed the difficulty ladder from the attempt just
                // recorded. advance() itself enforces one level change per session and the
                // learner's pin; a failure here never blocks the feedback.
                try {
                    adaptiveLine = AdaptiveDifficulty.advanceFromStore(kv, now).optString("line", "");
                } catch (Exception ignored) {
                    adaptiveLine = "";
                }
                settleTransferPrediction(result);
                runFeedbackLoop(sc);
                feedbackStep = true;
                paint();
                if (verdictAnchor != null) scrollToView(a, body, verdictAnchor);
            } catch (IllegalArgumentException e) {
                ActivityStage.banner(a, e.getMessage());
            }
        }));
    }

    /** Calibration (P0-7): resolve the prediction made before a transfer test with
        the rubric score that attempt actually earned. No prediction, no line. */
    private void settleTransferPrediction(JSONObject result) {
        transferCalibrationLine = "";
        if (result == null) return;
        JSONObject attempt = result.optJSONObject("attempt");
        if (attempt == null || !attempt.has("reasoningScore")) return;
        int score = attempt.optInt("reasoningScore", 0);
        Calibration.Store cal = new Calibration.Store(kv);
        Calibration.Entry settled = cal.settle(Calibration.KIND_TRANSFER, scenarioId,
                Calibration.percent(score, 4));
        transferCalibrationLine = Calibration.report(settled);
    }

    /** Feedback-loop hook (Lane D): runs right after the answer is recorded, before the feedback paints. The challenge is async; stage 1 (pitch + rubric visuals) is already stored when paintFeedback runs, stage 2 re-renders the loop card in place. No falsification field exists on this screen, so that rubric axis scores the reasoning as written. */
    private void runFeedbackLoop(JSONObject sc) {
        if (feedbackLoop == null) return;
        loopRetry = () -> runFeedbackLoop(sc);
        loopTask = null;
        String optionText = "";
        JSONArray options = sc.optJSONArray("options");
        for (int i = 0; options != null && i < options.length(); i++) {
            JSONObject o = options.optJSONObject(i);
            if (o == null) continue; // a non-object element is not an option; skip it
            if (optionId != null && optionId.equals(o.optString("id"))) optionText = o.optString("t");
        }
        feedbackLoop.run("decision:" + scenarioId, "decision", optionText, reasoning, "",
                sc.optString("theme"), engine.coachSummary(scenarioId), new FeedbackLoop.Listener() {
                    @Override public void onDataAndRubric(FeedbackLoop.Result r) { loopResult = r; showLoopResult(); }
                    @Override public void onChallenge(FeedbackLoop.Result r) {
                        loopResult = r;
                        // Lane 6 deepening 2: the feedback ends with a concrete practice task,
                        // recorded so the next session picks it up. Deepening 4: the task is
                        // steered at the tracked weakest axis when it has been weakest twice
                        // running, instead of repeating the single-run job. Deepening 5: the
                        // track's own history is read first ("decision" is this surface's
                        // track), falling back to the global picture.
                        PracticeTask task = PracticeTask.fromLoopResult(r,
                                WeakestAxisTracker.readSteering(kv, "decision"));
                        loopTask = task;
                        if (task != null) {
                            try { new PracticeTaskStore(kv).add(task); }
                            catch (Exception ignored) {
                                // A store failure loses the task, never the feedback.
                            }
                        }
                        showLoopResult();
                    }
                });
    }

    private void showLoopResult() {
        a.runOnUiThread(() -> {
            if (loopView != null && loopView.isAttached() && loopResult != null) loopView.show(loopResult, loopRetry, loopTask);
        });
    }

    /** Follow-up (K9 follow-up): a non-object element renders as an empty line and a null
     * array as "", never a crash. Package-private so the test can pin the guard, as
     * {@link #shuffled(JSONArray, long)} does. Currently no in-file caller (dead as read);
     * fixed because the site was listed, not because it is reachable today. */
    static String list(JSONArray arr, String field) {
        if (arr == null) return "";
        StringBuilder b = new StringBuilder();
        if (arr == null) return "";
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            b.append(i > 0 ? "\n" : "").append(o == null ? "" : o.optString(field));
        }
        return b.toString();
    }

    /** A step heading in the serif display face, so the three steps share the
     * screen's headline voice (title, question) instead of the sans body voice.
     * Round 2: the last hierarchy gap on Choose — the steps read as chapters
     * of the same feature, not as form labels. */
    private TextView serifHeading(String s) {
        TextView tv = TrequoA11y.heading(text(a, s, TrequoTheme.TEXT_HEADING, NAVY, true));
        tv.setTypeface(TrequoType.display(a));
        return tv;
    }

    /** Adds a debrief entry to a card with air above it, so entries read as separate items
     * instead of one run-on block (the "What you read", prompts, alternatives and sources lists). */
    private void addEntry(LinearLayout parent, TextView tv) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        parent.addView(tv, lp);
    }

    private void paintFeedback(JSONObject sc) {
        JSONObject fb = result.optJSONObject("feedback"), attempt = result.optJSONObject("attempt");
        // Follow-up (K9 follow-up): a result without feedback/attempt (record() always
        // builds both, so this is defence-in-depth for a hand-edited stored result)
        // renders an empty debrief instead of crashing. The cue arrays are coalesced
        // with it: an empty fb would otherwise NPE at noticed.length() below.
        if (fb == null) fb = new JSONObject();
        if (attempt == null) attempt = new JSONObject();
        String verdict = fb.optString("verdict");
        // The stored cue arrays, read once here: the verdict strip below and "What you read" share them.
        JSONArray noticed = fb.optJSONArray("noticed"), missed = fb.optJSONArray("missed"), dist = fb.optJSONArray("distractors");
        if (noticed == null) noticed = new JSONArray();
        if (missed == null) missed = new JSONArray();
        if (dist == null) dist = new JSONArray();
        int accent = "strong".equals(verdict) ? GREEN : "defensible".equals(verdict) ? ORANGE : RED;
        // The verdict as a magazine headline: big serif, the verdict word first.
        LinearLayout v = compactCard(a, body, accent);
        verdictAnchor = v;
        TextView verdictKicker = text(a, "THE VERDICT", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        verdictKicker.setLetterSpacing(0.14f);
        v.addView(verdictKicker);
        LinearLayout headlineRow = new LinearLayout(a);
        headlineRow.setOrientation(LinearLayout.HORIZONTAL);
        headlineRow.setGravity(Gravity.CENTER_VERTICAL);
        headlineRow.addView(new VerdictMarkView(a, CoachMarks.verdictMarkFor(verdict)));
        TextView headline = TrequoA11y.heading(text(a, fb.optString("verdictLabel") + ".", TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        headline.setTypeface(TrequoType.display(a));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f);
        hp.leftMargin = PremiumUi.dp(a, 10);
        headlineRow.addView(headline, hp);
        v.addView(headlineRow);
        // Round 2 (signature touch — Verdict): the verdict's reason as a serif
        // italic standfirst — the editor's voice, distinct from the evidence
        // lists below it.
        TextView why = text(a, fb.optString("why"), TrequoTheme.TEXT_BODY, INK, false);
        why.setTypeface(TrequoType.display(a), android.graphics.Typeface.ITALIC);
        v.addView(why);
        // FM decision outcome (T4): the verdict as a match-report ratings box. The gold numerals are
        // real counts from the stored feedback — key cues spotted of key cues, and distractors picked —
        // never a computed grade: the engine gives no numeric grade (DecisionEngine.review).
        LinearLayout stats = new LinearLayout(a);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(-1, -2);
        statsLp.topMargin = TrequoTheme.space(a, 3);
        stats.setLayoutParams(statsLp);
        TextView cuesNumeral = text(a, noticed.length() + " / " + (noticed.length() + missed.length()),
                TrequoTheme.TEXT_TITLE, TrequoTheme.accent(), true);
        cuesNumeral.setTypeface(TrequoType.display(a));
        stats.addView(cuesNumeral);
        TextView cuesLabel = text(a, "KEY CUES SPOTTED  ·  " + dist.length() + " DISTRACTOR"
                + (dist.length() == 1 ? "" : "S") + " PICKED", TrequoTheme.TEXT_LABEL, MUTED, true);
        LinearLayout.LayoutParams cuesLabelLp = new LinearLayout.LayoutParams(-2, -2);
        cuesLabelLp.leftMargin = PremiumUi.dp(a, 10);
        stats.addView(cuesLabel, cuesLabelLp);
        TrequoA11y.group(stats, "Key cues spotted: " + noticed.length() + " of "
                + (noticed.length() + missed.length()) + ". Distractors picked: " + dist.length() + ".");
        v.addView(stats);
        v.addView(BroadcastUi.spacer(a, 14));
        v.addView(PremiumUi.scoreBug(a, "CUES", noticed.length() + "/" + (noticed.length() + missed.length()),
                "DISTRACTORS " + dist.length(), "AUTHORED · NOT VALIDATED"));
        v.addView(BroadcastUi.spacer(a, 14));
        v.addView(BroadcastUi.metricBar(a, "Cue reading", noticed.length(),
                Math.max(1, noticed.length() + missed.length()),
                noticed.length() + "/" + (noticed.length() + missed.length()), accent));
        v.addView(BroadcastUi.spacer(a, 10));
        v.addView(BroadcastUi.metricBar(a, "Distractors avoided",
                Math.max(0, 3 - dist.length()), 3,
                String.valueOf(dist.length()) + " picked", BroadcastUi.GOLD));
        v.addView(BroadcastUi.spacer(a, 8));
        v.addView(BroadcastUi.chip(a, "AUTHORED · NOT VALIDATED"));
        LinearLayout verdictDetail = new LinearLayout(a);
        verdictDetail.setOrientation(LinearLayout.VERTICAL);
        // The choice in full words (options are icons at choice time; the justification is words).
        String chosenText = "";
        JSONArray options = sc.optJSONArray("options");
        for (int i = 0; options != null && i < options.length(); i++) {
            // K9: a non-object option is skipped, as the F8 picker/shuffle does.
            JSONObject opt = options.optJSONObject(i);
            if (opt == null) continue;
            if (optionId != null && optionId.equals(opt.optString("id"))) {
                chosenText = opt.optString("t");
                break;
            }
        }
        if (!chosenText.isEmpty()) {
            verdictDetail.addView(spacer(a, 8));
            verdictDetail.addView(text(a, "What you chose: " + chosenText, TrequoTheme.TEXT_BODY, INK, false));
        }
        // Round 2: the cost line is its own beat, not a continuation of the choice.
        verdictDetail.addView(spacer(a, 4));
        verdictDetail.addView(text(a, "Cost: " + fb.optString("cost"), TrequoTheme.TEXT_BODY, MUTED, false));
        // Rubric v2 (item 3): the card quotes the learner's own words next to the verdict,
        // with the deterministic reasoning strength — a false negative is visible and disputable.
        verdictDetail.addView(text(a, DecisionEngine.reasoningSummary(fb.optJSONObject("reasoningChecks")), TrequoTheme.TEXT_BODY, INK, false));
        String ownWords = attempt.optString("reasoning");
        if (!ownWords.isEmpty()) verdictDetail.addView(text(a, "Your reasoning: \u201c" + ownWords + "\u201d", TrequoTheme.TEXT_BODY, MUTED, false));
        verdictDetail.addView(text(a, "Authored, not validated — this verdict is the build's coaching judgment, not expert grading.",
                TrequoTheme.TEXT_LABEL, MUTED, false));
        JSONObject outcome = fb.optJSONObject("actualOutcome");
        if (outcome != null) {
            verdictDetail.addView(text(a, "What happened next: " + outcome.optString("text") + " " + outcome.optString("nextEvent"),
                    TrequoTheme.TEXT_BODY, INK, false));
        }
        verdictDetail.addView(spacer(a, 8));
        verdictDetail.addView(text(a, "Scored once — this decision was scored when it was taken, and is not re-scored.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        int box = attempt.optInt("box");
        // A stored box index from an older or hand-edited payload must never index past the table.
        if (box >= DecisionEngine.BOX_DAYS.length) box = DecisionEngine.BOX_DAYS.length - 1;
        verdictDetail.addView(text(a, box > 0 ? "Revisit scheduled in " + DecisionEngine.BOX_DAYS[box] + " day(s)."
                : "This one comes back first in your queue, because the fit, the cue reading or the reasoning was not strong.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Calibration read-back (P2): only the learner's own taps, never a predicted score.
        String calibration = ConfidenceCalibration.summaryLine(kv, AppLanguage.german(a));
        if (!calibration.isEmpty()) verdictDetail.addView(text(a, calibration, TrequoTheme.TEXT_CAPTION, MUTED, false));
        // The difficulty ladder's own readout: level, why it moved or held, what moves it next.
        if (!adaptiveLine.isEmpty()) verdictDetail.addView(text(a, adaptiveLine, TrequoTheme.TEXT_CAPTION, MUTED, false));
        // I-2: say whether this was a first try (the skill) or a repeat (the practice).
        verdictDetail.addView(text(a, attempt.optBoolean("first", false) ? "First try — before feedback."
                : "Repeat — after feedback. Repeats build practice, not the first-try record.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        // I-1: under every non-strong verdict, one concrete next step — never just "try again".
        boolean nonStrong = !"strong".equals(verdict) || "thin".equals(fb.optString("cueReading"));
        if (nonStrong) {
            DiagnosisLoop.NextPractice np = DiagnosisLoop.nextPracticeFor(sc);
            verdictDetail.addView(text(a, np != null ? "Practise this next: " + np.label + "."
                    : "Practise this next: no practice target is linked to this situation yet — revisit it when it is due.",
                    TrequoTheme.TEXT_BODY, NAVY, true));
        }
        // Lane 10: the reveal is spoken, not only shown — verdict, cue count and what
        // happened next, with outcome punctuation on the verdict card. Posted so the
        // card is attached when TalkBack receives it; reduced motion keeps the speech.
        final String spokenVerdict = "Verdict: " + fb.optString("verdictLabel") + ". Key cues spotted: "
                + noticed.length() + " of " + (noticed.length() + missed.length()) + "."
                + (outcome == null ? "" : " What happened next: " + outcome.optString("text")
                        + " " + outcome.optString("nextEvent"));
        v.post(() -> TrequoA11y.punctuate(v, TrequoA11y.Moment.REVEAL, spokenVerdict));
        v.addView(BroadcastUi.spacer(a, 12));
        v.addView(BroadcastUi.expandable(a, "Evidence & reasoning",
                "Your call · cost · schedule · calibration", verdictDetail));
        v.addView(BroadcastUi.spacer(a, 12));
        // next steps sit directly under the verdict, so they never need a scroll to the bottom
        LinearLayout nav = new LinearLayout(a);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tryLp = new LinearLayout.LayoutParams(0, -2, 1);
        tryLp.rightMargin = PremiumUi.dp(a, 4);
        nav.addView(button(a, "Try again", false, () -> { feedbackStep = false; coachReply = ""; loopResult = null; loopView = null; loopTask = null; openFolds.clear(); paint(); scrollToView(a, body, questionAnchor); }), tryLp);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, -2, 1);
        nextLp.leftMargin = PremiumUi.dp(a, 4);
        nav.addView(button(a, "Next situation", true, () -> {
            String next = scenarioId;
            for (String id : engine.queue(System.currentTimeMillis())) {
                if (!id.equals(scenarioId)) { next = id; break; }
            }
            if (next.equals(scenarioId)) {
                // queue hides situations that are not due yet; never leave the learner on the same one
                JSONArray all = engine.scenarios();
                for (int i = 0; i < all.length(); i++) {
                    JSONObject cur = all.optJSONObject(i);
                    if (cur == null || !cur.optString("id").equals(scenarioId)) continue;
                    // Next object scenario after this one, wrapping; a non-object element is skipped.
                    for (int k = 1; k <= all.length(); k++) {
                        JSONObject nx = all.optJSONObject((i + k) % all.length());
                        if (nx != null) { next = nx.optString("id"); break; }
                    }
                    break;
                }
            }
            resetScenario(next);
            paint();
            scrollToTop(body);
        }), nextLp);
        v.addView(nav);
        if (onOpenFeedback != null) {
            // Round 2: air above the third button, so the nav pair reads as one row.
            v.addView(spacer(a, 8));
            v.addView(button(a, "See this in Feedback", false, onOpenFeedback));
        }

        body.addView(spacer(a, 8));
        // Feedback loop answer-back: pitch + rubric visuals, challenge docked by anchor.
        loopView = FeedbackLoopView.attach(a, body);
        if (loopResult != null) loopView.show(loopResult, loopRetry, loopTask);

        // "Practise this next" (scoring lane, #7): under a non-strong verdict, the scenario's own
        // nextPractice pointer names the exact work — a lesson, a drill, or a Game Model stress test.
        // A Game Model target opens Game Model; lesson/drill targets have no navigation hook on this
        // screen yet, so the label names the work and the trainer queue holds the retry (see record).
        if (!"strong".equals(verdict)) {
            JSONObject np = sc.optJSONObject("nextPractice");
            if (np != null && !np.optString("label").isEmpty()) {
                LinearLayout nx = compactCard(a, body, 0);
                nx.addView(text(a, "Practise this next", TrequoTheme.TEXT_HEADING, NAVY, true));
                nx.addView(text(a, np.optString("label"), TrequoTheme.TEXT_BODY, INK, false));
                if ("gamelab".equals(np.optString("type")) && a instanceof MainActivity) {
                    nx.addView(button(a, "Open Game Model", false, () -> ((MainActivity) a).showPage("gamelab")));
                }
            }
        }

        // Unseen-scenario transfer (scoring lane, #20): a strong FIRST attempt earns the transfer
        // test immediately — same principle, a situation never tried. The button is the assignment.
        // Rubric v2 gate: the attempt must also have non-thin reasoning (>= 2 of 4 checks) — a
        // right pick with thin reasoning has not shown the strength the transfer test rewards.
        if (attempt != null && attempt.optBoolean("first") && "strong".equals(verdict)
                && attempt.optInt("reasoningScore", 0) >= 2) {
            TransferProtocol.ensureLoaded(a);
            JSONObject transfer = engine.transferCheck(scenarioId, new TransferProtocol(kv));
            if (transfer != null) {
                LinearLayout t = compactCard(a, body, 0);
                t.addView(text(a, "Prove it transfers", TrequoTheme.TEXT_HEADING, NAVY, true));
                final String transferId = transfer.optString("id");
                t.addView(text(a, "First attempt, strong verdict. Same principle, unseen situation: " + transfer.optString("title") + ".", TrequoTheme.TEXT_BODY, INK, false));
                if ("transfer-bank".equals(transfer.optString("source"))) {
                    // No authored scenario shares this principle: the transfer bank names the
                    // unseen item and its instruction. Lane E (12 Dec 2026): bank items are
                    // now answerable on the Prove-it screen, which calls
                    // TransferProtocol.record - the card opens that route instead of only
                    // stating the work.
                    t.addView(text(a, transfer.optString("instruction"), TrequoTheme.TEXT_BODY, EditorialUi.CREAM_MUTED, false));
                    if (a instanceof MainActivity) {
                        t.addView(button(a, "Answer it on Prove it", true,
                                () -> ((MainActivity) a).showPage("proveit")));
                    }
                } else {
                    // Calibration (P0-7): predict the result before the transfer test, so the
                    // attempt can be read against the expectation. Optional: the plain button
                    // starts the test without a prediction.
                    t.addView(text(a, "Before you open it: how much of the reasoning rubric will you hit?",
                            TrequoTheme.TEXT_CAPTION, EditorialUi.CREAM_MUTED, false));
                    LinearLayout predict = new LinearLayout(a);
                    predict.setOrientation(LinearLayout.HORIZONTAL);
                    for (final int step : Calibration.SCALE) {
                        predict.addView(button(a, step + " %", false, () -> {
                            new Calibration.Store(kv).predict(Calibration.KIND_TRANSFER, transferId, step,
                                    DailySessionStore.dateString(System.currentTimeMillis()));
                            resetScenario(transferId);
                            paint();
                            scrollToTop(body);
                            TrequoA11y.punctuate(body, TrequoA11y.Moment.PREDICTION_LOCKED,
                                    "Prediction locked: " + step + " percent of the reasoning rubric.");
                        }), new LinearLayout.LayoutParams(0, -2, 1));
                    }
                    t.addView(predict);
                    t.addView(button(a, "Try the transfer situation", true, () -> { resetScenario(transferId); paint(); scrollToTop(body); }));
                }
            }
        }

        LinearLayout read = compactCard(a, body, 0);
        if (!transferCalibrationLine.isEmpty()) {
            read.addView(text(a, "PREDICTED VS ACTUAL", TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true));
            read.addView(text(a, transferCalibrationLine, TrequoTheme.TEXT_BODY, INK, false));
        }
        read.addView(text(a, "What you read (" + fb.optString("cueReading") + ")", TrequoTheme.TEXT_HEADING, NAVY, true));
        // noticed / missed / dist are the cue arrays read (and null-coalesced) once at the top of
        // this method; re-declaring them here broke compilation at 7dead3ab (CI run 47401574897).
        // Feedback arrays are built by DecisionEngine, but a non-object element must
        // never crash the feedback view; skip it the same way the engine skips one.
        for (int i = 0; noticed != null && i < noticed.length(); i++) { JSONObject n = noticed.optJSONObject(i); if (n != null) read.addView(text(a, "✓ " + n.optString("t") + "\n" + n.optString("why"), TrequoTheme.TEXT_BODY, INK, false)); }
        for (int i = 0; missed != null && i < missed.length(); i++) { JSONObject m = missed.optJSONObject(i); if (m != null) read.addView(text(a, "✕ Missed: " + m.optString("t") + "\n" + m.optString("why"), TrequoTheme.TEXT_BODY, ORANGE, false)); }
        for (int i = 0; dist != null && i < dist.length(); i++) { JSONObject d = dist.optJSONObject(i); if (d != null) read.addView(text(a, "• Not relevant: " + d.optString("t"), TrequoTheme.TEXT_BODY, ORANGE, false)); }

        JSONArray prompts = fb.optJSONArray("prompts");
        if (prompts != null && prompts.length() > 0) {
            LinearLayout t = compactCard(a, body, 0);
            t.addView(text(a, "Think again", TrequoTheme.TEXT_HEADING, NAVY, true));
            for (int i = 0; i < prompts.length(); i++) addEntry(t, text(a, "• " + prompts.optString(i), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        }

        // The editor's challenge sits directly under the verdict's evidence, before the folds.
        body.addView(spacer(a, 8));
        LinearLayout ask = fold(a, body, openFolds, "ask", "Coach K challenges you", "One hard question. No hiding.", !coachReply.isEmpty(), 0);
        LinearLayout replyBox = new LinearLayout(a);
        replyBox.setOrientation(LinearLayout.VERTICAL);
        if (!coachReply.isEmpty()) {
            TextView passage = new TextView(a);
            passage.setText(coachReply);
            passage.setTextSize(TrequoTheme.TEXT_BODY + 1);
            passage.setTextColor(TrequoTheme.TEXT);
            passage.setTypeface(TrequoType.body(a));
            passage.setLineSpacing(0, 1.3f);
            replyBox.addView(passage);
            // Round 2: the AI label is a footnote, not a continuation of the reply.
            replyBox.addView(spacer(a, 4));
            replyBox.addView(text(a, CoachSafeguards.AI_LABEL, TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        final String askedFor = scenarioId;
        ask.addView(button(a, "Challenge my call", true, () -> {
            // question captured at tap time; a late reply for another scenario is dropped instead of stored
            String question = engine.coachSummary(askedFor);
            ReviewUi.askCoach(a, coach, !kv.get("coach.endpoint", "").isEmpty(), replyBox, question,
                    () -> replyBox.isAttachedToWindow() && askedFor.equals(scenarioId), coachReply,
                    r -> { if (askedFor.equals(scenarioId)) { coachReply = r; engine.storeCoachReply(askedFor, r); } });
        }));
        ask.addView(replyBox);

        // secondary detail is folded; every fold header stays visible and 48dp tappable
        JSONArray others = fb.optJSONArray("alternatives");
        LinearLayout alts = fold(a, body, openFolds, "alts", "The other options (" + (others == null ? 0 : others.length()) + ")", "Trade-offs of what you did not pick", false, 0);
        for (int i = 0; others != null && i < others.length(); i++) {
            JSONObject o = others.optJSONObject(i);
            if (o == null) continue;
            alts.addView(text(a, o.optString("label") + ": " + o.optString("t") + "\n" + o.optString("why") + " Cost: " + o.optString("cost"), TrequoTheme.TEXT_BODY, INK, false));
        }
        // Round 2: the limits line is a coda to the alternatives, not the last entry.
        alts.addView(spacer(a, 8));
        alts.addView(text(a, fb.optString("limits"), TrequoTheme.TEXT_CAPTION, MUTED, false));

        JSONArray sources = fb.optJSONArray("sources");
        if (sources == null) sources = new JSONArray();
        body.addView(spacer(a, 8));
        LinearLayout src = fold(a, body, openFolds, "src", "Where this comes from", "Source review claims and coach judgment", false, 0);
        src.addView(text(a, "Checked against claims verified in the Trequo source review:", TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (int i = 0; sources != null && i < sources.length(); i++) {
            JSONObject s = sources.optJSONObject(i);
            if (s == null) continue; // a non-object source entry carries nothing to show
            src.addView(text(a, s.optString("backs") + "\n" + s.optString("ref"), TrequoTheme.TEXT_BODY, INK, false));
        }
        // Round 2: the judgment line is a coda to the sources, not the last entry.
        src.addView(spacer(a, 8));
        src.addView(text(a, "Coach judgment, not from the books: " + fb.optString("judgment"), TrequoTheme.TEXT_BODY, MUTED, false));
    }

    /**
     * The frozen situation drawn on the pitch — the chalkboard instrument. Magnetic discs with rims
     * and shadows, hand-drawn chalk arrows, chalk pitch lines, and (in the feedback step) the verdict
     * written in chalk on the board. Coordinates use the web pitch space (100 x 64).
     * Package-private so CoachKScreen and FeedbackScreen can draw the same figure.
     */
    // Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class PitchView extends View {
        private final JSONObject scenario;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String verdictLabel = null;
        /** Stroke-by-stroke reveal (owner: more life, 3 Dec 2026): the board draws itself when it appears. */
        private float reveal = 1f;
        private boolean animated = false;

        PitchView(Activity a, JSONObject scenario) {
            super(a);
            this.scenario = scenario;
            refreshDescription();
        }

        /** TalkBack alternative for the chalkboard: the scenario already
            titled on screen, plus the verdict once it is written on the
            board. Player positions are not narrated \u2014 the cues and
            options beside the board carry the decision in words, and
            inventing a formation read would risk leaking the answer. */
        private void refreshDescription() {
            StringBuilder sb = new StringBuilder("Chalkboard pitch diagram");
            String title = scenario == null ? "" : scenario.optString("title");
            if (!title.isEmpty()) sb.append(": ").append(title);
            sb.append(". Players and chalk arrows show the frozen situation.");
            if (verdictLabel != null) sb.append(" Verdict on the board: ").append(verdictLabel).append(".");
            setContentDescription(sb.toString());
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (animated) return;
            animated = true;
            // Audit item 5 (10 Dec 2026): reduced motion shows the finished
            // reveal at once — the chalk drawing is the content, not the wipe.
            if (TrequoTheme.reduceMotion(getContext())) {
                reveal = 1f;
                invalidate();
                return;
            }
            reveal = 0f;
            android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(MotionTokens.REVEAL_MS);
            anim.addUpdateListener(a -> {
                reveal = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        /** The verdict, written in chalk on the board in the feedback step. Null clears it. */
        void setVerdict(String label) {
            verdictLabel = label == null || label.isEmpty() ? null : label;
            refreshDescription();
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = View.MeasureSpec.getSize(w);
            setMeasuredDimension(width, Math.round(width * 0.64f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            float sx = getWidth() / 100f, sy = getHeight() / 64f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_C);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            Paint line = ChalkUi.chalkLinePaint(getContext());
            line.setStrokeWidth(Math.max(1f, sx * 0.4f));
            canvas.drawRect(sx, sy, 99 * sx, 63 * sy, line);
            canvas.drawLine(50 * sx, sy, 50 * sx, 63 * sy, line);
            canvas.drawCircle(50 * sx, 32 * sy, 7.5f * sx, line);
            canvas.drawRect(sx, 14 * sy, 17.5f * sx, 50 * sy, line);
            canvas.drawRect(82.5f * sx, 14 * sy, 99 * sx, 50 * sy, line);
            JSONArray arrows = scenario.optJSONArray("arrows");
            Paint arrowPaint = ChalkUi.chalkPaint(getContext(), 1.6f);
            arrowPaint.setColor(TrequoTheme.WARNING);
            int arrowCount = arrows == null ? 0 : (int) Math.ceil(arrows.length() * reveal);
            for (int i = 0; arrows != null && i < arrowCount; i++) {
                JSONObject ar = arrows.optJSONObject(i);
                // K9: a non-object arrow is skipped — an unguarded dereference in
                // onDraw is an uncatchable crash on every draw.
                if (ar == null) continue;
                ChalkUi.drawChalkArrow(canvas,
                        (float) ar.optDouble("x1") * sx, (float) ar.optDouble("y1") * sy,
                        (float) ar.optDouble("x2") * sx, (float) ar.optDouble("y2") * sy,
                        arrowPaint, density);
            }
            JSONArray players = scenario.optJSONArray("players");
            int playerCount = players == null ? 0 : (int) Math.ceil(players.length() * reveal);
            for (int i = 0; players != null && i < playerCount; i++) {
                JSONObject p = players.optJSONObject(i);
                if (p == null) continue; // a non-object player has no dot to draw
                float x = (float) p.optDouble("x") * sx, y = (float) p.optDouble("y") * sy, r = 2.6f * sx;
                int fill = "us".equals(p.optString("t")) ? GREEN : RED;
                ChalkUi.drawDisc(canvas, x, y, r, fill, paint);
                paint.setColor(Color.BLACK);
                paint.setTextSize(r * 1.1f);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(p.optString("l"), x, y + r * 0.4f, paint);
                if (p.optBoolean("you")) {
                    ChalkUi.drawYouRing(canvas, x, y, r, paint);
                }
                if (p.optBoolean("ball")) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.WHITE);
                    canvas.drawCircle(x + r, y - r, r * 0.45f, paint);
                }
            }
            if (verdictLabel != null) {
                // The verdict, written in chalk on the board. Chalk is the board instrument's own
                // near-white, taken from the text token — never a hard-coded cream.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((TrequoTheme.TEXT & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_90);
                paint.setTextSize(PremiumUi.CAPTION_SP * density);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC));
                float pad = 6 * density;
                float tw = paint.measureText(verdictLabel);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor((TrequoTheme.TEXT & PremiumUi.RGB_MASK) | PremiumUi.BLACK_78);
                paint.setStrokeWidth(Math.max(1f, density));
                canvas.drawRect(pad, pad, pad + tw + 16 * density, pad + 24 * density, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawText(verdictLabel, pad + 8 * density, pad + 17 * density, paint);
                paint.setTypeface(android.graphics.Typeface.DEFAULT);
                paint.setTextAlign(Paint.Align.CENTER);
            }
        }
    }
}
