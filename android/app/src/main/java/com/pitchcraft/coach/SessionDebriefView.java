package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): the session debrief as the editor's verdict page.
 *
 * Editorial direction (owner, 3 Dec 2026): the debrief reads like a match report in a magazine —
 * a big serif headline carrying the verdict, a standfirst with the moment, the rubric as figures,
 * the evidence as visual proof. Not a stats dashboard, not a chalk note.
 *
 * One visual place for what the last session of learning actually produced: the latest decision
 * attempt (verdict + cue reading + revisit), the latest assessed practice (rubric scores + pass),
 * and what is due next. Everything comes from stored records; with no records the page says so and
 * names the real next action instead of inventing a debrief. Verdicts are authored heuristics,
 * rubric scores are AI estimates, and the page says both.
 *
 * The feedback-loop branch (being built in parallel) owns the richer debrief (data check → Coach K
 * challenge → rubric score → portfolio). This view is built only from main-HEAD records so it works
 * before that branch lands, and it is the surface the loop's debrief replaces in place — see
 * MANIFEST.md for the rebase note.
 *
 * T4 (dark-purple redesign, 4 Dec 2026; re-tokened to dark violet paper, 15 Dec 2026): the
 * debrief as the editor's verdict page in the FM
 * match-report style — the practice rubric set as a ratings table (one row per axis, violet serif
 * numerals, thin hairline rules, zebra rows), the same table as the rubric page, for the same scores.
 * Gold is {@link TrequoTokens#GOLD} (violet #B896FF) for the ratings numerals, so the
 * table stays gold even when the user picks another interactive accent; the default accent is
 * the same value, so nothing changes visually on the default palette.
 * The debrief still closes the session and opens tomorrow ("Tomorrow's issue" forward link). The
 * four axis scores are carried on {@link Debrief} as values read off the stored entry — no scoring
 * computation changed, and the one-line scores string is still populated. Chrome only otherwise.
 *
 * 10/10 polish (4 Dec 2026): the cue line is built only from parts that exist (no dangling
 * "Cue reading" when a stored attempt carries none); the ratings table's rows share one padding
 * so the table's edges run straight, and its numerals are large (22sp) serif gold, as the FM
 * ratings table promises; the next step closes the card as a ruled serif footer; the separate
 * due-count caption is gone — the Next line already carries what is due. No derive change.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SessionDebriefView extends LinearLayout {
    /** Plain data for one debrief. Pure logic derives it from stored records; the view only sets it. */
    static final class Debrief {
        /** The session this debrief closes — the day's unit (owner: daily sessions, 3 Dec 2026). */
        String sessionLabel = "";
        /** Tomorrow's issue, which this debrief opens — the forward link of the one journey. */
        String nextSessionLabel = "";
        String decisionTitle = "";
        String decisionVerdict = "";
        String decisionReading = "";
        String decisionRevisit = "";
        boolean hasDecision;
        String practiceModule = "";
        String practicePassed = "";
        String practiceScores = "";
        /** The four rubric axis scores for the latest assessed practice, carried so the debrief can
         * set them as a ratings table. -1 when the practice has no scores. Values only — read off the
         * stored entry in {@link SessionDebriefView#derive}, never computed here. */
        double practiceApplication = -1, practiceSpecificity = -1, practiceEvidence = -1, practiceReflection = -1;
        String practiceDate = "";
        boolean hasPractice;
        int dueCount;
        String nextStep = "";
    }

    /**
     * Derives the debrief from already-read records. {@code lastAttempt} is the DecisionEngine attempt
     * JSON (or null); {@code latestPractice} is the newest AssessmentHistory entry (or null).
     * Pure logic, no Android.
     */
    static Debrief derive(JSONObject lastAttempt, String scenarioTitle,
                          AssessmentHistory.Entry latestPractice, int dueCount, String nextStep, long now) {
        Debrief d = new Debrief();
        d.sessionLabel = DecisionTrainerScreen.sessionLabel(now);
        // Tomorrow's issue: the same label, one day on. The debrief closes this session and opens it.
        d.nextSessionLabel = DecisionTrainerScreen.sessionLabel(now + 24L * 60 * 60 * 1000);
        d.dueCount = Math.max(0, dueCount);
        d.nextStep = nextStep == null ? "" : nextStep;
        if (lastAttempt != null) {
            d.hasDecision = true;
            d.decisionTitle = scenarioTitle == null || scenarioTitle.isEmpty() ? "A decision scenario" : scenarioTitle;
            d.decisionVerdict = DecisionEngine.verdictLabel(lastAttempt.optString("verdict"));
            d.decisionReading = lastAttempt.optString("cueReading");
            int box = lastAttempt.optInt("box", 0);
            if (box < 0 || box >= DecisionEngine.BOX_DAYS.length) box = DecisionEngine.BOX_DAYS.length - 1;
            d.decisionRevisit = box > 0
                    ? "Revisit in " + DecisionEngine.BOX_DAYS[box] + " day" + (DecisionEngine.BOX_DAYS[box] == 1 ? "" : "s") + "."
                    : "Due again now — the fit or the cue reading was not strong.";
        }
        if (latestPractice != null) {
            d.hasPractice = true;
            d.practiceModule = latestPractice.module.isEmpty() ? latestPractice.lessonId : latestPractice.module;
            d.practicePassed = latestPractice.passed ? "passed (AI estimate)" : "keep refining (AI estimate)";
            d.practiceDate = latestPractice.at > 0
                    ? DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(latestPractice.at))
                    : "date not recorded";
            if (latestPractice.hasScores) {
                d.practiceScores = "application " + RubricScoreView.format(latestPractice.application)
                        + " · specificity " + RubricScoreView.format(latestPractice.specificity)
                        + " · evidence " + RubricScoreView.format(latestPractice.evidence)
                        + " · reflection " + RubricScoreView.format(latestPractice.reflection) + " / 10";
                d.practiceApplication = latestPractice.application;
                d.practiceSpecificity = latestPractice.specificity;
                d.practiceEvidence = latestPractice.evidence;
                d.practiceReflection = latestPractice.reflection;
            }
        }
        if (d.nextStep.isEmpty()) {
            if (d.dueCount > 0) d.nextStep = d.dueCount + " review" + (d.dueCount == 1 ? " is" : "s are") + " due. Revisit the oldest first.";
            else if (d.hasDecision || d.hasPractice) d.nextStep = "Nothing is due. Take the next decision scenario.";
            else d.nextStep = "Decide one real scenario — a pressing trigger is the fastest way to create evidence.";
        }
        return d;
    }

    private final Runnable onNext;

    private SessionDebriefView(Context c, Debrief debrief, Runnable onNext) {
        super(c);
        this.onNext = onNext;
        setOrientation(LinearLayout.VERTICAL);
        setTag("session-debrief-view");
        LinearLayout page = new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        boolean emptyPage = !debrief.hasDecision && !debrief.hasPractice;
        page.addView(BroadcastUi.hero(c, "Debrief",
                emptyPage ? "Nothing to report yet."
                        : debrief.hasDecision ? debrief.decisionVerdict + "." : "Practice, judged.",
                emptyPage ? "Evidence first. Verdict after."
                        : debrief.hasDecision ? "“" + debrief.decisionTitle + "”" : debrief.practiceModule,
                debrief.sessionLabel, debrief.dueCount + " DUE"));
        page.addView(BroadcastUi.spacer(c, 14));
        if (!debrief.hasDecision && !debrief.hasPractice) {
            page.addView(nextRow(c, "Create evidence", debrief.nextStep));
            if (onNext != null && !debrief.nextSessionLabel.isEmpty()) {
                page.addView(TrequoUi.secondaryButton(c, "Tomorrow's issue →", onNext));
            }
            page.setContentDescription("Session debrief: nothing recorded yet. " + debrief.nextStep);
            addView(page);
            return;
        }
        if (debrief.hasDecision) {
        page.addView(BroadcastUi.label(c, "Authored \u00b7 not validated", TrequoTheme.TEXT_MUTED));
            page.addView(BroadcastUi.spacer(c, 10));
            // Only the parts that exist: a stored attempt without a cue reading must not leave a
            // dangling "Cue reading" in front of the revisit line.
            List<String> cueParts = new ArrayList<>();
            if (debrief.decisionReading != null && !debrief.decisionReading.isEmpty()) {
                cueParts.add("Cue reading " + debrief.decisionReading);
            }
            if (debrief.decisionRevisit != null && !debrief.decisionRevisit.isEmpty()) {
                cueParts.add(debrief.decisionRevisit);
            }
            if (!cueParts.isEmpty()) {
                page.addView(TrequoUi.text(c, android.text.TextUtils.join(" · ", cueParts),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            }
            LinearLayout honesty = new LinearLayout(c);
            honesty.setOrientation(LinearLayout.VERTICAL);
            honesty.addView(TrequoUi.text(c, "Verdict is the build's coaching judgment for the situation as drawn, not validated expert grading.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            page.addView(honesty); // plain caption, no expandable box
        }
        if (debrief.hasPractice) {
            View rule = AnalyseHubArt.rule(c);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = TrequoTheme.space(c, 3);
            rp.bottomMargin = TrequoTheme.space(c, 3);
            page.addView(rule, rp);
            page.addView(BroadcastUi.label(c, "Last assessed practice", BroadcastUi.GOLD));
            page.addView(TrequoUi.text(c, debrief.practiceModule + " · " + debrief.practiceDate
                    + " · " + debrief.practicePassed, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
            if (!debrief.practiceScores.isEmpty()) {
                page.addView(BroadcastUi.label(c, "Rubric · AI estimate", TrequoTheme.TEXT_MUTED));
                LinearLayout table = ratingsTable(c, debrief);
                LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
                tp.topMargin = TrequoTheme.space(c, 2);
                page.addView(table, tp);
            }
        }
        // The forward step closes the card as a ruled serif footer — the report above the rule,
        // the next step below it, set in the display serif. No second due line follows it: in
        // this composition the Next line is derive()'s fallback, which already names what is due.
        View footRule = AnalyseHubArt.rule(c);
        LinearLayout.LayoutParams frp = new LinearLayout.LayoutParams(-1, -2);
        frp.topMargin = TrequoTheme.space(c, 4);
        frp.bottomMargin = TrequoTheme.space(c, 2);
        page.addView(footRule, frp);
        page.addView(nextRow(c, "Tomorrow starts here", debrief.nextStep));
        // The forward link (owner: one connected experience, 3 Dec 2026): the debrief closes this
        // session and opens tomorrow's issue. A debrief that ends the journey is wrong.
        if (onNext != null && !debrief.nextSessionLabel.isEmpty()) {
            page.addView(TrequoUi.secondaryButton(c, "Tomorrow's issue →", onNext));
        }
        StringBuilder spoken = new StringBuilder("Session debrief. ");
        if (debrief.hasDecision) spoken.append(debrief.decisionTitle).append(": ").append(debrief.decisionVerdict).append(". ");
        if (debrief.hasPractice) spoken.append(debrief.practiceModule).append(": ").append(debrief.practicePassed).append(". ");
        spoken.append("Next: ").append(debrief.nextStep);
        page.setContentDescription(spoken.toString());
        addView(page);
    }

    /** Next step as a hairline row: gold once, no tile/card. */
    private static LinearLayout nextRow(Context c, String title, String body) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(BroadcastUi.label(c, "Next", BroadcastUi.GOLD));
        col.addView(TrequoUi.text(c, title, TrequoTheme.TEXT_TITLE,
                TrequoTheme.TEXT, true));
        col.addView(TrequoUi.text(c, body, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false));
        return col;
    }

    /** The practice's rubric as a ratings table (T4): one row per axis, violet numeral, thin paper
     * rule between rows, zebra rows — the same table as the rubric page, for the same scores.
     * Falls back to the one-line scores when the axis values were not carried (older callers). */
    private static LinearLayout ratingsTable(Context c, Debrief debrief) {
        double[] values = {debrief.practiceApplication, debrief.practiceSpecificity,
                debrief.practiceEvidence, debrief.practiceReflection};
        LinearLayout table = new LinearLayout(c);
        table.setOrientation(LinearLayout.VERTICAL);
        boolean carried = true;
        for (double v : values) if (v < 0) carried = false;
        if (!carried) {
            table.addView(TrequoUi.text(c, debrief.practiceScores, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            return table;
        }
        for (int i = 0; i < RubricScoreView.AXES.length; i++) {
            if (i > 0) table.addView(AnalyseHubArt.rule(c));
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
            android.widget.TextView axis = TrequoUi.text(c,
                    RubricScoreView.AXIS_LABELS[i], TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT_SECONDARY, false);
            row.addView(axis, new LinearLayout.LayoutParams(0, -2, 1));
            android.widget.TextView num = TrequoUi.text(c,
                    RubricScoreView.format(values[i]), 28, BroadcastUi.GOLD, true);
            num.setFontFeatureSettings("tnum");
            row.addView(num);
            table.addView(row);
        }
        return table;
    }

    /** Build the debrief page from a derived {@link Debrief}. */
    static SessionDebriefView view(Context c, Debrief debrief) {
        return new SessionDebriefView(c, debrief == null ? new Debrief() : debrief, null);
    }

    /** Build the debrief page, with the forward link to tomorrow's issue. {@code onNext} may be null. */
    static SessionDebriefView view(Context c, Debrief debrief, Runnable onNext) {
        return new SessionDebriefView(c, debrief == null ? new Debrief() : debrief, onNext);
    }
}
