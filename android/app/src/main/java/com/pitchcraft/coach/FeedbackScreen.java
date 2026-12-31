package com.pitchcraft.coach;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): Feedback — the editor's verdict page.
 *
 * Editorial direction (owner, 3 Dec 2026): the debrief reads like a match report in a magazine —
 * a cover with the verdict as the headline, the rubric as elegant figures, the evidence as visual
 * proof. Not a stats dashboard. The magazine's cover story is always the next learning step, and
 * this page is where the issue proves it.
 *
 * Order is the argument:
 * 1. Cover — the verdict as a big serif headline, the next priority as the standfirst, and the
 *    board after the session as the cover figure (the latest decision drawn on the pitch by the
 *    chalkboard instrument — drawn design, not a photograph; no photo in the APK reads as a
 *    debrief, and no usable free real photo was found — see MANIFEST.md).
 * 2. The rubric — the one scoring system (application, specificity, evidence, reflection, 0–10),
 *    set as elegant figures.
 * 3. The debrief — the editor's verdict page for the last session.
 * 4. The radar — drawn in chalk on the pitch (the instrument), set as a figure with a caption.
 * 5. The competency map — the six domains with evidence, strength, weakness, improving, next.
 * 6. Decisions — verdict counts from stored attempts (authored heuristics, labelled as such).
 * 7. Portfolio of proof — evidence counts; qualifications stay quiet underneath, one line + a link.
 *
 * Every number comes from stored records. Nothing is a percentage, a completion score or an inferred
 * competency. The feedback-loop branch (parallel) owns the richer debrief; this screen is built only
 * from main-HEAD records and is the surface the loop's debrief replaces in place (see MANIFEST.md).
 *
 * T4 (dark-purple redesign, 4 Dec 2026; re-tokened to Coach's Notebook paper, 15 Dec 2026): Feedback as an FM "match report / player ratings" table —
 * one scoring system throughout (the rubric, 0–10), ratings as sienna numerals, thin paper rules
 * (the {@link TrequoTheme#BORDER} token), zebra rows, the verdict as the editor's verdict page.
 * Gold is {@link TrequoTheme#accent()} (lane T1 sets the default accent to soft gold); the
 * pitch figures stay green (tactical tokens). The debrief still closes the session and opens
 * tomorrow (journey row, "Tomorrow's issue" forward link). Chrome only: no logic, store-key,
 * page-key or copy changes.
 *
 * 10/10 polish (4 Dec 2026): the gold reserve is now kept on this page — the five gold-labelled
 * secondary buttons and the duplicate gold cover kicker are quiet; the cover's next priority is a
 * serif-italic standfirst under a hairline rule; the next priority is stated once (cover), the
 * debrief falls back to what is due; verdict counts are spaced by margins, not literal spaces;
 * section air matches the shared section head (24dp). No logic, store-key, page-key or scoring change.
 *
 * This screen does not own navigation: the host routes Decide / Coach K / Portfolio / lesson taps.
 */
final class FeedbackScreen {
    /** Host routing. All methods are owner navigation; this screen never calls showPage itself. */
    interface Host {
        void openDecide();

        void openCoachK(CoachKContext context);

        void openPortfolio();

        void openLesson(String lessonId);

        /** Back to today's session — the issue this debrief closes. */
        void openSession();

        /** Forward to tomorrow's issue — the debrief opens it, it never ends the journey. */
        void openTomorrow();
    }

    private final Activity a;
    private final LinearLayout body;
    private final KeyValueStore kv;
    private final JSONArray scenarios;
    private final JSONArray tracks;
    private final Runnable onBack;
    private final Host host;
    private final long sessionDate;

    private FeedbackScreen(Activity a, LinearLayout body, KeyValueStore kv, JSONArray scenarios,
                           JSONArray tracks, Runnable onBack, Host host, long sessionDate) {
        this.a = a;
        this.body = body;
        this.kv = kv;
        this.scenarios = scenarios;
        this.tracks = tracks;
        this.onBack = onBack;
        this.host = host;
        this.sessionDate = sessionDate;
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, JSONArray scenarios,
                       JSONArray tracks, Runnable onBack, Host host) {
        render(a, body, kv, scenarios, tracks, onBack, host, System.currentTimeMillis());
    }

    /** Render for a dated session — the debrief belongs to the session it closes (owner, 3 Dec 2026). */
    static void render(Activity a, LinearLayout body, KeyValueStore kv, JSONArray scenarios,
                       JSONArray tracks, Runnable onBack, Host host, long sessionDate) {
        body.removeAllViews();
        new FeedbackScreen(a, body, kv, scenarios, tracks, onBack, host, sessionDate).paint();
    }

    private void paint() {
        header(a, body, "FEEDBACK · THE DEBRIEF", "Feedback", onBack);
        paintJourney();
        // Connected chain strip: feedback is station 5; the strip names
        // the revision/retest move so the debrief never ends as dead text.
        body.addView(ChainStripView.build(a, kv,
                AnalysisConfidence.german(), null));

        ProfileEvidence.Summary summary = ProfileEvidence.compute(tracks, kv);
        DashboardCompetencyModel.Model model = DashboardCompetencyModel.build(scenarios, summary, kv, sessionDate);
        List<String> lessonIds = lessonIds();
        List<AssessmentHistory.Entry> history = AssessmentHistory.collect(lessonIds, kv, 40);

        paintCover(model, history);
        paintRubric(history);
        paintDebrief(model, history, lessonIds);
        paintRadar(model);
        paintCompetencyMap(model);
        paintDecisions();
        paintProof(summary);
    }

    /** The journey, shown as a connected path — not a menu of boxes (owner: one connected experience).
     * 10/10 polish (4 Dec 2026): the two journey steps are quiet secondary text, not gold buttons —
     * gold on this page is the rubric numerals only — and hairline rules either side of the current
     * stop read the row as one fixture line: session — debrief — tomorrow. */
    private void paintJourney() {
        if (host == null) return;
        LinearLayout path = new LinearLayout(a);
        path.setOrientation(LinearLayout.HORIZONTAL);
        path.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = TrequoTheme.space(a, 2);
        pp.bottomMargin = TrequoTheme.space(a, 2);
        path.setLayoutParams(pp);
        TextView back = TrequoUi.secondaryButton(a, "← Session", host::openSession);
        back.setTextColor(TrequoTheme.TEXT_SECONDARY);
        path.addView(back);
        path.addView(journeyRule());
        // The current stop on the journey reads in plain text — the debrief is where the reader is.
        TextView here = TrequoUi.text(a, "Debrief", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
        path.addView(here);
        path.addView(journeyRule());
        TextView next = TrequoUi.secondaryButton(a, "Tomorrow →", host::openTomorrow);
        next.setTextColor(TrequoTheme.TEXT_SECONDARY);
        path.addView(next);
        path.setContentDescription(path.getContext().getString(R.string.cd_journey_today_debrief_tomorrow));
        body.addView(path);
    }

    /** One hairline of the journey line: a quiet border rule that stretches between two stops. */
    private View journeyRule() {
        View v = new View(a);
        v.setBackgroundColor(TrequoTheme.BORDER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                Math.max(1, Math.round(a.getResources().getDisplayMetrics().density)), 1f);
        p.leftMargin = TrequoTheme.space(a, 2);
        p.rightMargin = TrequoTheme.space(a, 2);
        v.setLayoutParams(p);
        return v;
    }

    /** Layout params for one count in the verdict-marks row: the mark, then its numeral, then air. */
    private static LinearLayout.LayoutParams rowParams(Activity a, int rightMarginStep) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = TrequoTheme.space(a, rightMarginStep);
        return p;
    }

    private List<String> lessonIds() {
        List<String> ids = new ArrayList<>();
        if (tracks != null) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.optJSONObject(i);
                if (track == null) continue;
                JSONArray lessons = track.optJSONArray("lessons");
                for (int j = 0; lessons != null && j < lessons.length(); j++) {
                    JSONObject lesson = lessons.optJSONObject(j);
                    if (lesson != null && !lesson.optString("id").isEmpty()) ids.add(lesson.optString("id"));
                }
            }
        }
        return ids;
    }

    /** The cover: verdict headline, next priority as standfirst, the board after the session as figure.
     * 10/10 polish (4 Dec 2026): the gold "FEEDBACK · THE DEBRIEF" kicker is gone — the page header
     * already carries it, muted — and the next priority is the cover's standfirst, set in serif
     * italic under a hairline rule, so the cover reads as a magazine cover story, not a list. */
    private void paintCover(DashboardCompetencyModel.Model model, List<AssessmentHistory.Entry> history) {
        LinearLayout cover = EditorialUi.card(a);
        cover.addView(TrequoUi.text(a, DecisionTrainerScreen.sessionLabel(sessionDate).toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true));
        JSONObject lastAttempt = null;
        String scenarioTitle = "";
        JSONObject lastScenario = null;
        try {
            if (scenarios != null) {
                DecisionEngine engine = new DecisionEngine(scenarios, kv);
                long lastAt = -1;
                for (int i = 0; i < scenarios.length(); i++) {
                    JSONObject s = scenarios.optJSONObject(i);
                    if (s == null) continue;
                    JSONObject attempt = engine.last(s.optString("id"));
                    if (attempt != null && attempt.optLong("at", 0) > lastAt) {
                        lastAt = attempt.optLong("at", 0);
                        lastAttempt = attempt;
                        scenarioTitle = s.optString("title");
                        lastScenario = s;
                    }
                }
            }
        } catch (Exception ignored) {
            lastAttempt = null;
        }
        TextView headline = TrequoUi.text(a,
                lastAttempt == null ? "Your debrief." : DecisionEngine.verdictLabel(lastAttempt.optString("verdict")) + ".",
                TrequoTheme.TEXT_DISPLAY, TrequoTheme.TEXT, true);
        headline.setTypeface(TrequoType.display(a));
        cover.addView(headline);
        // The standfirst: the one next priority, in serif italic under a hairline rule — the
        // signature of this cover. The overview counts sit quietly underneath it.
        View headRule = AnalyseHubArt.rule(a);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(-1, -2);
        hrp.topMargin = TrequoTheme.space(a, 3);
        hrp.bottomMargin = TrequoTheme.space(a, 2);
        cover.addView(headRule, hrp);
        if (model.nextAction != null && !model.nextAction.isEmpty()) {
            cover.addView(EditorialUi.italic(a, model.nextAction, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT_SECONDARY));
        }
        TextView overview = TrequoUi.text(a, model.overview, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        LinearLayout.LayoutParams ovp = new LinearLayout.LayoutParams(-1, -2);
        ovp.topMargin = TrequoTheme.space(a, 2);
        cover.addView(overview, ovp);
        if (lastScenario != null) {
            LinearLayout panel = ChalkUi.pitchPanel(a);
            DecisionTrainerScreen.PitchView pitch = new DecisionTrainerScreen.PitchView(a, lastScenario);
            pitch.setVerdict(DecisionEngine.verdictLabel(lastAttempt.optString("verdict")));
            panel.addView(pitch, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.topMargin = TrequoTheme.space(a, 3);
            cover.addView(panel, pp);
            TextView figCaption = text(a, "Fig. 1 — the board after the session: “" + scenarioTitle
                    + "”. Green: your team. Red: opponent. Ring: you. The chalkboard is drawn design, not a photograph.",
                    TrequoTheme.TEXT_CAPTION, MUTED, false);
            LinearLayout.LayoutParams fcp = new LinearLayout.LayoutParams(-1, -2);
            fcp.topMargin = TrequoTheme.space(a, 2);
            cover.addView(figCaption, fcp);
        }
        if (host != null) {
            Button decide = button(a, "Decide", true, host::openDecide);
            LinearLayout.LayoutParams dbp = new LinearLayout.LayoutParams(-1, -2);
            dbp.topMargin = TrequoTheme.space(a, 3);
            cover.addView(decide, dbp);
        }
        body.addView(cover);
    }

    private void paintRubric(List<AssessmentHistory.Entry> history) {
        body.addView(subhead("THE RUBRIC", "One scoring system"));
        body.addView(RubricScoreView.view(a, history));
        if (history.isEmpty()) {
            body.addView(TrequoUi.stateCard(a, "empty", "No assessed practice yet",
                    "Finish a lesson decision or a session debrief and your first "
                            + "rubric reading lands here. Nothing is estimated before that.",
                    null, null));
        }
        if (!history.isEmpty() && host != null) {
            AssessmentHistory.Entry latest = history.get(0);
            TextView ask = TrequoUi.secondaryButton(a, "Ask Coach K", () -> {
                List<String> lines = new ArrayList<>();
                lines.add("Latest assessed practice: " + (latest.module.isEmpty() ? latest.lessonId : latest.module)
                        + " · " + (latest.passed ? "passed (AI estimate)" : "keep refining (AI estimate)"));
                if (latest.hasScores) {
                    lines.add("Rubric: application " + RubricScoreView.format(latest.application)
                            + " · specificity " + RubricScoreView.format(latest.specificity)
                            + " · evidence " + RubricScoreView.format(latest.evidence)
                            + " · reflection " + RubricScoreView.format(latest.reflection) + " / 10");
                }
                host.openCoachK(CoachKContext.forMatchMoment("Latest assessed practice", lines));
            });
            // Quiet secondary: the gold on this page belongs to the rubric numerals, not to this button.
            ask.setTextColor(TrequoTheme.TEXT);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, -2);
            ap.topMargin = TrequoTheme.space(a, 2);
            body.addView(ask, ap);
        }
    }

    private void paintDebrief(DashboardCompetencyModel.Model model, List<AssessmentHistory.Entry> history,
                              List<String> lessonIds) {
        body.addView(subhead("THE DEBRIEF", "The last session, in full"));
        DecisionEngine engine = null;
        JSONObject lastAttempt = null;
        String scenarioTitle = "";
        try {
            if (scenarios != null) {
                engine = new DecisionEngine(scenarios, kv);
                long lastAt = -1;
                for (int i = 0; i < scenarios.length(); i++) {
                    JSONObject s = scenarios.optJSONObject(i);
                    if (s == null) continue;
                    JSONObject attempt = engine.last(s.optString("id"));
                    if (attempt != null && attempt.optLong("at", 0) > lastAt) {
                        lastAt = attempt.optLong("at", 0);
                        lastAttempt = attempt;
                        scenarioTitle = s.optString("title");
                    }
                }
            }
        } catch (Exception ignored) {
            lastAttempt = null;
        }
        int due = LessonReview.dueLessons(lessonIds, kv, sessionDate).size();
        AssessmentHistory.Entry latest = history.isEmpty() ? null : history.get(0);
        // 10/10 polish (4 Dec 2026): the cover already carries the one next priority as its
        // standfirst, so the debrief is not handed the same sentence a second time — derive()
        // falls back to what is due, which is the debrief's own next step.
        SessionDebriefView.Debrief debrief = SessionDebriefView.derive(
                lastAttempt, scenarioTitle, latest, due, "", sessionDate);
        body.addView(SessionDebriefView.view(a, debrief, host == null ? null : host::openTomorrow));
        if (due > 0 && host != null) {
            List<String> dueIds = LessonReview.dueLessons(lessonIds, kv, sessionDate);
            if (!dueIds.isEmpty()) {
                final String firstDue = dueIds.get(0);
                TextView revisit = TrequoUi.secondaryButton(a, "Revisit", () -> host.openLesson(firstDue));
                revisit.setTextColor(TrequoTheme.TEXT);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, -2);
                rp.topMargin = TrequoTheme.space(a, 2);
                body.addView(revisit, rp);
            }
        }
    }

    private void paintRadar(DashboardCompetencyModel.Model model) {
        body.addView(subhead("THE RADAR", "Evidence coverage, not a score"));
        List<String> axes = new ArrayList<>();
        List<Float> values = new ArrayList<>();
        for (DashboardCompetencyModel.Row row : model.rows) {
            axes.add(row.domain);
            values.add(coverage(row));
        }
        final CompetencyRadarView radar = new CompetencyRadarView(a, axes, values);
        final LinearLayout mapHost = new LinearLayout(a);
        mapHost.setOrientation(LinearLayout.VERTICAL);
        radar.setOnAxisSelected(index -> {
            if (index < 0 || index >= model.rows.size()) return;
            DashboardCompetencyModel.Row row = model.rows.get(index);
            mapHost.removeAllViews();
            mapHost.addView(text(a, row.domain + " — " + row.level, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
            mapHost.addView(text(a, row.evidence, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            if (!row.next.isEmpty()) mapHost.addView(text(a, "Next: " + row.next, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
            scrollToView(a, body, mapHost);
        });
        body.addView(radar);
        TextView radarCaption = text(a, "Fig. 2 — the radar, drawn in chalk on the pitch. Tap an axis to read that domain. Radius is evidence coverage from stored records, not a score, grade or inferred mastery.",
                TrequoTheme.TEXT_CAPTION, MUTED, false);
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(-1, -2);
        rcp.topMargin = TrequoTheme.space(a, 2);
        body.addView(radarCaption, rcp);
        body.addView(mapHost);
    }

    /** Coverage per domain from stored evidence, in the same terms the radar has always used. */
    private static float coverage(DashboardCompetencyModel.Row row) {
        if (row == null || !row.hasEvidence()) return 0f;
        // The radar draws coverage, not a score: a domain with any demonstrated evidence covers
        // more than one with none. The map below carries the detail; the radar carries the shape.
        return 0.6f;
    }

    private void paintCompetencyMap(DashboardCompetencyModel.Model model) {
        body.addView(subhead("THE MAP", "Six domains"));
        body.addView(DashboardCompetencyModel.view(a, model));
    }

    private void paintDecisions() {
        body.addView(subhead("DECISIONS", "Scored once each"));
        try {
            if (scenarios == null) {
                body.addView(text(a, "Decision scenarios are not available.", TrequoTheme.TEXT_BODY, MUTED, false));
                return;
            }
            DecisionEngine engine = new DecisionEngine(scenarios, kv);
            int strong = 0, defensible = 0, risky = 0, due = 0;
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
                if (System.currentTimeMillis() >= attempt.optLong("due", 0)) due++;
            }
            int tried = engine.triedCount();
            if (tried == 0) {
                body.addView(text(a, "No decision attempted yet. Decide one real scenario — a pressing trigger is the fastest way to create evidence.",
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            } else {
                // Verdict marks, not words (owner: icon-first, 3 Dec 2026): gold disc / half disc / cross,
                // each with its count. The same marks as the decision verdict card.
                // 10/10 polish (4 Dec 2026): the gaps are layout margins, not literal spaces — the
                // old "   " padding collapsed at large font scales and the counts drifted apart.
                LinearLayout marks = new LinearLayout(a);
                marks.setOrientation(LinearLayout.HORIZONTAL);
                marks.setGravity(android.view.Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
                mp.topMargin = TrequoTheme.space(a, 2);
                marks.setLayoutParams(mp);
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.GOLD_DISC), rowParams(a, 1));
                marks.addView(text(a, String.valueOf(strong), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false), rowParams(a, 3));
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.HALF_DISC), rowParams(a, 1));
                marks.addView(text(a, String.valueOf(defensible), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false), rowParams(a, 3));
                marks.addView(new VerdictMarkView(a, CoachMarks.VerdictMark.CROSS), rowParams(a, 1));
                marks.addView(text(a, String.valueOf(risky), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false), rowParams(a, 2));
                marks.addView(text(a, "·  " + tried + " tried · " + due + " due",
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
                marks.setContentDescription(tried + " scenarios attempted: " + strong + " strong fit, "
                        + defensible + " defensible, " + risky + " risky here, " + due + " due for review.");
                body.addView(marks);
                body.addView(text(a, "Verdicts are the build's coaching judgment for the situation as drawn, not validated expert grading. Each decision is scored once, when it is taken.",
                        TrequoTheme.TEXT_CAPTION, MUTED, false));
            }
        } catch (Exception e) {
            body.addView(text(a, "Decisions could not be read: " + e.getMessage(), TrequoTheme.TEXT_BODY, MUTED, false));
        }
    }

    private void paintProof(ProfileEvidence.Summary summary) {
        body.addView(subhead("PROOF", "The portfolio"));
        if (summary.quizzed == 0 && summary.applied == 0) {
            body.addView(text(a, "No proof yet. A finished quiz, a decision attempt or an assessed practice task creates it.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        } else {
            body.addView(text(a, ProfileEvidence.overallLine(summary), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
            body.addView(text(a, PracticalPortfolio.disclaimer(), TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        if (host != null) {
            TextView portfolio = TrequoUi.secondaryButton(a, "Portfolio", host::openPortfolio);
            portfolio.setTextColor(TrequoTheme.TEXT);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
            pp.topMargin = TrequoTheme.space(a, 2);
            body.addView(portfolio, pp);
        }
        body.addView(text(a, "Qualifications and admin stay in the portfolio, quiet underneath the proof.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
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
            gold.setColor(TrequoTheme.accent());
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

    /** A magazine section head: muted kicker above a serif title — the Dweller article pattern.
     * 10/10 polish (4 Dec 2026): the air above a section is step 5 (24dp), the same as the shared
     * {@link ReviewUi#sectionHead} the Portfolio screen uses — one section rhythm across Feedback. */
    private LinearLayout subhead(String kicker, String title) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = TrequoTheme.space(a, 5);
        wrap.setLayoutParams(p);
        wrap.addView(TrequoUi.text(a, kicker, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true));
        TextView t = TrequoUi.text(a, title, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.display(a));
        wrap.addView(t);
        return wrap;
    }
}
