package com.pitchcraft.coach;

/* Renders the session debrief (audit P0 #2 / F4, 4 Dec 2026) — the terminal
   step of the immersive lesson and of the daily session, and the "debrief"
   page itself. Everything shown comes from stored evidence only: today's
   retrieval answers, decision attempts and quiz assessments. When the day
   has no scored work, the page says so instead of inventing a debrief.
   Accepting or adjusting the plan stores the debrief focus for tomorrow's
   planner (DailySessionStore); the adjustment never rewrites evidence
   (DebriefPlan.applyResponse). Minutes credited here are planned minutes
   for phases actually completed — study only when the lesson was finished
   through the immersive session, never for merely opening it. */
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

final class DebriefPlanView {

    private DebriefPlanView() {
    }

    /** Chrome follows the Settings language, never silent mixed EN/DE. */
    static String ui(boolean german, String en, String de) { return german ? de : en; }

    /** Uncertainty plaque copy, pure: empty withholds the verdict, scored
        work names its observation count and heuristic status. EN+DE. */
    static String uncertaintyLine(boolean german, int observationCount) {
        if (observationCount <= 0) {
            return ui(german,
                    "Verdict withheld \u2014 no scored work yet. Nothing is graded from an empty day.",
                    "Urteil zur\u00fcckgehalten \u2014 noch keine bewertete Arbeit. Aus einem leeren Tag wird nichts benotet.");
        }
        return ui(german,
                "Built on " + observationCount + (observationCount == 1 ? " observation" : " observations")
                        + ". Heuristic, not validated grading \u2014 a prompt, not a measurement.",
                "Auf " + observationCount + (observationCount == 1 ? " Beobachtung" : " Beobachtungen")
                        + " gebaut. Heuristik, keine validierte Benotung \u2014 ein Ansto\u00df, keine Messung.");
    }

    static final int GOLD_HAIRLINE_DP = 56;
    static final int PLAQUE_MIN_DP = 56;
    static final int ACTION_MIN_DP = 56;
    /** Side reserve so the centred closing-page label never runs under the
        search/TQ chrome at 320dp XL font (frame sm-matchlab-debrief-320xl). */
    static final int HEAD_LABEL_RESERVE_DP = 64;

    /** Evidence note at the surface, pure: DebriefPlan authors the canonical
        EN note (stored evidence, untouched); the DE closing page must not
        show that EN line (frame sm-matchlab-debrief-de411 residual). Only
        the two canonical notes are translated; anything else (user review
        text appended later) passes through unchanged. */
    static String evidenceLine(boolean german, String note, int observationCount) {
        if (!german || note == null) return note == null ? "" : note;
        if (observationCount <= 0) {
            return "Heute keine Beobachtungen \u2014 die Nachbesprechung hat nichts, "
                    + "worauf sie sich st\u00fctzen k\u00f6nnte.";
        }
        return "Aus " + observationCount
                + (observationCount == 1 ? " Beobachtung" : " Beobachtungen") + " von heute gebaut.";
    }

    /** Exhibit closing page head: centred serif verdict on the room ground,
        one gold hairline, uncertainty plaque directly under it \u2014 visible
        above the fold in EN and DE, no card, no pills. */
    private static LinearLayout exhibitHead(MainActivity a, boolean german, boolean empty,
                                            String headline, String standfirst,
                                            int observationCount, String focusLabel) {
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setTag("debrief-exhibit-head");
        head.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 4));
        TextView label = EditorialUi.label(a,
                ui(german, "Debrief \u00b7 closing page", "Nachbesprechung \u00b7 Schlussseite"),
                PremiumUi.LABEL_MUTED_LAVENDER);
        label.setGravity(Gravity.CENTER);
        label.setPadding(PremiumUi.dp(a, HEAD_LABEL_RESERVE_DP), 0,
                PremiumUi.dp(a, HEAD_LABEL_RESERVE_DP), 0);
        head.addView(label, new LinearLayout.LayoutParams(-1, -2));
        TextView title = TrequoA11y.heading(new TextView(a));
        title.setText(headline);
        title.setTextSize(36);
        title.setTextColor(TrequoTheme.TEXT);
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setGravity(Gravity.CENTER);
        title.setIncludeFontPadding(true);
        title.setLineSpacing(0f, 1.02f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = PremiumUi.dp(a, 12);
        head.addView(title, tp);
        TextView sub = EditorialUi.italic(a, standfirst, 16, TrequoTheme.TEXT_SECONDARY);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = PremiumUi.dp(a, 8);
        head.addView(sub, sp);
        View gold = TrequoA11y.decorative(new View(a));
        gold.setBackgroundColor(PremiumUi.MARK_GOLD);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, GOLD_HAIRLINE_DP), Math.max(1, PremiumUi.dp(a, 1)));
        gp.topMargin = PremiumUi.dp(a, 16);
        gp.bottomMargin = PremiumUi.dp(a, 16);
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        head.addView(gold, gp);
        // Uncertainty plaque: hairline top and bottom, centred, tagged for frames.
        LinearLayout plaque = new LinearLayout(a);
        plaque.setOrientation(LinearLayout.VERTICAL);
        plaque.setGravity(Gravity.CENTER_HORIZONTAL);
        plaque.setTag("debrief-uncertainty-plaque");
        plaque.setMinimumHeight(PremiumUi.dp(a, PLAQUE_MIN_DP));
        plaque.addView(PremiumUi.hairlineView(a));
        TextView pl = EditorialUi.label(a, ui(german, "Uncertainty", "Unsicherheit"),
                PremiumUi.LABEL_MUTED_LAVENDER);
        pl.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = PremiumUi.dp(a, 8);
        plaque.addView(pl, plp);
        String line = uncertaintyLine(german, observationCount);
        TextView pv = TrequoUi.text(a, line, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        pv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pvp = new LinearLayout.LayoutParams(-1, -2);
        pvp.topMargin = PremiumUi.dp(a, 4);
        pvp.bottomMargin = PremiumUi.dp(a, 8);
        plaque.addView(pv, pvp);
        plaque.addView(PremiumUi.hairlineView(a));
        plaque.setContentDescription(a.getString(R.string.debrief_uncertainty_prefix) + line);
        head.addView(plaque, new LinearLayout.LayoutParams(-1, -2));
        // Guided next step, always visible: empty points at today's
        // session (the button below), scored at accepting/adjusting
        // tomorrow's change. Wording only; evidence is never rewritten.
        String guided = a.getString(empty
                ? R.string.debrief_guided_empty : R.string.debrief_guided_scored);
        TextView gv = TrequoUi.text(a, guided, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_SECONDARY, false);
        gv.setGravity(Gravity.CENTER);
        gv.setTag("debrief-guided-next-step");
        LinearLayout.LayoutParams gvp = new LinearLayout.LayoutParams(-1, -2);
        gvp.topMargin = PremiumUi.dp(a, 8);
        head.addView(gv, gvp);
        if (focusLabel != null && !focusLabel.isEmpty()) {
            TextView focus = EditorialUi.label(a, focusLabel, PremiumUi.LABEL_MUTED_LAVENDER);
            focus.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
            fp.topMargin = PremiumUi.dp(a, 8);
            head.addView(focus, fp);
        }
        head.setContentDescription(headline + ". " + standfirst + ". " + line + " " + guided);
        return head;
    }

    /** Numbered plaque index row: hairline, number, title, one detail. No tile/card.
        A word label (EVIDENCE/BELEGE) is not a numeral: it stacks full-width
        above a serif title instead of wrapping inside the 40dp numeral
        column, where the frame clipped it to Evide/nce and Beleg/e. */
    private static LinearLayout plaqueRow(MainActivity a, String number, String title, String detail) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(PremiumUi.hairlineView(a));
        if (number != null && number.length() > 2) {
            col.setTag("debrief-evidence-plaque");
            col.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            TextView lab = EditorialUi.label(a, number, PremiumUi.LABEL_MUTED_LAVENDER);
            lab.setSingleLine(true);
            col.addView(lab);
            TextView t = TrequoUi.text(a, title, 24, TrequoTheme.TEXT, true);
            t.setTypeface(TrequoType.headlineUpright(a));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
            tp.topMargin = PremiumUi.dp(a, 4);
            col.addView(t, tp);
            if (detail != null && !detail.trim().isEmpty() && !detail.equals(title)) {
                TextView d = TrequoUi.text(a, detail, TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
                dp.topMargin = PremiumUi.dp(a, 4);
                col.addView(d, dp);
            }
            col.setContentDescription(title
                    + (detail == null || detail.isEmpty() ? "" : ". " + detail));
            return col;
        }
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setMinimumHeight(PremiumUi.dp(a, PLAQUE_MIN_DP));
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        TextView num = EditorialUi.label(a, number, PremiumUi.LABEL_MUTED_LAVENDER);
        num.setSingleLine(true);
        row.addView(num, new LinearLayout.LayoutParams(PremiumUi.dp(a, 40), -2));
        LinearLayout text = new LinearLayout(a);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(TrequoUi.text(a, title, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        if (detail != null && !detail.trim().isEmpty() && !detail.equals(title)) {
            TextView d = TrequoUi.text(a, detail, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
            dp.topMargin = PremiumUi.dp(a, 4);
            text.addView(d, dp);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(row);
        col.setContentDescription(title + (detail == null || detail.isEmpty() ? "" : ". " + detail));
        return col;
    }

    /** Start of today (local midnight) in epoch millis. */
    static long startOfToday(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** Today's scored observations, from stored evidence only. */
    static List<DebriefPlan.Observation> todaysObservations(MainActivity a) {
        List<DebriefPlan.Observation> out = new ArrayList<>();
        if (a == null || a.store == null) return out;
        KeyValueStore kv = new StoreKeyValue(a.store);
        long start = startOfToday(System.currentTimeMillis());
        for (JSONObject e : LearnRetrieval.entriesSince(kv, start)) {
            String lessonId = e.optString("lessonId");
            out.add(new DebriefPlan.Observation("retrieval", lessonId,
                    a.lessonName(a.curriculum.lesson(lessonId), lessonId), e.optBoolean("correct", false)));
        }
        DecisionEngine decisions = a.decisionEngine();
        if (decisions != null) {
            for (JSONObject attempt : decisions.attemptsSince(start)) {
                String scenarioId = attempt.optString("scenarioId");
                JSONObject scenario = decisions.get(scenarioId);
                String label = scenario == null ? scenarioId : scenario.optString("title", scenarioId);
                boolean good = "strong".equals(attempt.optString("verdict"))
                        && !"thin".equals(attempt.optString("cueReading"));
                out.add(new DebriefPlan.Observation("decision", scenarioId, label, good));
            }
        }
        // lessonsView() is the shared read-only copy, not a per-call tree copy.
        JSONObject lessons = a.lessonsView();
        for (String id : a.keys(lessons)) {
            if (LessonReview.last(kv, id) < start) continue;
            int[] score = LearnRetrieval.parseScore(a.store.get("quiz." + id, ""));
            if (score == null) continue;
            double ratio = (double) score[0] / score[1];
            // Thresholds are SkillGate's (PR #14): one judge for mastery and for
            // the debrief, not two numbers that drift apart. A middling quiz
            // (0.6-0.8) with proven retention is strong — retention after the
            // due date is the real skill SkillGate's L3 asks for.
            if (ratio >= SkillGate.RATIO_L2
                    || (ratio >= SkillGate.RATIO_L1 && SkillGate.retrievalPassed(kv, id))) {
                out.add(new DebriefPlan.Observation("quiz", id,
                        a.lessonName(lessons.optJSONObject(id), id), true));
            } else if (ratio < SkillGate.RATIO_L1) {
                out.add(new DebriefPlan.Observation("quiz", id,
                        a.lessonName(lessons.optJSONObject(id), id), false));
            }
            // A middling quiz (0.6-0.8) with no proven retention is neither strong nor weak: no observation is claimed from it.
        }
        return out;
    }

    /** Today's post-session review from the Session Designer card, if one was
        saved today — the debrief builds ON that reflection (real-skills map,
        gap #3) instead of starting from nothing. Reviews are appended in
        order, so the last one from today is the latest. */
    static JSONObject todaysSessionReview(MainActivity a) {
        if (a == null) return null;
        long start = startOfToday(System.currentTimeMillis());
        JSONObject latest = null;
        for (JSONObject r : new SessionDesignStore(a).reviews()) {
            if (r.optLong("at", 0) >= start) latest = r;
        }
        return latest;
    }

    /** Topic ids that were already weak yesterday: yesterday's debrief focus plus
        the Decision Trainer's struggles. A weak topic that recurs counts as stable
        evidence even from a single observation today. Recurrence is a week of
        debriefs, not just yesterday: a topic that was tomorrow's focus twice in
        the last 7 days is recurring too (DailySessionStore.recurringFocusTopics). */
    static List<String> recurringWeakTopics(MainActivity a) {
        List<String> out = new ArrayList<>();
        if (a == null) return out;
        if (a.dailyStore != null) {
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            String lessonId = a.dailyStore.yesterdayFocus(today).lessonId;
            if (!lessonId.isEmpty()) out.add(lessonId);
            for (String id : a.dailyStore.recurringFocusTopics(today, 7, 2)) {
                if (!out.contains(id)) out.add(id);
            }
        }
        DecisionEngine decisions = a.decisionEngine();
        if (decisions != null) {
            for (String id : decisions.struggles()) if (!out.contains(id)) out.add(id);
        }
        return out;
    }

    /** Today's debrief, built from today's stored evidence only — then carried
        forward from the Session Designer's review card when the debrief itself
        found no weakness (DebriefPlan.withReviewChangeNext). */
    static DebriefPlan.Debrief todaysDebrief(MainActivity a) {
        DebriefPlan.Debrief d = DebriefPlan.build(todaysObservations(a), recurringWeakTopics(a));
        JSONObject review = todaysSessionReview(a);
        if (review != null) return DebriefPlan.withReviewChangeNext(d, review.optString("next", ""));
        return d;
    }

    /** Renders the debrief into body (the caller clears it first when needed).
        focusLessonId is the lesson whose study phase this debrief closes, "" when
        none; studyCompleted is true only when that lesson was actually finished
        through the immersive session. onDone runs after the debrief is stored. */
    static void render(final MainActivity a, final LinearLayout body,
                       DebriefPlan.Debrief debrief, final String focusLessonId,
                       final boolean studyCompleted, final Runnable onDone) {
        render(a, body, debrief, focusLessonId, studyCompleted, onDone, null);
    }

    /** Same render with an already-agreed policy seeded in. The debrief screen
        passes the policy back on every accept/adjust tap so the learner's
        responses survive a re-render. */
    static void render(final MainActivity a, final LinearLayout body,
                       DebriefPlan.Debrief debrief, final String focusLessonId,
                       final boolean studyCompleted, final Runnable onDone,
                       DebriefPolicy.Policy seed) {
        render(a, body, debrief, focusLessonId, studyCompleted, onDone, seed, null);
    }

    /** Same render with the learner's cause choice carried through re-renders.
        Without a seed the card proposes the best-supported cause for the weak
        topic the policy focuses on. */
    static void render(final MainActivity a, final LinearLayout body,
                       DebriefPlan.Debrief debrief, final String focusLessonId,
                       final boolean studyCompleted, final Runnable onDone,
                       DebriefPolicy.Policy seed, DebriefAttribution.Attribution seedAttribution) {
        final DebriefPlan.Debrief[] current = {debrief == null
                ? DebriefPlan.build(new ArrayList<DebriefPlan.Observation>(), null) : debrief};
        long now = System.currentTimeMillis();
        final String today = DailySessionStore.dateString(now);
        final DebriefPolicy.Policy[] policy = {seed != null ? seed
                : DebriefPolicy.build(today, current[0], policyPlanItems(a))};
        final DebriefAttribution.Attribution[] attribution = {seedAttribution != null ? seedAttribution
                : proposeAttribution(a, current[0], policy[0], today)};
        body.removeAllViews();
        // The debrief is the dated closing page of the daily issue (top-5
        // item 5, 5 Dec 2026; premium P1-6): "Today — <focus>", the focus
        // being the lesson this debrief closes — or plain "Today" when no
        // focus lesson is known. Tomorrow's focus belongs on tomorrow's
        // front page, not here.
        String focusLabel = "";
        if (focusLessonId != null && !focusLessonId.isEmpty() && a.curriculum != null) {
            focusLabel = a.lessonName(a.curriculum.lesson(focusLessonId), focusLessonId);
        }
        boolean empty = current[0].observationCount <= 0;
        final boolean german = AppLanguage.german(a);
        body.addView(exhibitHead(a, german, empty,
                empty ? ui(german, "Nothing to report yet.", "Noch nichts zu berichten.")
                        : DailyIssue.closingTitle(focusLabel),
                empty ? ui(german, "Train first. The verdict follows evidence.",
                                "Erst trainieren. Das Urteil folgt den Belegen.")
                        : ui(german, "Strength. Weakness. Tomorrow.", "St\u00e4rke. Schw\u00e4che. Morgen."),
                current[0].observationCount, focusLabel));
        body.addView(BroadcastUi.spacer(a, 14));
        if (!empty) {
            body.addView(plaqueRow(a, "01", ui(german, "Strong", "Stark"), current[0].strength));
            body.addView(plaqueRow(a, "02", ui(german, "Weak", "Schwach"), current[0].weakness));
            body.addView(plaqueRow(a, "03", ui(german, "Pattern", "Muster"), current[0].pattern));
            body.addView(plaqueRow(a, "04", ui(german, "Change tomorrow", "\u00c4nderung morgen"),
                    current[0].changeNext));
            body.addView(BroadcastUi.spacer(a, 12));
            if (!current[0].nextSteps.isEmpty()) {
                body.addView(plaqueRow(a, "05", ui(german, "Your plan", "Dein Plan"),
                        current[0].nextSteps.size() + ui(german,
                                current[0].nextSteps.size() == 1 ? " step" : " steps",
                                current[0].nextSteps.size() == 1 ? " Schritt" : " Schritte")));
                int n = 1;
                for (String step : current[0].nextSteps) {
                    body.addView(plaqueRow(a, String.valueOf(n++), step, ""));
                }
                body.addView(BroadcastUi.spacer(a, 12));
            }
        }
        // Evidence as a visible plaque, never an empty rounded card: the
        // note itself is the content, shown without a tap.
        String evidence = evidenceLine(german, current[0].evidenceNote,
                current[0].observationCount);
        JSONObject review = todaysSessionReview(a);
        if (review != null) {
            String saw = review.optString("saw", "").trim();
            if (!saw.isEmpty()) {
                evidence = evidence + ui(german, " Session review today: \u201c",
                        " Session-Review heute: \u201e") + saw + "\u201c";
            }
        }
        body.addView(plaqueRow(a, ui(german, "EVIDENCE", "BELEGE"),
                ui(german, "What this debrief is built on", "Worauf diese Nachbesprechung gebaut ist"),
                evidence));
        body.addView(BroadcastUi.spacer(a, 14));

        addPolicyCard(a, body, current, policy, focusLessonId, studyCompleted, onDone, today);
        addAttributionCard(a, body, current, policy, attribution, focusLessonId, studyCompleted, onDone);

        if (current[0].observationCount > 0) {
            a.addTextTo(body, ui(german, "Your change for tomorrow", "Deine \u00c4nderung f\u00fcr morgen"),
                    TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
            final EditText changeInput = a.edit(ui(german,
                    "One sentence: what you will do differently tomorrow",
                    "Ein Satz: was du morgen anders machst"));
            body.addView(changeInput);
            body.addView(BroadcastUi.actionGrid(a, Arrays.asList(
                    adjustButton(a, current, body, focusLessonId, studyCompleted, onDone,
                            ui(german, "More practice", "Mehr \u00dcbung"), DebriefPlan.RESPONSE_MORE),
                    adjustButton(a, current, body, focusLessonId, studyCompleted, onDone,
                            ui(german, "Shorter \u00b7 15 min", "K\u00fcrzer \u00b7 15 Min."), DebriefPlan.RESPONSE_SHORTER),
                    adjustButton(a, current, body, focusLessonId, studyCompleted, onDone,
                            ui(german, "Harder", "Schwerer"), DebriefPlan.RESPONSE_HARDER),
                    adjustButton(a, current, body, focusLessonId, studyCompleted, onDone,
                            ui(german, "Disagree", "Nicht einverstanden"), DebriefPlan.RESPONSE_DISAGREE))));
            LinearLayout done = plaqueAction(a, ui(german, "Done \u2014 save for tomorrow", "Fertig \u2014 f\u00fcr morgen speichern"), () -> {
                DebriefPlan.Debrief d = current[0];
                String own = changeInput.getText() == null ? "" : changeInput.getText().toString().trim();
                if (own.length() >= DebriefPlan.MIN_CHANGE_TEXT) {
                    d = DebriefPlan.applyCustomChange(d, own);
                }
                storeDebrief(a, d, focusLessonId, studyCompleted, policy[0], attribution[0]);
                if (onDone != null) onDone.run();
            }, true);
            body.addView(done);
            TextView hint = a.text(ui(german, "Changes tomorrow only. Evidence stays untouched.",
                    "Ver\u00e4ndert nur morgen. Belege bleiben unber\u00fchrt."),
                    TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
            hint.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            body.addView(hint);
        } else {
            LinearLayout done = plaqueAction(a, ui(german, "To today\u2019s session", "Zur heutigen Einheit"), () -> {
                if (onDone != null) onDone.run();
            }, true);
            body.addView(done);
        }
    }

    /** The cause the evidence supports best for the weak topic the policy focuses
        on (or the debrief's first weak topic) — a proposal the learner can change. */
    private static DebriefAttribution.Attribution proposeAttribution(MainActivity a,
                                                                     DebriefPlan.Debrief debrief,
                                                                     DebriefPolicy.Policy policy,
                                                                     String today) {
        if (a == null || debrief == null || !debrief.hasWeakness()) return null;
        String topicId = "";
        if (policy != null && policy.focus != null && policy.focus.present()) topicId = policy.focus.id;
        if (topicId.isEmpty() && !debrief.weakTopics.isEmpty()) topicId = debrief.weakTopics.get(0);
        if (topicId == null || topicId.isEmpty()) return null;
        String label = policy != null && policy.focus != null && topicId.equals(policy.focus.id)
                ? policy.focus.label : "";
        if (label == null || label.isEmpty()) {
            for (int i = 0; i < debrief.weakTopics.size(); i++) {
                if (topicId.equals(debrief.weakTopics.get(i)) && i < debrief.weakTopicLabels.size()) {
                    label = debrief.weakTopicLabels.get(i);
                }
            }
        }
        if (label == null || label.isEmpty()) label = a.lessonName(a.curriculum == null ? null : a.curriculum.lesson(topicId), topicId);
        return DebriefAttribution.propose(today, topicId, label, todaysObservations(a));
    }

    /** The causal card: one cause, the rival that was rejected and why. The
        learner can pick another supported cause; the choice is stored with the
        debrief and changes nothing about the observations themselves. */
    private static void addAttributionCard(final MainActivity a, final LinearLayout body,
                                           final DebriefPlan.Debrief[] current,
                                           final DebriefPolicy.Policy[] policy,
                                           final DebriefAttribution.Attribution[] attribution,
                                           final String focusLessonId, final boolean studyCompleted,
                                           final Runnable onDone) {
        final DebriefAttribution.Attribution at = attribution[0];
        if (at == null || !at.present()) return;
        final boolean german = AppLanguage.german(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.addView(PremiumUi.hairlineView(a));
        body.addView(card);
        card.addView(BroadcastUi.label(a, ui(german, "Cause \u00b7 ", "Ursache \u00b7 ") + at.topicLabel,
                PremiumUi.LABEL_MUTED_LAVENDER));
        a.addTextTo(card, ui(german, "A guess, not a measurement.", "Eine Vermutung, keine Messung."),
                TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
        a.addTextTo(card, at.cause.label, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
        if (!at.cause.why.isEmpty()) {
            a.addTextTo(card, at.cause.why, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        }
        if (at.rival != null && !at.rival.label.isEmpty()) {
            String line = ui(german, "Rejected: ", "Verworfen: ") + at.rival.label;
            if (!at.rejectedWhy.isEmpty()) line += ui(german, " \u2014 because ", " \u2014 weil ") + at.rejectedWhy;
            a.addTextTo(card, line, TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
        }
        List<DebriefAttribution.Cause> causes = DebriefAttribution.candidates(todaysObservations(a), at.topicId);
        java.util.List<View> alternatives = new ArrayList<>();
        LinearLayout row = null;
        for (final DebriefAttribution.Cause c : causes) {
            if (c.id.equals(at.cause.id)) continue;
            if (row == null) {
                row = a.row(a);
                a.addTextTo(card, ui(german, "Was it something else after all?", "War es doch etwas anderes?"),
                        TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
            }
            final List<DebriefAttribution.Cause> list = causes;
            alternatives.add(policyButton(a, c.label, () -> {
                attribution[0] = DebriefAttribution.choose(at, c.id, list);
                render(a, a.body, current[0], focusLessonId, studyCompleted, onDone,
                        policy[0], attribution[0]);
            }));
        }
        if (!alternatives.isEmpty()) card.addView(BroadcastUi.actionGrid(a, alternatives));
    }

    /** The three-line policy card: what to focus on, repeat or rest tomorrow.
        Accepting, adjusting or removing a line re-renders with the new policy and
        a fresh planner preview — never with rewritten evidence. */
    private static void addPolicyCard(final MainActivity a, final LinearLayout body,
                                      final DebriefPlan.Debrief[] current,
                                      final DebriefPolicy.Policy[] policy,
                                      final String focusLessonId, final boolean studyCompleted,
                                      final Runnable onDone, final String today) {
        final DebriefPolicy.Policy p = policy[0];
        if (p == null || !p.present()) return;
        final boolean german = AppLanguage.german(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setTag("debrief-tomorrow-plaque");
        card.addView(PremiumUi.hairlineView(a));
        body.addView(card);
        card.addView(BroadcastUi.label(a, ui(german, "Tomorrow", "Morgen"),
                PremiumUi.LABEL_MUTED_LAVENDER));
        TextView planTitle = TrequoUi.text(a,
                ui(german, "The plan, weighed \u2014 not obeyed.", "Der Plan, abgewogen \u2014 nicht befolgt."),
                24, TrequoTheme.TEXT, true);
        planTitle.setTypeface(TrequoType.headlineUpright(a));
        card.addView(planTitle);
        a.addTextTo(card, ui(german, "Due reviews stay first.", "F\u00e4llige Wiederholungen bleiben zuerst."),
                TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
        addPolicyLine(a, card, ui(german, "FOCUS", "FOKUS"), p.focus, current, policy, focusLessonId, studyCompleted, onDone, today, true);
        addPolicyLine(a, card, ui(german, "REPEAT", "WIEDERHOLEN"), p.repeat, current, policy, focusLessonId, studyCompleted, onDone, today, false);
        addPolicyLine(a, card, ui(german, "REST (3 DAYS)", "PAUSE (3 TAGE)"), p.defer, current, policy, focusLessonId, studyCompleted, onDone, today, false);
        String preview = planPreviewLine(a, p, today);
        if (!preview.isEmpty()) {
            a.addTextTo(card, ui(german, "Planner preview: ", "Vorschau des Planers: ") + preview,
                    TrequoTheme.TEXT_CAPTION, MainActivity.MUTED, false);
        }
    }

    private static void addPolicyLine(final MainActivity a, LinearLayout card, String label,
                                      final DebriefPolicy.Item item,
                                      final DebriefPlan.Debrief[] current,
                                      final DebriefPolicy.Policy[] policy,
                                      final String focusLessonId, final boolean studyCompleted,
                                      final Runnable onDone, final String today, final boolean focus) {
        if (item == null || !item.present()) return;
        final boolean german = AppLanguage.german(a);
        String state = "";
        if (DebriefPolicy.STATE_ACCEPTED.equals(item.state)) state = ui(german, " \u00b7 fits", " \u00b7 passt");
        else if (DebriefPolicy.STATE_ADJUSTED.equals(item.state)) state = ui(german, " \u00b7 adjusted", " \u00b7 angepasst");
        else if (DebriefPolicy.STATE_REMOVED.equals(item.state)) state = ui(german, " \u00b7 skipped", " \u00b7 ausgelassen");
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = PremiumUi.dp(a, 12);
        card.addView(PremiumUi.hairlineView(a), hp);
        a.addTextTo(card, label + state, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        a.addTextTo(card, DebriefPolicy.describe(item), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);

        java.util.List<View> actions = new ArrayList<>();
        actions.add(policyButton(a, ui(german, "Fits", "Passt"), () -> rerenderWithPolicy(a, card, current, policy,
                focusLessonId, studyCompleted, onDone,
                policy[0].respond(item.slot, DebriefPolicy.ACTION_ACCEPT, "", ""))));
        if (focus) {
            String otherId = nextWeakTopic(current[0], item.id);
            if (!otherId.isEmpty()) {
                actions.add(policyButton(a, ui(german, "Other topic", "Anderes Thema"), () -> rerenderWithPolicy(a, card, current, policy,
                        focusLessonId, studyCompleted, onDone,
                        policy[0].respond(item.slot, DebriefPolicy.ACTION_ADJUST, otherId, otherId))));
            }
        } else if (policy[0].repeat.present() && policy[0].defer.present()) {
            actions.add(policyButton(a, ui(german, "Swap", "Tauschen"), () -> rerenderWithPolicy(a, card, current, policy,
                    focusLessonId, studyCompleted, onDone, policy[0].swapRepeatAndDefer())));
        }
        actions.add(policyButton(a, ui(german, "Skip", "Auslassen"), () -> rerenderWithPolicy(a, card, current, policy,
                focusLessonId, studyCompleted, onDone,
                policy[0].respond(item.slot, DebriefPolicy.ACTION_REMOVE, "", ""))));
        card.addView(BroadcastUi.actionGrid(a, actions));
    }

    /** Next weak topic to adjust the focus to, "" when there is no alternative. */
    private static String nextWeakTopic(DebriefPlan.Debrief debrief, String currentId) {
        if (debrief == null) return "";
        for (String id : debrief.weakTopics) {
            if (id != null && !id.isEmpty() && !id.equals(currentId)) return id;
        }
        return "";
    }

    private static void rerenderWithPolicy(final MainActivity a, LinearLayout card,
                                           final DebriefPlan.Debrief[] current,
                                           final DebriefPolicy.Policy[] policy,
                                           final String focusLessonId, final boolean studyCompleted,
                                           final Runnable onDone, DebriefPolicy.Policy next) {
        policy[0] = next;
        render(a, a.body, current[0], focusLessonId, studyCompleted, onDone, next);
    }

    /** The planner's own answer for the current policy: proof that the policy is
        a weighted input, and that adjusting it re-plans without touching stored
        evidence (the call is a pure read). */
    private static String planPreviewLine(MainActivity a, DebriefPolicy.Policy policy, String today) {
        if (a == null || a.store == null || a.curriculum == null) return "";
        // Same planner as Home (DailySessionPlanner is the single source), so the preview cannot disagree with today's plan.
        DailySessionPlanner.Plan planned = DailySessionPlanner.plan(new StoreKeyValue(a.store),
                a.curriculum.tracks(), a.lessonsObject(), new JSONArray(),
                System.currentTimeMillis(), CoachFeedbackPolicy.fromPolicy(policy, "", ""), new DailySessionPlanner.Inputs());
        String summary = planned.summaryLine();
        return summary == null ? "" : summary;
    }

    /** Today's planned items, as the debrief saw them: the policy is agreed on
        those items, never on ids invented by this screen. */
    private static List<DailySession.Item> policyPlanItems(MainActivity a) {
        List<DailySession.Item> out = new ArrayList<>();
        if (a == null || a.dailyStore == null) return out;
        JSONObject entry = a.dailyStore.entryFor(DailySessionStore.dateString(System.currentTimeMillis()));
        if (entry == null) return out;
        String focus = entry.optString("focusLessonId", "");
        if (!focus.isEmpty()) {
            out.add(planItem(DailySession.KIND_LESSON, focus, "",
                    DailySession.lessonTitle(a.curriculum.tracks(), a.lessonsObject(), focus)));
        }
        JSONArray reviews = entry.optJSONArray("reviewIds");
        for (int i = 0; reviews != null && i < reviews.length(); i++) {
            String id = reviews.optString(i, "");
            if (!id.isEmpty()) out.add(planItem(DailySession.KIND_DUE, id, "", ""));
        }
        JSONArray decisions = entry.optJSONArray("decisionIds");
        for (int i = 0; decisions != null && i < decisions.length(); i++) {
            String id = decisions.optString(i, "");
            if (!id.isEmpty()) out.add(planItem(DailySession.KIND_DECISION, "", id, id));
        }
        return out;
    }

    private static DailySession.Item planItem(String kind, String lessonId, String scenarioId, String title) {
        DailySession.Item item = new DailySession.Item();
        item.kind = kind;
        item.lessonId = lessonId;
        item.scenarioId = scenarioId;
        item.title = title == null || title.isEmpty() ? (lessonId.isEmpty() ? scenarioId : lessonId) : title;
        return item;
    }

    /** One action grammar for the whole closing page: hairline over a
        transparent serif action row, arrow at the end, gold never repeated.
        Replaces the boxed Fits/Skip (Passt/Auslassen), adjust and done
        buttons the judged frames still showed. Handlers and spoken names
        are the caller's, unchanged; the arrow is visual only. */
    private static LinearLayout plaqueAction(final MainActivity a, String label,
                                             final Runnable action, boolean primary) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(PremiumUi.hairlineView(a));
        Button b = new Button(a);
        b.setText(a.getString(R.string.plaque_action_arrow, label));
        b.setContentDescription(label);
        b.setTextSize(17);
        b.setTextColor(primary ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY);
        b.setTypeface(TrequoType.headlineUpright(a));
        b.setAllCaps(false);
        b.setBackgroundColor(0);
        b.setStateListAnimator(null);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setMinimumHeight(PremiumUi.dp(a, ACTION_MIN_DP));
        b.setPadding(0, PremiumUi.dp(a, 8), PremiumUi.dp(a, 8), PremiumUi.dp(a, 8));
        BroadcastUi.safeLabel(b);
        b.setOnClickListener(v -> { if (action != null) action.run(); });
        col.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return col;
    }

    private static LinearLayout policyButton(final MainActivity a, String label, final Runnable action) {
        return plaqueAction(a, label, action, false);
    }

    private static LinearLayout adjustButton(final MainActivity a,
                                       final DebriefPlan.Debrief[] current, final LinearLayout body,
                                       final String focusLessonId, final boolean studyCompleted,
                                       final Runnable onDone, String label, final String response) {
        return plaqueAction(a, label, () -> {
            current[0] = DebriefPlan.applyResponse(current[0], response);
            render(a, body, current[0], focusLessonId, studyCompleted, onDone);
        }, false);
    }

    /** Stores the debrief and credits the completed phases' planned minutes — once
        per day: when the day is already marked complete, nothing is credited twice.
        The minutes come from the stored plan entry (PR #14's plan, recorded by
        the Heute routing): the study minutes of the focus lesson plus the
        two-minute debrief. Without a stored plan entry, only the debrief itself
        is credited. */
    static void storeDebrief(MainActivity a, DebriefPlan.Debrief debrief,
                             String focusLessonId, boolean studyCompleted) {
        storeDebrief(a, debrief, focusLessonId, studyCompleted, null);
    }

    static void storeDebrief(MainActivity a, DebriefPlan.Debrief debrief,
                             String focusLessonId, boolean studyCompleted,
                             DebriefPolicy.Policy policy) {
        storeDebrief(a, debrief, focusLessonId, studyCompleted, policy, null);
    }

    static void storeDebrief(MainActivity a, DebriefPlan.Debrief debrief,
                             String focusLessonId, boolean studyCompleted,
                             DebriefPolicy.Policy policy,
                             DebriefAttribution.Attribution attribution) {
        if (a == null || a.dailyStore == null || debrief == null) return;
        long now = System.currentTimeMillis();
        String date = DailySessionStore.dateString(now);
        JSONObject before = a.dailyStore.entryFor(date);
        boolean alreadyCompleted = before != null && before.optBoolean("completed", false);
        a.dailyStore.recordDebrief(date, debrief, now, policy, attribution);
        if (alreadyCompleted) return;
        int minutes = DailySessionStore.DEBRIEF_MINUTES;
        if (studyCompleted && focusLessonId != null && !focusLessonId.isEmpty() && before != null
                && focusLessonId.equals(before.optString("focusLessonId"))) {
            minutes += Math.max(0, before.optInt("studyMinutes", 0));
        }
        if (minutes > 0) a.dailyStore.addMinutes(date, minutes);
    }

    /** The "debrief" page: today's debrief, or the honest empty state when the
        day has no scored work yet. */
    static void renderPage(final MainActivity a) {
        DebriefPlan.Debrief debrief = todaysDebrief(a);
        String focusLessonId = "";
        if (a.dailyStore != null) {
            JSONObject entry = a.dailyStore.entryFor(DailySessionStore.dateString(System.currentTimeMillis()));
            if (entry != null) focusLessonId = entry.optString("focusLessonId", "");
        }
        render(a, a.body, debrief, focusLessonId, false, () -> a.showPageBack("home"));
    }
}
