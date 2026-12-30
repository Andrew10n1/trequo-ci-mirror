package com.pitchcraft.coach;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Profile → Portfolio. Rebuilt proof-first (Lane E, UI/UX transformation, 3 Dec 2026).
 *
 * Deck chapter 12: the portfolio BECOMES evidence of learning — decisions, feedback, portfolio of
 * proof — with the admin quiet underneath. Order is the argument:
 * 1. Your feedback — the rubric as elegant figures, averaged from stored assessed practice.
 * 2. Your decisions — verdict counts from stored Decision Trainer attempts.
 * 3. Attention — qualifications needing renewal (kept visible, because expiry matters).
 * 4. Qualifications — folded shut when there is anything in them; the record, not the story.
 * 5. Practical assessment prep — the coach's own self-audit against the same four rubric axes.
 * 6. Evidence on this device — counts from stored records.
 *
 * Everything here is either typed by the coach or counted from stored records. No qualification is
 * verified, no CPD total is computed, and the screen says both things where they matter.
 * Qualification add/remove, self-audit and evidence logic are unchanged from main HEAD.
 *
 * 10/10 polish (4 Dec 2026): the self-audit and evidence cards lose their gold borders — gold on
 * this screen is the rubric numerals, not card decoration; the latest assessments are a ruled
 * index (serif module lead, quiet date and scores underneath) instead of one long wrapped line
 * each, and the AI-estimate disclaimer is stated once, in the rubric summary above; the decision
 * counts are spaced by margins, not literal spaces; qualifications list expired-first, and
 * Remove is a small action, not a full-width button per row. No logic or store change.
 */
final class PortfolioScreen {
    private final Activity a;
    private final LinearLayout body;
    private final KeyValueStore kv;
    private final PracticalPortfolioStore store;
    private final Runnable onBack;
    private final List<String> lessonIds;
    private final int sessionPlans;
    private final int matchClips;
    private final int matchReviews;

    private PracticalPortfolio portfolio;
    private boolean adding;
    private String error = "";
    private final Set<String> openFolds = new HashSet<>();

    private PortfolioScreen(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, List<String> lessonIds,
                            int sessionPlans, int matchClips, int matchReviews) {
        this.a = a;
        this.body = body;
        this.kv = kv;
        this.store = new PracticalPortfolioStore(kv);
        this.onBack = onBack;
        this.lessonIds = lessonIds;
        this.sessionPlans = sessionPlans;
        this.matchClips = matchClips;
        this.matchReviews = matchReviews;
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, Runnable onBack, List<String> lessonIds,
                       int sessionPlans, int matchClips, int matchReviews) {
        body.removeAllViews();
        PortfolioScreen s = new PortfolioScreen(a, body, kv, onBack, lessonIds, sessionPlans, matchClips, matchReviews);
        s.portfolio = s.store.load();
        s.paint();
    }

    private void paint() {
        body.removeAllViews();
        header(a, body, "PROFILE · PRACTICAL PORTFOLIO", "Portfolio", onBack);
        body.addView(text(a, PracticalPortfolio.disclaimer(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        spacer(a, 4);

        paintFeedback();
        paintAttention();
        paintQualifications();
        paintSelfAudit();
        paintEvidence();
    }

    /** Proof first: the rubric figures, the latest assessments, and the decision record. */
    private void paintFeedback() {
        body.addView(sectionHead(a, "YOUR FEEDBACK", "What the work says"));
        List<AssessmentHistory.Entry> history = AssessmentHistory.collect(lessonIds, kv, 40);
        body.addView(RubricScoreView.view(a, history));
        if (history.isEmpty()) {
            body.addView(TrequoUi.stateCard(a, "empty", "No assessments recorded yet",
                    "Assessed practice, reviews and qualifications you record "
                            + "build this portfolio. It starts empty, honestly.",
                    null, null));
        }
        if (!history.isEmpty()) {
            LinearLayout recent = compactCard(a, body, 0);
            android.widget.TextView latestLabel = text(a, "Latest assessments", TrequoTheme.TEXT_LABEL, INK, true);
            latestLabel.setLetterSpacing(0.12f);
            recent.addView(latestLabel);
            // A ruled index, not one long wrapped line per assessment: the module as a serif lead,
            // the date and verdict quiet underneath, the four scores as a quiet detail line. The
            // AI-estimate disclaimer is not repeated here — the rubric summary above states it.
            for (int i = 0; i < Math.min(3, history.size()); i++) {
                AssessmentHistory.Entry e = history.get(i);
                if (i > 0) recent.addView(AnalyseHubArt.rule(a));
                android.widget.TextView lead = text(a, e.module.isEmpty() ? e.lessonId : e.module,
                        TrequoTheme.TEXT_HEADING, INK, true);
                lead.setTypeface(TrequoType.display(a));
                recent.addView(lead);
                recent.addView(text(a, dateText(e.at) + " · " + (e.passed ? "passed" : "keep refining") + " (AI estimate)",
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
                if (e.hasScores) {
                    recent.addView(text(a, "Application " + RubricScoreView.format(e.application)
                            + " · Specificity " + RubricScoreView.format(e.specificity)
                            + " · Evidence " + RubricScoreView.format(e.evidence)
                            + " · Reflection " + RubricScoreView.format(e.reflection) + " / 10",
                            TrequoTheme.TEXT_CAPTION, MUTED, false));
                }
            }
        }
        paintDecisionStrip();
    }

    private static String dateText(long at) {
        if (at <= 0) return "date not recorded";
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(at));
    }

    /** Decision verdicts from stored attempts. Skipped (not faked) when the scenario file cannot be read. */
    private void paintDecisionStrip() {
        try {
            JSONArray scenarios = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
            if (scenarios == null || scenarios.length() == 0) return;
            DecisionEngine engine = new DecisionEngine(scenarios, kv);
            int strong = 0, defensible = 0, risky = 0;
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s == null) continue;
                JSONObject attempt = engine.last(s.optString("id"));
                if (attempt == null) continue;
                switch (attempt.optString("verdict")) {
                    case "strong": strong++; break;
                    case "defensible": defensible++; break;
                    default: risky++; break;
                }
            }
            int tried = engine.triedCount();
            LinearLayout strip = compactCard(a, body, 0);
            strip.addView(text(a, "Decisions", TrequoTheme.TEXT_LABEL, INK, true));
            if (tried == 0) {
                strip.addView(text(a, "No decision attempted yet.", TrequoTheme.TEXT_BODY, INK, false));
            } else {
                // Verdict marks, not words — the same gold disc / half disc / cross as everywhere else.
                // 10/10 polish (4 Dec 2026): the gaps are layout margins, not literal spaces — the
                // old "   " padding collapsed at large font scales and the counts drifted apart.
                LinearLayout marks = new LinearLayout(a);
                marks.setOrientation(LinearLayout.HORIZONTAL);
                marks.setGravity(android.view.Gravity.CENTER_VERTICAL);
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.GOLD_DISC), rowParams(1));
                marks.addView(text(a, String.valueOf(strong), TrequoTheme.TEXT_BODY, INK, false), rowParams(3));
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.HALF_DISC), rowParams(1));
                marks.addView(text(a, String.valueOf(defensible), TrequoTheme.TEXT_BODY, INK, false), rowParams(3));
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.CROSS), rowParams(1));
                marks.addView(text(a, String.valueOf(risky), TrequoTheme.TEXT_BODY, INK, false), rowParams(2));
                marks.addView(text(a, "·  " + tried + " tried",
                        TrequoTheme.TEXT_BODY, INK, false));
                marks.setContentDescription(tried + " scenarios attempted: " + strong + " strong fit, "
                        + defensible + " defensible, " + risky + " risky here.");
                strip.addView(marks);
            }
            strip.addView(text(a, "Verdicts are the build's coaching judgment for the situation as drawn, not validated expert grading.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        } catch (Exception ignored) {
            // The scenario file is a bundled asset; when it cannot be read the strip is omitted, never invented.
        }
    }

    private void paintAttention() {
        int due = portfolio.needingAttention(System.currentTimeMillis());
        if (due == 0) return;
        LinearLayout card = compactCard(a, body, ORANGE);
        card.addView(text(a, due == 1 ? "1 qualification needs attention" : due + " qualifications need attention",
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
        card.addView(text(a, "Expired or expiring within " + PracticalPortfolio.EXPIRY_WARNING_DAYS + " days. Renewal is your call, not the app's.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    /** Admin, quiet underneath: folded shut when there is anything recorded; open when empty. */
    private void paintQualifications() {
        body.addView(sectionHead(a, "YOUR RECORD", "Qualifications"));
        LinearLayout content = fold(a, body, openFolds, "quals", "Qualifications (" + portfolio.qualifications.size() + ")",
                "Your own record. Trequo does not verify qualifications.", portfolio.qualifications.isEmpty(), 0);
        if (portfolio.qualifications.isEmpty()) {
            content.addView(text(a, "Nothing recorded yet. Add a licence, badge or award you already hold — the app keeps your record, it does not check it.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
        }
        long now = System.currentTimeMillis();
        // Expired first, soonest expiry next — the model's own display order. Remove drops the
        // qualification itself, not the row's position in the sorted list.
        for (PracticalPortfolio.Qualification q : portfolio.sortedByExpiry(now)) {
            LinearLayout row = column(a);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            boolean due = PracticalPortfolio.needsAttention(q.expiresAt, now);
            row.addView(text(a, PracticalPortfolio.line(q, now), TrequoTheme.TEXT_BODY,
                    due ? ORANGE : INK, false));
            if (!q.reference.isEmpty()) {
                row.addView(text(a, "Reference: " + q.reference, TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
            Button remove = button(a, "Remove", false, () ->
                // Destructive, no undo (route audit (b) slice 7): confirm
                // first, naming the qualification record that goes.
                ActivityStage.confirmSheetDestructive(a, "Remove this qualification?",
                        PracticalPortfolio.line(q, now)
                                + "\n\nIts record leaves your portfolio on this device. "
                                + "This cannot be undone.",
                        "Remove", "Keep qualification", () -> {
                            portfolio.qualifications.remove(q);
                            persist();
                        }));
            LinearLayout.LayoutParams rmp = new LinearLayout.LayoutParams(-2, -2);
            rmp.topMargin = PremiumUi.dp(a, 4);
            row.addView(remove, rmp);
            content.addView(row);
        }
        spacer(a, 2);
        content.addView(button(a, adding ? "Cancel" : "Add a qualification", !adding, () -> {
            adding = !adding;
            error = "";
            paint();
        }));
        if (adding) content.addView(qualificationForm());
    }

    private View qualificationForm() {
        LinearLayout form = column(a);
        form.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        EditText name = edit(a, "Qualification name, e.g. FA Level 2", "", 1);
        EditText org = edit(a, "Awarding body", "", 1);
        EditText ref = edit(a, "Certificate reference (optional)", "", 1);
        EditText earned = edit(a, "Date earned, YYYY-MM-DD", "", 1);
        EditText expires = edit(a, "Expiry date, YYYY-MM-DD (leave blank if none)", "", 1);
        form.addView(name);
        form.addView(org);
        form.addView(ref);
        form.addView(earned);
        form.addView(expires);
        if (!error.isEmpty()) form.addView(text(a, error, TrequoTheme.TEXT_CAPTION, TrequoTheme.ERROR, false));
        form.addView(button(a, "Save qualification", true, () -> {
            String qName = name.getText().toString().trim();
            String qOrg = org.getText().toString().trim();
            if (qName.isEmpty() && qOrg.isEmpty()) {
                error = "Add at least a name or an awarding body.";
                paint();
                return;
            }
            Long earnedAt = parseDate(earned.getText().toString());
            Long expiresAt = parseDate(expires.getText().toString());
            if (earnedAt == null) {
                error = "Earned date must be YYYY-MM-DD.";
                paint();
                return;
            }
            if (expiresAt == null && !expires.getText().toString().trim().isEmpty()) {
                error = "Expiry date must be YYYY-MM-DD, or blank.";
                paint();
                return;
            }
            PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
            q.name = qName;
            q.awardingBody = qOrg;
            q.reference = ref.getText().toString().trim();
            q.earnedAt = earnedAt;
            q.expiresAt = expiresAt == null ? 0 : expiresAt;
            if (q.expiresAt > 0 && q.earnedAt > 0 && q.expiresAt < q.earnedAt) {
                error = "The expiry date is before the date earned. Check both dates.";
                paint();
                return;
            }
            portfolio.qualifications.add(q);
            adding = false;
            error = "";
            persist();
        }));
        return form;
    }

    private void paintSelfAudit() {
        body.addView(sectionHead(a, "YOUR OWN RATING", "Practical assessment prep"));
        LinearLayout card = card(a, body, 0);
        card.addView(text(a, "Rate yourself against the four areas Trequo already assesses in your practice. This is your own rating "
                + "before an assessment; it is not a mark and nothing here is submitted anywhere.", TrequoTheme.TEXT_BODY, INK, false));
        String[] labels = {"Application", "Specificity", "Evidence", "Reflection"};
        for (int i = 0; i < PracticalPortfolio.SelfAudit.AREAS.length; i++) {
            final int area = i;
            card.addView(text(a, labels[i] + (portfolio.selfAudit.ratings[i] == 0 ? " \u00b7 not rated" : ""),
                    TrequoTheme.TEXT_LABEL, INK, false));
            String[] scale = {"\u2014", "1", "2", "3", "4", "5"};
            chipRow(a, card, scale, portfolio.selfAudit.ratings[i], value -> {
                portfolio.selfAudit.ratings[area] = value;
                persist();
            });
        }
        EditText note = edit(a, "One thing to rehearse before the assessment (optional)", portfolio.selfAudit.note, 2);
        note.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                portfolio.selfAudit.note = s.toString();
                store.save(portfolio);
            }
        });
        card.addView(note);
        if (portfolio.selfAudit.ratedCount() > 0) {
            card.addView(text(a, "Your average: " + portfolio.selfAudit.average() + " of 5 across "
                            + portfolio.selfAudit.ratedCount() + " rated areas. A prompt for what to work on, not a grade.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
    }

    private void paintEvidence() {
        body.addView(sectionHead(a, "EVIDENCE ON THIS DEVICE", "The record"));
        PracticalPortfolio.Evidence ev = PracticalPortfolioStore.evidence(kv, lessonIds, sessionPlans, matchClips, matchReviews);
        LinearLayout card = card(a, body, 0);
        java.util.List<String> vivaLines = CalibrationHosts.portfolioLines(kv);
        if (ev.isEmpty() && portfolio.labEntries.isEmpty() && vivaLines.isEmpty()) {
            card.addView(text(a, "No records yet. Assessed practice, saved session plans, match reviews and video clips appear here once they exist.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        card.addView(text(a, "Counted from records stored on this device. Nothing is estimated, and hours are not calculated.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        // Judged evidence first (scoring lane, #13): what the records show the coach can do.
        card.addView(text(a, "Judged evidence", TrequoTheme.TEXT_LABEL, INK, true));
        addEvidenceLine(card, ev.assessedAttempts, "assessed practice attempt", ev.passedAttempts + " passed at the time of assessment");
        addEvidenceLine(card, ev.improvingDecisions, "decision that improved from first to last attempt", "");
        addEvidenceLine(card, ev.strongFirstAttempts, "first-attempt strong decision", "");
        addEvidenceLine(card, ev.coveredScenarios, "Game Model scenario covered", ev.exposedScenarios + " exposed");
        addEvidenceLine(card, ev.selfMarkedReviews, "match review marked against the expert guide", "");
        addEvidenceLine(card, ev.teachBacks, "lesson taught back in your own words",
                "deterministic rubric, not a quality judgement");
        // Counts are a secondary activity line, not the evidence.
        card.addView(text(a, "Activity", TrequoTheme.TEXT_LABEL, INK, true));
        addEvidenceLine(card, ev.sessionPlans, "saved session plan", "");
        addEvidenceLine(card, ev.matchReviews, "match review", "");
        addEvidenceLine(card, ev.matchClips, "video clip linked to a match", "");
        addEvidenceLine(card, portfolio.labCount(PracticalPortfolio.LabEntry.KIND_ASSESSED), "assessed Game Model run",
                portfolio.labPassed(PracticalPortfolio.LabEntry.KIND_ASSESSED) + " passed at the time of assessment");
        addEvidenceLine(card, portfolio.labCount(PracticalPortfolio.LabEntry.KIND_DRILL), "drill run from a clip", "");
        addEvidenceLine(card, portfolio.labCount(PracticalPortfolio.LabEntry.KIND_QUIZ), "clip quiz answered",
                portfolio.labPassed(PracticalPortfolio.LabEntry.KIND_QUIZ) + " predicted right");
        addEvidenceLine(card, portfolio.labCount(PracticalPortfolio.LabEntry.KIND_DECISION), "clip decision defended", "");
        // A2: viva evidence + follow-up + calibration honesty, with n.
        // Display only — not added to judged totals (same attempts).
        if (!vivaLines.isEmpty()) {
            card.addView(text(a, "Viva & calibration", TrequoTheme.TEXT_LABEL, INK, true));
            for (String line : vivaLines) {
                card.addView(text(a, line, TrequoTheme.TEXT_BODY, INK, false));
            }
        }
        String progression = PracticalPortfolio.progressionLine(portfolio.labEntries);
        if (!progression.isEmpty()) {
            card.addView(text(a, "Progression: " + progression, TrequoTheme.TEXT_BODY, INK, false));
        }
        if (!portfolio.labEntries.isEmpty()) {
            card.addView(text(a, "Latest lab work", TrequoTheme.TEXT_LABEL, INK, true));
            int shown = 0;
            for (int i = portfolio.labEntries.size() - 1; i >= 0 && shown < 5; i--, shown++) {
                card.addView(text(a, PracticalPortfolio.labLine(portfolio.labEntries.get(i)), TrequoTheme.TEXT_BODY, INK, false));
            }
        }
    }

    /** Layout params for one count in the verdict-marks row: the mark, then its numeral, then air. */
    private LinearLayout.LayoutParams rowParams(int rightMarginStep) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = TrequoTheme.space(a, rightMarginStep);
        return p;
    }

    private void addEvidenceLine(LinearLayout card, int count, String noun, String detail) {
        if (count == 0) return;
        String line = count + " " + noun + (count == 1 ? "" : "s");
        if (!detail.isEmpty()) line += " \u00b7 " + detail;
        card.addView(text(a, line, TrequoTheme.TEXT_BODY, INK, false));
    }

    /** The verdict mark, drawn in chalk. See {@link CoachMarks#drawVerdictMark}. */
    private static final class VerdictMarkView extends View {
        private final CoachMarks.VerdictMark mark;
        private final android.graphics.Paint gold = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint chalk = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint empty = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        VerdictMarkView(Activity a, CoachMarks.VerdictMark mark) {
            super(a);
            this.mark = mark;
            // Decorative: the marks row's description summarises the counts.
            TrequoA11y.decorative(this);
            gold.setStyle(android.graphics.Paint.Style.FILL);
            gold.setColor(TrequoTokens.GOLD);
            chalk.setStyle(android.graphics.Paint.Style.STROKE);
            chalk.setColor(TrequoTheme.TEXT);
            chalk.setStrokeWidth(Math.max(2f, a.getResources().getDisplayMetrics().density * 1.5f));
            chalk.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            empty.setStyle(android.graphics.Paint.Style.STROKE);
            empty.setColor(TrequoTheme.BORDER);
            empty.setStrokeWidth(Math.max(1f, a.getResources().getDisplayMetrics().density));
        }

        @Override protected void onMeasure(int w, int h) {
            int size = Math.round(22 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(size, size);
        }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            super.onDraw(cv);
            float r = Math.min(getWidth(), getHeight()) * 0.38f;
            CoachMarks.drawVerdictMark(cv, getWidth() / 2f, getHeight() / 2f, r, mark, gold, chalk, empty);
        }
    }

    private void persist() {
        if (!store.save(portfolio)) {
            PremiumUi.toast(a, "Portfolio not saved on this device");
        }
        paint();
    }

    /** "YYYY-MM-DD" at local noon so a date does not slip a day across time zones; null when unreadable. */
    static Long parseDate(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.isEmpty()) return null;
        try {
            LocalDate d = LocalDate.parse(value);
            return d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception e) {
            return null;
        }
    }
}
