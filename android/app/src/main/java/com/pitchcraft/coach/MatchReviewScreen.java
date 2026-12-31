package com.pitchcraft.coach;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Match Review screen (Nov 25 2026, Instinct): observed facts, intended principle, interpretation with a rival and
 * a disproof, then a training action built from the coach's own text, with editable practice settings.
 * Written against the Android SDK, NOT compiled here. Logic lives in MatchReviewEngine (compiled and parity-checked on a JVM).
 *
 * Exhibit genre (matchlab15 whole-family redesign): review is a room --
 * label, huge serif head, own-log read plaque above the counted facts,
 * evidence/reading/next-training as hairline plaques, data only as
 * plaque data rows, tabs as choice tabs with the selected word visible,
 * no state cards, no gold/orange/green verdict colours; the word
 * carries the status. Shared ReviewUi fold/edit stay untouched.
 */
final class MatchReviewScreen {
    private static final String[] NAMES = {"Goals", "Shots", "Chances", "Line breaks", "Turnovers", "Recoveries", "Press won", "Tackles"};
    private static final String[] IDS = {"goal", "shot", "chance", "linebreak", "turnover", "recovery", "press", "tackle"};

    private final Activity a;
    private final LinearLayout body;
    private final MatchReviewEngine engine;
    private final KeyValueStore kv;
    private final Runnable onBack;
    private final CoachAsk coach;
    private JSONObject facts;

    private boolean past = false;
    private String problemId = "unclear";
    private String principle = "", interpretation = "", alternative = "", disprove = "";
    private final JSONObject params = new JSONObject();
    private String error = "";
    /** Blocking flags from the last failed check, rendered as their own rows (see paintNew). */
    private JSONArray errorFlags = new JSONArray();
    private final Set<String> openFolds = new HashSet<>();
    private final java.util.Map<String, String> coachReplies = new java.util.HashMap<>();
    private FeedbackLoop feedbackLoop;
    private FeedbackLoop.Result loopResult;
    private FeedbackLoopView loopView;
    private Runnable loopRetry;
    /** The practice task the last loop run earned; shown with the result, reset on a new run. */
    private PracticeTask loopTask;
    private String loopReviewId;

    private MatchReviewScreen(Activity a, LinearLayout body, MatchReviewEngine engine, KeyValueStore kv, Runnable onBack, CoachAsk coach) {
        this.a = a;
        this.body = body;
        this.engine = engine;
        this.kv = kv;
        this.onBack = onBack;
        this.coach = coach;
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, CoachAsk coach, Runnable openMatchLab, java.util.function.Consumer<JSONObject> sendToDesigner) {
        body.removeAllViews();
        try {
            JSONArray problems = new JSONObject(DecisionTrainerScreen.readAsset(a, "match_review_templates.json")).optJSONArray("problems");
            MatchReviewEngine engine = new MatchReviewEngine(problems, kv);
            MatchReviewScreen s = new MatchReviewScreen(a, body, engine, kv, onBack, coach);
            s.facts = engine.facts(new JSONArray(kv.get("match.events", "[]")));
            s.feedbackLoop = safeLoop(coach, kv);
            List<String> suggested = engine.suggest(s.facts);
            if (!suggested.isEmpty()) s.problemId = suggested.get(0);
            s.openLab = openMatchLab;
            s.sendToDesigner = sendToDesigner;
            s.paint();
        } catch (Exception e) {
            body.addView(MatchLabExhibit.emptyPlaque(a,
                    "Match Review could not load",
                    String.valueOf(e.getMessage())));
            body.addView(action(a, "Try again", true,
                    () -> { body.removeAllViews(); render(a, body, kv, onBack, coach, openMatchLab, sendToDesigner); }));
        }
    }

    /** Feedback loop built from the existing Coach K hook over the same logged events the facts card reads; null when construction fails, so a loop failure never breaks the screen. */
    private static FeedbackLoop safeLoop(CoachAsk coach, KeyValueStore kv) {
        try { return FeedbackLoop.withCoachAsk(coach, new JSONArray(kv.get("match.events", "[]")), kv); } catch (Exception ignored) { return null; }
    }

    private Runnable openLab;
    private java.util.function.Consumer<JSONObject> sendToDesigner;

    /** J7: non-object elements in a template array are treated as absent, so a
     * single bad element can never NPE a problems/params loop. */
    private static List<JSONObject> objects(JSONArray a) {
        List<JSONObject> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) out.add(o); }
        return out;
    }

    private boolean german() { return AppLanguage.german(a); }

    /** Plaque room added to a parent, replacing the boxed card. */
    private LinearLayout room(LinearLayout parent) {
        LinearLayout box = MatchLabExhibit.plaque(a);
        parent.addView(box);
        return box;
    }

    /** Plaque action: same label/handler, hairline not pill. */
    private static TextView action(Activity a, String label, boolean primary,
            Runnable run) {
        return MatchLabExhibit.restylePlaqueAction(
                button(a, label, primary, run));
    }

    private void paint() {
        body.removeAllViews();
        boolean german = german();
        body.addView(MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(a,
                        german ? "Zur\u00fcck" : "Back", onBack)));
        body.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.entryWord("reviewLabel", german)));
        body.addView(MatchLabExhibit.displayHead(a,
                german ? "Spiel-R\u00fcckblick" : "Match Review"));
        LinearLayout read = MatchLabExhibit.plaque(a);
        read.setTag("matchlab-uncertainty-plaque");
        read.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.entryWord("readLabel", german)));
        read.addView(MatchLabExhibit.head(a,
                MatchLabExhibit.entryWord("evidenceLabel", german)));
        read.addView(MatchLabExhibit.plaqueLine(a, null,
                (german ? "Fakten kommen nur aus deinen "
                                + "protokollierten Ereignissen. "
                                + "Deutung und Training sind deine. "
                        : "Facts come only from your logged events. "
                                + "Interpretation and training are yours. ")
                        + MatchLabExhibit.entryWord("readBody",
                                german)));
        body.addView(read);
        body.addView(MatchLabExhibit.chainStrip(a, german));
        body.addView(MatchLabExhibit.capabilityPlaque(a, german));
        LinearLayout tabs = new LinearLayout(a);
        tabs.setOrientation(LinearLayout.VERTICAL);
        String sel = " \u00b7 " + MatchLabExhibit.entryWord(
                "selected", german);
        tabs.addView(MatchLabExhibit.choiceTab(a,
                (german ? "Neue R\u00fcckschau" : "New review")
                        + (!past ? sel : ""), !past, german,
                () -> { past = false; paint(); scrollToTop(body); }));
        tabs.addView(MatchLabExhibit.choiceTab(a,
                (german ? "Fr\u00fchere R\u00fcckschauen ("
                        : "Past reviews (")
                        + engine.reviews().length() + ")"
                        + (past ? sel : ""), past, german,
                () -> { past = true; paint(); scrollToTop(body); }));
        body.addView(tabs);
        if (past) paintPast(); else paintNew();
    }

    private void paintNew() {
        if (facts.optInt("n") == 0) {
            body.addView(MatchLabExhibit.emptyPlaque(a,
                    "No events logged",
                    "Log events in Match Study first. A review needs observed facts."));
            if (openLab != null) body.addView(action(a, "Open Match Study", true, openLab));
            return;
        }
        JSONObject us = facts.optJSONObject("us"), them = facts.optJSONObject("them");
        LinearLayout f = room(body);
        f.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.entryWord("evidenceLabel", german())));
        f.addView(MatchLabExhibit.head(a,
                "What was observed (us \u2013 them)"));
        for (int k = 0; k < IDS.length; k++) {
            f.addView(MatchLabExhibit.dataRow(a, NAMES[k],
                    us.optInt(IDS[k]) + " \u2013 "
                            + them.optInt(IDS[k])));
        }
        f.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.entryWord("figuresSpoken", german()),
                facts.optInt("n") + " events logged. These are "
                        + "counts of what you logged. They say "
                        + "nothing about why."));
        if (!facts.optString("caution").isEmpty())
            f.addView(MatchLabExhibit.plaqueLine(a,
                    MatchLabExhibit.entryWord("warningLabel",
                            german()),
                    facts.optString("caution")
                            + " This is a label, not a block."));

        String chosenLabel = "";
        for (int i = 0; i < engine.problems().length(); i++) {
            JSONObject pr = engine.problems().optJSONObject(i);
            if (pr == null) continue;
            if (pr.optString("id").equals(problemId)) chosenLabel = pr.optString("label");
        }
        LinearLayout p = fold(a, body, openFolds, "problem", "2. Which problem?", chosenLabel, false, 0);
        List<String> suggested = engine.suggest(facts);
        if (!suggested.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (String sid : suggested) {
                JSONObject sp = engine.problem(sid);
                if (names.length() > 0) names.append("; ");
                names.append(sp == null ? sid : sp.optString("label", sid));
            }
            p.addView(text(a, "A hypothesis to test, not a finding: the logged counts are compatible with " + names
                    + ". The log cannot show the opponent's shape or why events happened.", 12, MUTED, false));
        }
        ActivityStage.RadioRowGroup group = new ActivityStage.RadioRowGroup(a);
        for (int i = 0; i < engine.problems().length(); i++) {
            JSONObject pr = engine.problems().optJSONObject(i);
            if (pr == null) continue;
            String id = pr.optString("id");
            ActivityStage.TickRow rb = ActivityStage.radioRow(a);
            rb.setId(View.generateViewId());
            rb.setText(pr.optString("label"));
            rb.setTextColor(INK);
            rb.setMinHeight(PremiumUi.dp(a, 48));
            rb.setChecked(id.equals(problemId));
            rb.setOnClickListener(v -> { problemId = id; paint(); });
            group.addView(rb);
        }
        p.addView(group);

        LinearLayout in = room(body);
        in.addView(MatchLabExhibit.label(a, MatchLabExhibit.entryWord("readingLabel", german())));
        in.addView(MatchLabExhibit.head(a, "What did you intend?"));
        List<String> lines = engine.principles(problemId);
        EditText prin = edit(a, "The principle you intended…", principle, 2);
        if (lines.isEmpty()) in.addView(text(a, "No related text in your Game Model yet. Write the principle you wanted to see.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        else {
            // Game Model suggestions are folded; picking one fills the field below
            LinearLayout sug = fold(a, in, openFolds, "model", "From your Game Model (" + lines.size() + ")", "Tap one to use it", principle.isEmpty(), 0);
            for (String line : lines) sug.addView(action(a, line.length() > 80 ? line.substring(0, 80) + "…" : line, false, () -> prin.setText(line)));
        }
        in.addView(text(a, "What you intended", TrequoTheme.TEXT_BODY, NAVY, true));
        in.addView(prin);
        LinearLayout in2 = room(body);
        in2.addView(MatchLabExhibit.label(a, MatchLabExhibit.entryWord("readingLabel", german())));
        in2.addView(MatchLabExhibit.head(a, "What do you think is happening, and why?"));
        EditText interp = edit(a, "What do you think is happening, and why?", interpretation, 3);
        EditText alt = edit(a, "One rival explanation…", alternative, 2);
        EditText dis = edit(a, "What would you see if you are wrong?", disprove, 2);
        in2.addView(MatchLabExhibit.label(a, "Your interpretation"));
        in2.addView(interp);
        in2.addView(MatchLabExhibit.label(a, "A rival explanation"));
        in2.addView(alt);
        in2.addView(MatchLabExhibit.label(a, "What would show you are wrong"));
        in2.addView(dis);

        JSONObject prob = engine.problem(problemId);
        JSONObject session = prob == null ? null : prob.optJSONObject("session");
        JSONArray defs = session == null ? null : session.optJSONArray("params");
        JSONObject current = engine.resolveParams(prob, params);
        List<JSONObject> defList = objects(defs);
        EditText[] fields = new EditText[defList.size()];
        if (fields.length > 0) {
            // values are read from the fields even while the fold is collapsed
            LinearLayout ps = fold(a, in2, openFolds, "settings", "Practice settings", "Defaults are filled in. Exercise rules you can change, not tactical laws.", false, 0);
            for (int i = 0; i < fields.length; i++) {
                JSONObject d = defList.get(i);
                ps.addView(text(a, d.optString("label"), TrequoTheme.TEXT_CAPTION, MUTED, false));
                fields[i] = edit(a, "1-60", current.optString(d.optString("id")), 1);
                fields[i].setContentDescription(d.optString("label"));
                fields[i].setInputType(InputType.TYPE_CLASS_NUMBER);
                ps.addView(fields[i]);
            }
        }
        if (!error.isEmpty()) in2.addView(MatchLabExhibit.plaqueLine(a,
                MatchLabExhibit.entryWord("warningLabel", german()),
                error));
        if (errorFlags.length() > 0) {
            in2.addView(MatchLabExhibit.label(a, "Still needed"));
            for (int i = 0; i < errorFlags.length(); i++) {
                in2.addView(MatchLabExhibit.plaqueLine(a,
                        MatchLabExhibit.entryWord("nextStep",
                                german()),
                        errorFlags.optJSONObject(i).optString("msg")));
            }
        }
        in2.addView(action(a, "Build next training action", true, () -> {
            principle = prin.getText().toString();
            interpretation = interp.getText().toString();
            alternative = alt.getText().toString();
            disprove = dis.getText().toString();
            JSONObject input = new JSONObject();
            JSONObject given = new JSONObject();
            try {
                for (int i = 0; i < fields.length; i++) {
                    String raw = fields[i].getText().toString().trim();
                    if (!raw.isEmpty()) given.put(defList.get(i).optString("id"), Integer.parseInt(raw));
                }
                input.put("problemId", problemId).put("principle", principle).put("interpretation", interpretation)
                        .put("alternative", alternative).put("disprove", disprove).put("facts", facts).put("params", given);
                JSONObject check = engine.check(input);
                if (check.optBoolean("ok")) {
                    JSONObject built = engine.build(input, System.currentTimeMillis());
                    error = "";
                    errorFlags = new JSONArray();
                    past = true;
                    runFeedbackLoop(built);
                } else {
                    // Blocking flags are kept as data and rendered as their own labelled rows
                    // under STILL NEEDED; the error string stays reserved for the settings error.
                    JSONArray flags = check.optJSONArray("flags");
                    errorFlags = flags == null ? new JSONArray() : flags;
                    error = "";
                }
            } catch (Exception e) { // K2: was JSONException | NumberFormatException only
                if (e instanceof IllegalArgumentException && !(e instanceof NumberFormatException)) {
                    // K2: build() rejects a missing problem / failed check this way too.
                    error = e.getMessage() == null ? "This review could not be built." : e.getMessage();
                } else {
                    error = "Check the practice settings: whole numbers from 1 to 60.";
                }
            }
            paint();
            scrollToTop(body);
        }));
        if (!principle.isEmpty() || !interpretation.isEmpty()) {
            try {
                JSONObject probe = new JSONObject().put("problemId", problemId).put("principle", principle).put("interpretation", interpretation)
                        .put("alternative", alternative).put("disprove", disprove).put("facts", facts);
                JSONObject probeCheck = engine.check(probe);
                JSONArray notes = probeCheck.optJSONArray("warnings");
                if (notes.length() > 0) {
                    in2.addView(MatchLabExhibit.label(a, "Notes"));
                    for (int i = 0; i < notes.length(); i++)
                        in2.addView(MatchLabExhibit.plaqueLine(a,
                                MatchLabExhibit.entryWord(
                                        "warningLabel", german()),
                                "Note: " + notes.optJSONObject(i)
                                        .optString("msg")));
                    in2.addView(text(a, "Notes do not stop you. They are prompts.", TrequoTheme.TEXT_CAPTION, MUTED, false));
                }
                // Rubric v2 (item 3): live reasoning read on what is written so far.
                JSONObject probeReasoning = probeCheck.optJSONObject("reasoning");
                if (probeReasoning != null) in2.addView(text(a, DecisionEngine.reasoningSummary(probeReasoning.optJSONObject("checks")), TrequoTheme.TEXT_CAPTION, MUTED, false));
            } catch (JSONException ignored) {
                // notes are optional
            }
        }
        paintClipDrills();
    }

    /**
     * Drill drafts from clips (audit fix #5): each clip for this match carries the drill the
     * lab derived from it, sent to the Session Designer on the same import contract as a
     * review — an editable draft, never a finished session. A clip with nothing logged near
     * it still offers the generic "Recreate the moment" drill, labelled as such by its source
     * line, so the coach can see what the draft is actually built from.
     */
    private void paintClipDrills() {
        if (sendToDesigner == null) return;
        JSONArray events;
        try {
            events = new JSONArray(kv.get("match.events", "[]"));
        } catch (JSONException e) {
            return;
        }
        List<MatchClipStore.Clip> mine = new MatchClipStore(kv).forMatch(MatchLabData.matchIds(events));
        if (mine.isEmpty()) return;
        LinearLayout card = room(body);
        card.addView(MatchLabExhibit.label(a,
                "Drill draft from a clip"));
        card.addView(text(a, "A drill the lab derived from a clip, sent to the Session Designer as an editable draft. The draft is built from the drill alone — the clip, its title, its check — nothing else is added.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (MatchClipStore.Clip c : mine) {
            final MatchClipStore.Clip shown = c;
            final ClipPractice.Drill drill = ClipPractice.deriveDrill(MatchClipStore.nearby(events, shown.minute), shown.minute);
            card.addView(MatchLabExhibit.head(a,
                    MatchClipStore.line(shown)));
            card.addView(MatchLabExhibit.plaqueLine(a, null,
                    drill.title + " \u2014 " + drill.checkableOutcome));
            card.addView(MatchLabExhibit.plaqueLine(a,
                    MatchLabExhibit.entryWord("evidenceLabel",
                            german()),
                    "Built from: " + drill.source));
            card.addView(action(a, "Send drill to Session Designer", true, () -> {
                try {
                    sendToDesigner.accept(MatchReviewEngine.clipDrillDraft(shown, drill));
                } catch (IllegalArgumentException e) {
                    PremiumUi.toast(a, e.getMessage());
                }
            }));
        }
    }

    /** Feedback-loop hook (Lane D): runs right after the review is built, before the past list paints. The loop's result is shown on the card of the review it belongs to (matched by id); the challenge arrives async and re-renders that card's loop view in place. */
    private void runFeedbackLoop(JSONObject built) {
        if (feedbackLoop == null || built == null) return;
        loopReviewId = built.optString("id");
        loopRetry = () -> runFeedbackLoop(built);
        loopTask = null;
        feedbackLoop.run(loopReviewId, "match-review",
                "Logged: " + facts.optInt("n") + " events \u00b7 " + built.optString("problem"),
                interpretation, disprove, principle, MatchReviewEngine.coachSummary(built),
                new FeedbackLoop.Listener() {
                    @Override public void onDataAndRubric(FeedbackLoop.Result r) { loopResult = r; showLoopResult(); }
                    @Override public void onChallenge(FeedbackLoop.Result r) {
                        loopResult = r;
                        // Lane 6 deepening 2: the feedback ends with a concrete practice task,
                        // recorded so the next session picks it up. Deepening 4: the task is
                        // steered at the tracked weakest axis when it has been weakest twice
                        // running, instead of repeating the single-run job. Deepening 5: the
                        // track's own history is read first ("match-review" is this surface's
                        // track), falling back to the global picture.
                        PracticeTask task = PracticeTask.fromLoopResult(r,
                                WeakestAxisTracker.readSteering(kv, "match-review"));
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

    private void paintPast() {
        JSONArray rs = engine.reviews();
        if (rs.length() == 0) {
            body.addView(MatchLabExhibit.emptyPlaque(a,
                    "No reviews yet",
                    "Build one from the New review tab. It will be kept here for the follow-up."));
            return;
        }
        for (int i = 0; i < rs.length(); i++) {
            JSONObject r = rs.optJSONObject(i);
            if (r == null) continue;
            String id = r.optString("id");
            // J4: a stored review whose problem template is gone must not crash
            // the tab. Show what is left of it and offer the delete that clears it.
            // L2 follow-up: the same card covers a review whose stored observed /
            // action / linked data is missing — the rest of this loop dereferences
            // all three, so an incomplete review is stale too.
            JSONObject prob = engine.problem(r.optString("problemId"));
            JSONObject action0 = r.optJSONObject("action");
            if (prob == null || r.optJSONObject("observed") == null || action0 == null || action0.optJSONObject("linked") == null) {
                LinearLayout stale = room(body);
                stale.addView(MatchLabExhibit.head(a, r.optString("problem")));
                stale.addView(MatchLabExhibit.plaqueLine(a,
                        MatchLabExhibit.entryWord("warningLabel",
                                german()),
                        prob == null
                        ? "This review's problem is no longer available. Its training plan and practice settings cannot be shown."
                        : "This review's stored data is incomplete. Its training plan and practice settings cannot be shown."));
                stale.addView(action(a, "Delete this review", false, () ->
                    // Destructive, no undo (route audit (b) slice 7).
                    ActivityStage.confirmSheetDestructive(a, "Delete this review?",
                            "This stored review will be removed from this device. "
                                    + "This cannot be undone.",
                            "Delete", "Keep review", () -> { engine.deleteReview(id); paint(); })));
                continue;
            }
            LinearLayout c = room(body);
            c.addView(MatchLabExhibit.head(a, r.optString("problem")));
            c.addView(text(a, DateFormat.getDateInstance().format(new Date(r.optLong("at"))) + " · " + r.optJSONObject("observed").optInt("n") + " events logged", TrequoTheme.TEXT_CAPTION, MUTED, false));
            c.addView(MatchLabExhibit.label(a, MatchLabExhibit.entryWord("evidenceLabel", german())));
            c.addView(text(a, r.optJSONObject("observed").optInt("n") + " logged events were the basis. Counts only, not the whole match.", TrequoTheme.TEXT_CAPTION, MUTED, false));
            c.addView(MatchLabExhibit.label(a, MatchLabExhibit.entryWord("readingLabel", german())));
            c.addView(text(a, "Intended: " + r.optString("principle"), TrequoTheme.TEXT_BODY, INK, false));
            c.addView(text(a, "Interpretation: " + r.optString("interpretation"), TrequoTheme.TEXT_BODY, INK, false));
            JSONArray warn = r.optJSONArray("warnings");
            for (int w = 0; warn != null && w < warn.length(); w++) {
                JSONObject wn = warn.optJSONObject(w);
                if (wn != null) c.addView(MatchLabExhibit.plaqueLine(a,
                        MatchLabExhibit.entryWord("warningLabel",
                                german()),
                        "Note: " + wn.optString("msg")));
            }
            JSONObject action = r.optJSONObject("action"), linked = action.optJSONObject("linked");
            c.addView(text(a, "Alternative: " + r.optString("alternative") + "\nWould disprove: " + r.optString("disprove"), TrequoTheme.TEXT_CAPTION, MUTED, false));
            // Rubric v2 (item 3): the four reasoning checks, stored with the review — a missing
            // move is named, never graded. Reviews stored before this change carry no object.
            JSONObject reasoning = r.optJSONObject("reasoning");
            if (reasoning != null) c.addView(text(a, DecisionEngine.reasoningSummary(reasoning.optJSONObject("checks")), TrequoTheme.TEXT_CAPTION, MUTED, false));
            c.addView(MatchLabExhibit.label(a, MatchLabExhibit.entryWord("nextLabel", german())));
            c.addView(MatchLabExhibit.head(a, action.optString("title")));

            // the session hand-off stays visible: it is the review-to-session step
            JSONObject fu = r.optJSONObject("followUp");
            if (sendToDesigner != null) {
                EditText band = edit(a, "Age band (optional)", "", 1);
                EditText squad = edit(a, "Squad size (optional)", "", 1);
                TextView msg = text(a, "", TrequoTheme.TEXT_CAPTION, MUTED, false);
                LinearLayout two = new LinearLayout(a);
                two.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1), lp2 = new LinearLayout.LayoutParams(0, -2, 1);
                lp1.setMargins(0, 0, PremiumUi.dp(a, 6), 0);
                two.addView(band, lp1);
                two.addView(squad, lp2);
                c.addView(two);
                c.addView(action(a, "Send to Session Designer", true, () -> {
                    try {
                        int sq = 0;
                        try { sq = Integer.parseInt(squad.getText().toString().trim()); } catch (NumberFormatException ignored) { /* Non-numeric squad size: sq stays 0 (unknown) in the session draft. */ }
                        sendToDesigner.accept(MatchReviewEngine.toSessionDraft(r, band.getText().toString(), sq));
                    } catch (Exception e) { // K2: was IllegalArgumentException only
                        msg.setText(e.getMessage());
                    }
                }));
                c.addView(msg);
                c.addView(text(a, "Sends an editable draft. Steps are text outlines, not verified game forms.", TrequoTheme.TEXT_LABEL, MUTED, false));
                c.addView(action(a, "Add training action to session page", false, () -> {
                    try {
                        JSONArray steps = action.optJSONArray("steps");
                        JSONArray added = new JSONArray();
                        if (steps != null) {
                            for (int sIdx = 0; sIdx < steps.length(); sIdx++) {
                                JSONObject st = steps.optJSONObject(sIdx);
                                if (st == null) continue;
                                added.put(CoachingHandoffs.block(
                                        st.optString("stage", action.optString("title")),
                                        st.optInt("mins", 10), st.optString("form", ""), ""));
                            }
                        }
                        if (added.length() == 0) {
                            added.put(CoachingHandoffs.block(action.optString("title"), 15,
                                    r.optString("principle"), ""));
                        }
                        JSONArray existing;
                        try { existing = new JSONArray(kv.get("session.blocks", "[]")); }
                        catch (Exception bad) { existing = new JSONArray(); }
                        kv.put("session.blocks",
                                CoachingHandoffs.appendBlocks(existing, added).toString());
                        msg.setText(a.getResources().getQuantityString(R.plurals.lint_a_matchreview_chapters_added, added.length(), added.length()));
                    } catch (Exception e) {
                        msg.setText(R.string.lint_a_matchreview_add_failed);
                    }
                }));
            }

            LinearLayout plan = fold(a, c, openFolds, id + ":plan", "Training plan and steps", "What the session would contain", i == 0, 0);
            plan.addView(text(a, "Built from your review\n" + linked.optString("principle") + "\n" + linked.optString("testA") + "\n" + linked.optString("testB")
                    + "\n" + linked.optString("against") + "\n" + linked.optString("baseline"), 13, INK, false));
            JSONArray steps = action.optJSONArray("steps");
            for (int s = 0; steps != null && s < steps.length(); s++) {
                JSONObject st = steps.optJSONObject(s);
                if (st == null) continue;
                JSONArray pts = st.optJSONArray("points");
                StringBuilder pb = new StringBuilder();
                for (int k = 0; pts != null && k < pts.length(); k++) pb.append(k > 0 ? "; " : "").append(pts.optString(k));
                plan.addView(text(a, st.optString("stage") + " · " + st.optInt("mins") + " min\n" + st.optString("form") + "\nCoach: " + pb, TrequoTheme.TEXT_BODY, INK, false));
            }
            if (action.optJSONArray("matched") != null && action.optJSONArray("matched").length() > 0) {
                plan.addView(text(a, "For a fair comparison keep matched: " + action.optJSONArray("matched").toString().replace("\"", "").replace("[", "").replace("]", "").replace(",", ", ") + ".", TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            plan.addView(text(a, "" + action.optString("constraint") + "\nMeasure next time: " + action.optString("measure"), TrequoTheme.TEXT_CAPTION, MUTED, false));

            JSONObject session = prob.optJSONObject("session");
            JSONArray defs = session == null ? null : session.optJSONArray("params");
            List<JSONObject> defList = objects(defs);
            EditText[] fields = new EditText[defList.size()];
            if (fields.length > 0) {
                LinearLayout ps = fold(a, c, openFolds, id + ":settings", "Practice settings", "Change the numbers, then update", false, 0);
                for (int k = 0; k < fields.length; k++) {
                    JSONObject d = defList.get(k);
                    ps.addView(text(a, d.optString("label"), TrequoTheme.TEXT_CAPTION, MUTED, false));
                    JSONObject savedParams = r.optJSONObject("params");
                    fields[k] = edit(a, "1-60", savedParams == null ? "" : savedParams.optString(d.optString("id")), 1);
                    fields[k].setContentDescription(d.optString("label"));
                    fields[k].setInputType(InputType.TYPE_CLASS_NUMBER);
                    ps.addView(fields[k]);
                }
                ps.addView(action(a, "Update practice settings", false, () -> {
                    JSONObject given = new JSONObject();
                    try {
                        for (int k = 0; k < fields.length; k++) {
                            String raw = fields[k].getText().toString().trim();
                            if (!raw.isEmpty()) given.put(defList.get(k).optString("id"), Integer.parseInt(raw));
                        }
                        engine.setParams(id, given);
                    } catch (JSONException | NumberFormatException e) {
                        PremiumUi.toast(a, "Whole numbers from 1 to 60.");
                    } catch (IllegalArgumentException e) {
                        ActivityStage.banner(a, e.getMessage());
                    }
                    paint();
                }));
            }

            LinearLayout fup = fold(a, c, openFolds, id + ":follow", "Follow-up after the next match", fu != null ? "Comparison saved" : "Compare with your current log", fu != null, 0);
            if (fu != null) {
                fup.addView(MatchLabExhibit.plaqueLine(a,
                        MatchLabExhibit.entryWord("nextStep", german()),
                        "Follow-up: " + fu.optString("comparison")
                                + "\n" + fu.optString("note")));
            } else {
                EditText note = edit(a, "After the next match: what did you see?", "", 2);
                fup.addView(note);
                fup.addView(action(a, "Compare with current Match Study log", false, () -> {
                    try {
                        engine.followUp(id, facts, note.getText().toString(), System.currentTimeMillis());
                        paint();
                    } catch (Exception e) { // K2: was IllegalArgumentException only
                        ActivityStage.banner(a, e.getMessage());
                    }
                }));
            }

            // Self-mark against the expert guide for this problem (ExpertGuides, ported from
            // js/lab.js): tick the guide points your analysis met and save the mark with the
            // review, so the portfolio can count judged analyses. A self-mark, labelled as such.
            ExpertGuides.Guide guide = engine.selfMarkGuide(r.optString("problemId"));
            if (guide != null) {
                LinearLayout mark = fold(a, c, openFolds, id + ":selfmark", "Mark against the expert guide",
                        guide.title, false, 0);
                JSONObject savedMark = r.optJSONObject("selfMark");
                if (savedMark != null) {
                    mark.addView(MatchLabExhibit.plaqueLine(a,
                            MatchLabExhibit.entryWord("readLabel",
                                    german()),
                            "Self-mark saved: " + savedMark.optInt("checked") + " of " + savedMark.optInt("total")
                            + " guide points met. A self-mark, not an expert grade."));
                }
                mark.addView(text(a, guide.situation, TrequoTheme.TEXT_CAPTION, MUTED, false));
                final boolean[] checked = new boolean[guide.items.length];
                for (int k = 0; k < guide.items.length; k++) {
                    final int idx = k;
                    ActivityStage.TickRow box = ActivityStage.tickRow(a);
                    box.setText(guide.items[k]);
                    box.setTextColor(INK);
                    box.setMinHeight(PremiumUi.dp(a, 48));
                    box.setOnCheckedChangeListener((v, on) -> checked[idx] = on);
                    mark.addView(box);
                }
                mark.addView(action(a, "Save self-mark", false, () -> {
                    try {
                        JSONArray arr = new JSONArray();
                        for (boolean b : checked) arr.put(b);
                        engine.selfMark(id, arr, System.currentTimeMillis());
                    } catch (IllegalArgumentException e) {
                        ActivityStage.banner(a, e.getMessage());
                    }
                    paint();
                }));
            }

            LinearLayout replyBox = new LinearLayout(a);
            replyBox.setOrientation(LinearLayout.VERTICAL);
            String earlier = coachReplies.get(id);
            if (earlier != null) replyBox.addView(text(a, earlier, TrequoTheme.TEXT_BODY, INK, false));
            LinearLayout ask = fold(a, c, openFolds, id + ":coach", "Challenge this review", "Ask Coach K to push back", earlier != null, 0);
            ask.addView(action(a, "Ask Coach K to challenge this", false, () -> {
                // the summary is captured now, so Try again repeats this review's request and no other
                String question = MatchReviewEngine.coachSummary(r);
                ReviewUi.askCoach(a, coach, !kv.get("coach.endpoint", "").isEmpty(), replyBox, question,
                        replyBox::isAttachedToWindow, coachReplies.get(id), out -> coachReplies.put(id, out));
            }));
            ask.addView(replyBox);
            c.addView(text(a, action.optString("template"), TrequoTheme.TEXT_LABEL, MUTED, false));
            if (id.equals(loopReviewId) && loopResult != null) {
                loopView = FeedbackLoopView.attach(a, c);
                loopView.show(loopResult, loopRetry, loopTask);
            }
        }
    }
}
